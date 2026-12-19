package com.talkfolio.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Starts ONE throwaway PostgreSQL in Docker for the whole test run.
 *
 * @ServiceConnection tells Spring Boot: "point spring.datasource.* at this container".
 * So tests never touch your real local database, and every run starts empty.
 * Version 17 matches the Postgres version we run on Neon in production.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));
    }
}
