package top.egon.cola.archetype.source.agent.infrastructure.knowledge;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import top.egon.cola.archetype.source.agent.infrastructure.knowledge.config.KnowledgeSchemaInitializerConfiguration;
import top.egon.cola.component.outbox.migration.OutboxManagedDdlInitializer;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KnowledgeSchemaInitializerConfigurationTest {

    @Test
    void executesSortedMigrationsIdempotentlyWithUtf8Encoding(@TempDir Path directory) throws Exception {
        DataSource dataSource = h2DataSource();
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        try {
            Files.writeString(directory.resolve("V002__insert_utf8_seed.sql"),
                    "INSERT INTO sample_item (id, label) VALUES (1, '知识库-UTF8');\n"
                            + "INSERT INTO sample_item (id, label) VALUES (2, '第二条');\n",
                    StandardCharsets.UTF_8);
            Files.writeString(directory.resolve("V001__create_sample_item.sql"),
                    "CREATE TABLE sample_item (id INT PRIMARY KEY, label VARCHAR(64) NOT NULL);\n",
                    StandardCharsets.UTF_8);

            var resolver = new PathMatchingResourcePatternResolver();
            String pattern = directory.toUri() + "V*.sql";

            KnowledgeSchemaInitializerConfiguration.migrate(dataSource, resolver, pattern);
            // Second execution must skip already recorded scripts instead of failing on duplicate table/PK.
            KnowledgeSchemaInitializerConfiguration.migrate(dataSource, resolver, pattern);

            List<String> recorded = jdbc.queryForList(
                    "SELECT script_name FROM " + KnowledgeSchemaInitializerConfiguration.MIGRATION_TABLE
                            + " ORDER BY script_name",
                    String.class);
            assertThat(recorded).containsExactly("V001__create_sample_item.sql", "V002__insert_utf8_seed.sql");
            assertThat(jdbc.queryForObject("SELECT label FROM sample_item WHERE id = 1", String.class))
                    .isEqualTo("知识库-UTF8");
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sample_item", Integer.class))
                    .isEqualTo(2);
        } finally {
            jdbc.execute("SHUTDOWN");
        }
    }

    @Test
    void rollsBackFailedMigrationWithoutRecordingScript(@TempDir Path directory) throws Exception {
        DataSource dataSource = h2DataSource();
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        try {
            Files.writeString(directory.resolve("V001__broken.sql"),
                    "CREATE TABLE broken_probe (id INT PRIMARY KEY);\nSELECT 1 / 0;\n",
                    StandardCharsets.UTF_8);

            assertThatThrownBy(() -> KnowledgeSchemaInitializerConfiguration.migrate(
                    dataSource, new PathMatchingResourcePatternResolver(), directory.toUri() + "V*.sql"))
                    .isInstanceOf(RuntimeException.class);
            Integer tableExists = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_NAME = 'AGENT_KNOWLEDGE_SCHEMA_MIGRATIONS'",
                    Integer.class);
            if (tableExists != null && tableExists > 0) {
                assertThat(jdbc.queryForObject(
                        "SELECT COUNT(*) FROM " + KnowledgeSchemaInitializerConfiguration.MIGRATION_TABLE,
                        Integer.class)).isZero();
            }
        } finally {
            jdbc.execute("SHUTDOWN");
        }
    }

    @Test
    void prefersPhysicalPrimaryWhenOutboxInitializerIsPresentAndKeepsLogicalPrimary() throws Exception {
        DataSource logical = mock(DataSource.class);
        DataSource physical = h2DataSource();
        JdbcTemplate jdbc = new JdbcTemplate(physical);
        try {
            jdbc.execute("CREATE TABLE " + KnowledgeSchemaInitializerConfiguration.MIGRATION_TABLE
                    + " (script_name VARCHAR(255) PRIMARY KEY, applied_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            for (String script : List.of(
                    "V20260910_001__create_knowledge_schema.sql",
                    "V20260910_002__create_transactional_outbox_schema.sql",
                    "V20260913_001__egon_model_repository.sql",
                    "V20261028_001__add_ingest_generation.sql")) {
                jdbc.update("INSERT INTO " + KnowledgeSchemaInitializerConfiguration.MIGRATION_TABLE
                        + " (script_name) VALUES (?)", script);
            }
            var outbox = mock(OutboxManagedDdlInitializer.class);
            when(outbox.physicalMetadataDataSource("fingerprint")).thenReturn(physical);

            new ApplicationContextRunner()
                    .withUserConfiguration(KnowledgeSchemaInitializerConfiguration.class)
                    .withBean("dataSource", DataSource.class, () -> logical, definition -> definition.setPrimary(true))
                    .withBean("outboxManagedDdlInitializer", OutboxManagedDdlInitializer.class, () -> outbox)
                    .withBean("egonColaShardingRouteFingerprint", String.class, () -> "fingerprint")
                    .withPropertyValues("agent.knowledge.schema-init.enabled=true")
                    .run(context -> {
                        assertThat(context).hasNotFailed();
                        assertThat(context.getBean(DataSource.class)).isSameAs(logical);
                        assertThat(context).hasBean("knowledgeSchemaInitializer");
                        verify(outbox).physicalMetadataDataSource("fingerprint");
                        verify(logical, never()).getConnection();
                    });
        } finally {
            jdbc.execute("SHUTDOWN");
        }
    }

    @Test
    void skipsInitializationWhenDisabled() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        new ApplicationContextRunner()
                .withUserConfiguration(KnowledgeSchemaInitializerConfiguration.class)
                .withBean("dataSource", DataSource.class, () -> dataSource)
                .withPropertyValues("agent.knowledge.schema-init.enabled=false")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean("knowledgeSchemaInitializer");
                    verify(dataSource, never()).getConnection();
                });
    }

    private static DataSource h2DataSource() {
        JdbcDataSource source = new JdbcDataSource();
        source.setURL("jdbc:h2:mem:schema_init_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=PostgreSQL;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=false");
        source.setUser("sa");
        return source;
    }
}
