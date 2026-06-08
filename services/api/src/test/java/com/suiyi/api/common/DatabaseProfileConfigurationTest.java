package com.suiyi.api.common;

import com.suiyi.api.common.auth.DevUserIds;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseProfileConfigurationTest {

    @Test
    void pomShouldDeclareJdbcFlywayAndPostgreSqlDependencies() throws IOException {
        String pom = Files.readString(Path.of("pom.xml"));

        assertTrue(pom.contains("<artifactId>spring-boot-starter-jdbc</artifactId>"));
        assertTrue(pom.contains("<artifactId>flyway-core</artifactId>"));
        assertTrue(pom.contains("<artifactId>postgresql</artifactId>"));
    }

    @Test
    void applicationYamlShouldDisableDatabaseAutoConfigurationByDefaultAndEnableDbProfile() throws IOException {
        String yaml = Files.readString(Path.of("src/main/resources/application.yml"));

        assertTrue(yaml.contains("org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration"));
        assertTrue(yaml.contains("org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration"));
        assertTrue(yaml.contains("on-profile: db"));
        assertTrue(yaml.contains("url: ${DATABASE_JDBC_URL:jdbc:postgresql://localhost:5432/suiyi_dev}"));
        assertTrue(yaml.contains("username: ${POSTGRES_USER:suiyi_dev}"));
        assertTrue(yaml.contains("password: ${POSTGRES_PASSWORD:dev_change_me_postgres_password}"));
        assertTrue(yaml.contains("locations: ${FLYWAY_LOCATIONS:filesystem:../../database/migrations}"));
    }

    @Test
    void applicationYamlShouldExposeSeparateDevSeedProfile() throws IOException {
        String yaml = Files.readString(Path.of("src/main/resources/application.yml"));

        assertTrue(yaml.contains("on-profile: db-dev"));
        assertTrue(yaml.contains("filesystem:../../database/dev-seeds"));
    }

    @Test
    void devSeedShouldCreateStableLocalUsers() throws IOException {
        String seed = Files.readString(Path.of("../../database/dev-seeds/R__dev_users.sql"));

        assertTrue(seed.contains(DevUserIds.DEFAULT_USER_ID));
        assertTrue(seed.contains(DevUserIds.stableUserId("other-user")));
    }
}
