package top.egon.cola.archetype.source.agent.infrastructure.knowledge.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import top.egon.cola.component.outbox.migration.OutboxManagedDdlInitializer;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Pure Spring JDBC schema initializer for the knowledge domain.
 *
 * <p>Executes sorted {@code classpath*:db/migration/V*.sql} scripts idempotently against the
 * physical primary {@link DataSource} (falling back to the configured {@link DataSource} when
 * standalone), recording applied script names in {@code agent_knowledge_schema_migrations}.
 */
@Slf4j
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "agent.knowledge.schema-init", name = "enabled", havingValue = "true", matchIfMissing = true)
public class KnowledgeSchemaInitializerConfiguration {

    public static final String MIGRATION_TABLE = "agent_knowledge_schema_migrations";
    public static final String DEFAULT_LOCATION_PATTERN = "classpath*:db/migration/V*.sql";
    private static final long POSTGRES_ADVISORY_LOCK_KEY = 734918264512093411L;

    @Bean("knowledgeSchemaInitializer")
    @ConditionalOnMissingBean(name = "knowledgeSchemaInitializer")
    public InitializingBean knowledgeSchemaInitializer(
            DataSource dataSource,
            @Qualifier("outboxManagedDdlInitializer") ObjectProvider<OutboxManagedDdlInitializer> outboxInitializer,
            @Qualifier("egonColaShardingRouteFingerprint") ObjectProvider<String> routeFingerprint,
            ResourceLoader resourceLoader) {
        DataSource targetDataSource = resolveTargetDataSource(dataSource, outboxInitializer, routeFingerprint);
        ResourcePatternResolver resolver = resourceLoader instanceof ResourcePatternResolver patternResolver
                ? patternResolver
                : new PathMatchingResourcePatternResolver(resourceLoader);
        return () -> migrate(targetDataSource, resolver, DEFAULT_LOCATION_PATTERN);
    }

    public static DataSource resolveTargetDataSource(
            DataSource dataSource,
            ObjectProvider<OutboxManagedDdlInitializer> outboxInitializer,
            ObjectProvider<String> routeFingerprint) {
        OutboxManagedDdlInitializer initializer = outboxInitializer.getIfAvailable();
        String fingerprint = routeFingerprint.getIfAvailable();
        return (initializer != null && fingerprint != null)
                ? initializer.physicalMetadataDataSource(fingerprint)
                : Objects.requireNonNull(dataSource, "dataSource must not be null");
    }

    public static void migrate(DataSource dataSource,
                               ResourcePatternResolver resourceResolver,
                               String locationPattern) {
        Objects.requireNonNull(dataSource, "dataSource must not be null");
        Objects.requireNonNull(resourceResolver, "resourceResolver must not be null");
        Objects.requireNonNull(locationPattern, "locationPattern must not be null");
        Map<String, Resource> scripts = resolveSortedScripts(resourceResolver, locationPattern);
        try (Connection connection = dataSource.getConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                if (isPostgreSql(connection)) {
                    try (Statement lock = connection.createStatement()) {
                        lock.execute("SELECT pg_advisory_xact_lock(" + POSTGRES_ADVISORY_LOCK_KEY + ")");
                    }
                }
                ensureTrackingTable(connection);
                for (Map.Entry<String, Resource> entry : scripts.entrySet()) {
                    String scriptName = entry.getKey();
                    if (isApplied(connection, scriptName)) {
                        continue;
                    }
                    log.info("Applying knowledge schema migration {}", scriptName);
                    ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
                    populator.setSqlScriptEncoding(StandardCharsets.UTF_8.name());
                    populator.setSeparator(ScriptUtils.EOF_STATEMENT_SEPARATOR);
                    populator.addScript(entry.getValue());
                    populator.populate(connection);
                    recordApplied(connection, scriptName);
                }
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                rollbackQuietly(connection, failure);
                if (failure instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw new IllegalStateException("KNOWLEDGE_SCHEMA_INIT_FAILED", failure);
            } finally {
                restoreAutoCommitQuietly(connection, previousAutoCommit);
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("KNOWLEDGE_SCHEMA_INIT_FAILED", failure);
        }
    }

    private static Map<String, Resource> resolveSortedScripts(ResourcePatternResolver resourceResolver,
                                                              String locationPattern) {
        try {
            Resource[] resources = resourceResolver.getResources(locationPattern);
            Map<String, Resource> sorted = new TreeMap<>();
            for (Resource resource : resources) {
                String filename = resource.getFilename();
                if (filename != null && filename.startsWith("V") && filename.endsWith(".sql")) {
                    sorted.putIfAbsent(filename, resource);
                }
            }
            return sorted;
        } catch (IOException failure) {
            throw new IllegalStateException("KNOWLEDGE_SCHEMA_SCRIPT_DISCOVERY_FAILED: " + locationPattern, failure);
        }
    }

    private static boolean isPostgreSql(Connection connection) throws SQLException {
        String product = connection.getMetaData().getDatabaseProductName();
        return product != null && product.toLowerCase(Locale.ROOT).contains("postgresql");
    }

    private static void ensureTrackingTable(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS " + MIGRATION_TABLE + " ("
                    + "script_name VARCHAR(255) PRIMARY KEY, "
                    + "applied_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP)");
        }
    }

    private static boolean isApplied(Connection connection, String scriptName) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM " + MIGRATION_TABLE + " WHERE script_name = ?")) {
            statement.setString(1, scriptName);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private static void recordApplied(Connection connection, String scriptName) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO " + MIGRATION_TABLE + " (script_name) VALUES (?)")) {
            statement.setString(1, scriptName);
            statement.executeUpdate();
        }
    }

    private static void rollbackQuietly(Connection connection, Exception primary) {
        try {
            connection.rollback();
        } catch (SQLException suppressed) {
            primary.addSuppressed(suppressed);
        }
    }

    private static void restoreAutoCommitQuietly(Connection connection, boolean autoCommit) {
        try {
            connection.setAutoCommit(autoCommit);
        } catch (SQLException ignored) {
            // Connection is closing via try-with-resources.
        }
    }
}
