package top.egon.cola.archetype.source.service.infrastructure.migration;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RepositoryMigrationConventionTest {

    @Test
    void primaryRoleManifestMatchesTheUnchangedHistoryAndNewMigration() throws Exception {
        var resources = getClass().getClassLoader();
        try (var manifestStream = resources.getResourceAsStream("db/egon-mp/repository-manifest.json")) {
            var manifest = new ObjectMapper().readTree(manifestStream);
            assertThat(manifest.path("family").asText()).isEqualTo("service");

            var scripts = manifest.path("scripts");
            assertThat(java.util.stream.StreamSupport.stream(scripts.spliterator(), false)
                    .map(script -> script.path("version").asText()).toList())
                    .containsExactly("20260913_001", "20261027_001", "20261201_001", "20261201_002");
            var digest = MessageDigest.getInstance("SHA-256");
            for (var script : scripts) {
                try (var sqlStream = resources.getResourceAsStream(script.path("path").asText())) {
                    byte[] sql = sqlStream.readAllBytes();
                    assertThat(HexFormat.of().formatHex(digest.digest(sql)))
                            .isEqualTo(script.path("sha256").asText());
                }
            }
            try (var lifecycle = resources.getResourceAsStream(scripts.get(2).path("path").asText())) {
                assertThat(new String(lifecycle.readAllBytes(), StandardCharsets.UTF_8)).contains(
                        "current_setting('egon_migration.role') = 'MASTER_DATA'",
                        "current_setting('egon_migration.role') = 'SHARD'",
                        "UNIQUE (tenant_id, code, deleted_at)",
                        "UNIQUE (tenant_id, exam_id, deleted_at)",
                        "UNIQUE (tenant_id, exam_id, student_id, deleted_at)");
            }
            try (var outbox = resources.getResourceAsStream(scripts.get(3).path("path").asText())) {
                assertThat(new String(outbox.readAllBytes(), StandardCharsets.UTF_8))
                        .contains("CREATE SCHEMA IF NOT EXISTS egon_outbox",
                                "to_regclass('egon_outbox.egon_cola_outbox_message')",
                                "OUTBOX_COMPONENT_SCHEMA_REQUIRED")
                        .doesNotContain("CREATE TABLE", "ddl_history");
            }
        }
    }
}
