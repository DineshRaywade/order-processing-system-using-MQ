# Order Processing System — IBM MQ + Outbox + Debezium + Resilience4j

Event-driven order processing across 4 Spring Boot microservices. Every hop between
services is **MQ-to-MQ, fully asynchronous** — no service ever calls another over REST.
Each publishing service uses the **Outbox pattern** (DB write + outbox row in one
transaction) relayed to MQ by an **embedded Debezium engine** reading the Postgres WAL.
**Resilience4j** (Circuit Breaker + Retry) wraps every DB write and every MQ resend.

```
Producer (order_db)
   --outbox+Debezium--> DEV.QUEUE.1 --> Inventory (inventory_db)
                                            --outbox+Debezium--> DEV.PAYMENT.Q --> Payment (payment_db)
                                                                                      --outbox+Debezium--> DEV.NOTIFICATION.Q --> Notification (notification_db)
Inventory --outbox+Debezium--> DEV.ORDER.FAILED.INVENTORY --> SagaCompensationConsumer (releases stock)
Payment   --outbox+Debezium--> DEV.ORDER.FAILED.PAYMENT   --> PaymentCompensationConsumer (cancels payment)
```

Notification is the terminal step — no outbox table or Debezium engine there.

## Modules

| Service | Port | DB | Publishes to |
|---|---|---|---|
| `order-producer-service` | 8080 | `order_db` | `DEV.QUEUE.1` |
| `order-inventory-service` | 8081 | `inventory_db` | `DEV.PAYMENT.Q`, `DEV.ORDER.FAILED.INVENTORY` |
| `order-payment-service` | 8082 | `payment_db` | `DEV.NOTIFICATION.Q`, `DEV.ORDER.FAILED.PAYMENT` |
| `order-notification-service` | 8083 | `notification_db` | (terminal — none) |

---

## 1. Import into IntelliJ

1. Unzip the project.
2. **File → Open** → select the top-level `order-processing-system` folder (the one
   containing this README and the parent `pom.xml`) → open as a **Maven project**.
3. IntelliJ detects all 4 modules from the parent POM automatically.
4. Wait for Maven to resolve dependencies (first run downloads Debezium, IBM MQ client,
   Resilience4j — a few hundred MB).

If you see `mvn: no POM in this directory`, run Maven from the folder containing the
**parent** `pom.xml`, or build a single module with
`mvn -pl order-producer-service -am clean install`.

---

## 2. PostgreSQL setup

You need 4 databases on one Postgres instance, with **logical replication enabled**
(required for Debezium to read the WAL).

```sql
CREATE DATABASE order_db;
CREATE DATABASE inventory_db;
CREATE DATABASE payment_db;
CREATE DATABASE notification_db;
```

Find your config file:
```sql
SHOW config_file;
```

Edit it (as admin) and set:
```conf
wal_level = logical
max_replication_slots = 4
max_wal_senders = 4
```

**Restart Postgres** (a reload is not enough for `wal_level`):
```powershell
# Windows, elevated PowerShell
Restart-Service postgresql-x64-17
```
```bash
# Linux/Mac
sudo systemctl restart postgresql
```

Verify:
```sql
SHOW wal_level;   -- must return 'logical'
```

Tables (`orders`, `outbox_events`, `inventory_records`, `compensation_log`, `payments`,
`notifications`) are auto-created by Hibernate (`ddl-auto=update`) on first boot.

---

## 3. IBM MQ setup

Assumes IBM MQ is running locally (e.g. the `ibmmq` Docker image) with queue manager
`QM1` and channel `DEV.APP.SVRCONN` already set up, matching each service's
`application.properties`.

Create the queues via `runmqsc`:
```
docker exec -it ibmmq runmqsc QM1
```
```
DEFINE QLOCAL('DEV.QUEUE.1') REPLACE
DEFINE QLOCAL('DEV.PAYMENT.Q') REPLACE
DEFINE QLOCAL('DEV.NOTIFICATION.Q') REPLACE
DEFINE QLOCAL('DEV.ORDER.FAILED.INVENTORY') REPLACE
DEFINE QLOCAL('DEV.ORDER.FAILED.PAYMENT') REPLACE
DEFINE QLOCAL('DEV.DEAD.LETTER.QUEUE') REPLACE
END
```

Each failure queue has its own dedicated consumer (Inventory's saga consumer vs.
Payment's saga consumer) — they are **not** shared.

---

## 4. application.properties — what to change

Every service ships with placeholder credentials for a typical local dev setup:
- MQ: `QM1` / `DEV.APP.SVRCONN` / `localhost(1414)` / user `app` / password `passw0rd`
- Postgres: `localhost:5432` / user `postgres` / password `postgres`

Override via environment variables (`MQ_USER`, `MQ_PASSWORD`) or edit the
`application.properties` files directly.

Each service's `debezium.offset.file` points to a distinct path under `/tmp` — do not
let two services share the same offset file.

---

## 5. Start order

1. Postgres (with `wal_level=logical` already applied and restarted)
2. IBM MQ (queues created)
3. `order-notification-service` (8083)
4. `order-payment-service` (8082)
5. `order-inventory-service` (8081)
6. `order-producer-service` (8080)

Starting consumers before producers just means you see messages flow immediately
instead of sitting queued — not strictly required since JMS queues buffer either way.

---

## 6. Test end-to-end

**Happy path:**
```bash
curl -X POST "http://localhost:8080/api/producer/send?product=Laptop&quantity=2"
```
Watch it flow:
1. `order_db.outbox_events` — new row, `status=PENDING` → flips to `SENT` within ~1s
2. Producer console: `Debezium relay: published orderId=... to topic=DEV.QUEUE.1`
3. Inventory console: `INVENTORY received...` → `Inventory reserved...`
4. `inventory_db.outbox_events` — same pattern, `topic=DEV.PAYMENT.Q`
5. Payment console: `PAYMENT received...` → `Payment saved...`
6. `payment_db.outbox_events` — `topic=DEV.NOTIFICATION.Q`
7. Notification console: `NOTIFICATION received...` → `Notification saved...`
8. `notification_db.notifications` — final row

**Failure / compensation path:**
```bash
curl -X POST "http://localhost:8080/api/producer/send-bad"
```
Sends `quantity=-1`, which Inventory rejects. Watch:
1. Inventory publishes to `DEV.ORDER.FAILED.INVENTORY` via its outbox
2. `SagaCompensationConsumer` logs to `inventory_db.compensation_log`
3. Producer's `OrderFailureConsumer` marks the order `FAILED_INVENTORY` in `order_db.orders`

**Useful queries while testing:**
```sql
SELECT * FROM outbox_events ORDER BY id DESC;
SELECT * FROM compensation_log ORDER BY id DESC;  -- inventory_db and payment_db
```

---

## Notes / known trade-offs

- **Debezium replication slots are not self-cleaning.** Monitor
  `pg_replication_slots` in production; a non-issue for local dev.
- **`OutboxReconciliationService`** is a 60-second safety-net sweep, not the primary
  delivery path — Debezium is. It only resends rows `PENDING` for more than 30 seconds.
- **Idempotency**: `PaymentService.processPayment` checks `existsByOrderId` before
  saving, since async delivery makes redelivery more likely than with synchronous REST.
