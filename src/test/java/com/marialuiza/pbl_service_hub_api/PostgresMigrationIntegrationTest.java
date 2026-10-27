package com.marialuiza.pbl_service_hub_api;

import com.marialuiza.pbl_service_hub_api.model.user.Role;
import com.marialuiza.pbl_service_hub_api.repository.v1.AccountRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integração com PostgreSQL real (Testcontainers): aplica todas as migrações Flyway (inclusive as
 * específicas de PostgreSQL), valida as entidades com ddl-auto=validate e confere que o schema final
 * é o da seção 3 do Mapa. Roda no GitHub Actions; localmente é ignorado se não houver Docker.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@ActiveProfiles("test")
class PostgresMigrationIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", postgres::getJdbcUrl);
        properties.add("spring.datasource.username", postgres::getUsername);
        properties.add("spring.datasource.password", postgres::getPassword);
        properties.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        properties.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.PostgreSQLDialect");
        properties.add("spring.flyway.enabled", () -> true);
        properties.add("spring.flyway.locations",
                () -> "classpath:db/migration,classpath:db/postgresql-migration");
        properties.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        properties.add("APP_ADMIN_EMAIL", () -> "admin@postgres-test.local");
        properties.add("APP_ADMIN_PASSWORD", () -> "TestAdminPassword123");
        properties.add("app.security.jwt-secret", () -> "VGhpc0lzQVRlc3RTZWNyZXRLZXlXaXRoMzJCeXRlcyE=");
        properties.add("app.version", () -> "test");
    }

    @Autowired
    private AccountRepository accounts;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Flyway + validate no PostgreSQL real e ADMIN inicial criado a partir do ambiente")
    void flywayMigrationsMatchPostgresSchemaAndBootstrapAdmin() {
        assertThat(accounts.findByEmailIgnoreCase("admin@postgres-test.local"))
                .isPresent()
                .get()
                .extracting(account -> account.getRole())
                .isEqualTo(Role.ADMIN);
        String categoryIndex = jdbcTemplate.queryForObject(
                "SELECT indexdef FROM pg_indexes WHERE schemaname = current_schema() AND indexname = 'idx_services_category'",
                String.class);
        assertThat(categoryIndex).contains("WHERE", "is_active");
    }

    @Test
    @DisplayName("Schema final igual à seção 3: só as 4 tabelas oficiais e constraints com os nomes oficiais")
    void schemaMatchesOfficialReference() {
        List<String> tables = jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = current_schema() "
                        + "AND table_type = 'BASE TABLE' AND table_name <> 'flyway_schema_history' ORDER BY table_name",
                String.class);
        assertThat(tables).containsExactly("reviews", "service_requests", "services", "users");

        List<String> constraints = jdbcTemplate.queryForList(
                "SELECT conname FROM pg_constraint WHERE connamespace = current_schema()::regnamespace "
                        + "AND contype IN ('c', 'f', 'u')", String.class);
        assertThat(constraints).containsExactlyInAnyOrder(
                "uk_users_email", "chk_users_email_low", "chk_users_role",
                "fk_services_provider", "chk_services_price", "chk_services_category",
                "fk_requests_service", "fk_requests_client", "chk_requests_status", "chk_requests_price",
                "uk_reviews_request", "fk_reviews_request", "fk_reviews_reviewer", "chk_reviews_rating");

        Integer nonRestrictFks = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_constraint WHERE connamespace = current_schema()::regnamespace "
                        + "AND contype = 'f' AND confdeltype <> 'r'", Integer.class);
        assertThat(nonRestrictFks).isZero();
    }
}
