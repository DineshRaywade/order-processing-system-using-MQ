package com.order.producer.config;

import io.debezium.config.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;

@org.springframework.context.annotation.Configuration
public class DebeziumConfig {

    @Value("${debezium.db.host}")
    private String dbHost;

    @Value("${debezium.db.port}")
    private String dbPort;

    @Value("${debezium.db.name}")
    private String dbName;

    @Value("${debezium.db.user}")
    private String dbUser;

    @Value("${debezium.db.password}")
    private String dbPassword;

    @Value("${debezium.slot.name}")
    private String slotName;

    @Value("${debezium.topic.prefix}")
    private String topicPrefix;

    @Value("${debezium.offset.file}")
    private String offsetFile;

    @Bean
    public Configuration debeziumConnectorConfig() {
        return Configuration.create()
                .with("name", topicPrefix + "-outbox-connector")
                .with("connector.class", "io.debezium.connector.postgresql.PostgresConnector")
                .with("offset.storage", "org.apache.kafka.connect.storage.FileOffsetBackingStore")
                .with("offset.storage.file.filename", offsetFile)
                .with("offset.flush.interval.ms", "1000")
                .with("database.hostname", dbHost)
                .with("database.port", dbPort)
                .with("database.user", dbUser)
                .with("database.password", dbPassword)
                .with("database.dbname", dbName)
                .with("topic.prefix", topicPrefix)
                .with("plugin.name", "pgoutput")
                .with("slot.name", slotName)
                .with("table.include.list", "public.outbox_events")
                .build();
    }
}
