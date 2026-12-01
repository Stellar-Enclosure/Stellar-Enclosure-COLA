package top.egon.cola.archetype.source.service.support;

import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.Validation;
import org.apache.shardingsphere.driver.yaml.YamlJDBCConfiguration;
import org.apache.shardingsphere.infra.util.yaml.YamlEngine;
import org.apache.shardingsphere.readwritesplitting.yaml.config.YamlReadwriteSplittingRuleConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import top.egon.cola.component.common.core.validation.ValidationUtils;
import top.egon.cola.component.common.mybatis.autoconfigure.EgonColaMybatisPlusProperties;
import top.egon.cola.component.common.mybatis.routing.EgonColaTwoLevelRouteStrategy;
import top.egon.cola.component.common.mybatis.routing.EgonColaRoutingProfileBO;
import top.egon.cola.component.common.mybatis.sharding.EgonColaShardingProperties;
import top.egon.cola.component.common.mybatis.sharding.bootstrap.EgonColaShardingTopologyValidator;
import top.egon.cola.component.common.mybatis.sharding.bootstrap.EgonColaShardingYamlLoader;
import top.egon.cola.component.common.mybatis.sharding.strategy.EgonColaComplexTenantThenBusinessShardingStrategy;
import top.egon.cola.component.common.mybatis.sharding.strategy.EgonColaShardingStrategyFactory;
import top.egon.cola.component.common.mybatis.sharding.strategy.EgonColaSingleTableShardingStrategy;
import top.egon.cola.component.common.mybatis.sharding.strategy.EgonColaStandardTenantIdShardingStrategy;
import top.egon.cola.component.common.mybatis.sharding.strategy.EgonColaTechnicalGroupShardingStrategy;

import top.egon.cola.component.tianshu.configdata.DdcConfigDataLoader;
import top.egon.cola.component.tianshu.format.DdcConfigCanonicalJson;
import top.egon.cola.component.tianshu.model.config.DdcConfigBaselineVO;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

class ShardingReadwriteConfigurationTest {

    @Test
    void profileBindsEachPhysicalGroupAndEmitsReadwriteRules(@TempDir Path temporary) throws Exception {
        Path baseline = writeBaseline(temporary);
        try (var validators = Validation.buildDefaultValidatorFactory()) {
            var validation = new ValidationUtils(validators.getValidator());
            String devBusinessFingerprint = null;
            for (String profile : List.of("dev,readwrite", "test,readwrite", "prod,readwrite", "dev,readwrite,outbox")) {
                try (var context = new AnnotationConfigApplicationContext()) {
                    TestPropertyValues.of(
                            "spring.profiles.active=" + profile,
                            "APP_DATASOURCE_MODE=SHARDING",
                            "EVALUATION_SHARDING_USERNAME=test",
                            "EVALUATION_SHARDING_PASSWORD=test",
                            "EVALUATION_SHARDING_MASTER_DATA_URL=jdbc:postgresql://localhost/master",
                            "EVALUATION_SHARDING_MASTER_DATA_REPLICA_URL=jdbc:postgresql://localhost/master_replica",
                            "EVALUATION_SHARDING_SHARD_0_URL=jdbc:postgresql://localhost/shard_0",
                            "EVALUATION_SHARDING_SHARD_0_REPLICA_URL=jdbc:postgresql://localhost/shard_0_replica",
                            "EVALUATION_SHARDING_SHARD_1_URL=jdbc:postgresql://localhost/shard_1",
                            "EVALUATION_SHARDING_SHARD_1_REPLICA_URL=jdbc:postgresql://localhost/shard_1_replica"
                    ).applyTo(context);
                    if ("prod,readwrite".equals(profile)) {
                        TestPropertyValues.of(
                                "TIANSHU_CONFIG_ENABLED=false",
                                "TIANSHU_CONFIG_BASELINE_FILE=" + baseline,
                                "TIANSHU_TENANT_ID=1001",
                                "TIANSHU_BIZ_CODE=topology",
                                "TIANSHU_APP_CODE=topology",
                                "APP_ENV=prod",
                                "TIANSHU_CONFIG_TARGET_BINDING_ID=topology-prod",
                                "TIANSHU_CONFIG_TARGET_BINDING_REVISION=3",
                                "CLUSTER_ID=test-cluster",
                                "POD_NAMESPACE=test-namespace",
                                "WORKLOAD_UID=test-workload",
                                "CONTAINER_NAME=application"
                        ).applyTo(context);
                    }
                    new ConfigDataApplicationContextInitializer().initialize(context);
                    if ("prod,readwrite".equals(profile)) {
                        var loaded = DdcConfigDataLoader.baselineMetadataOrNull(context.getEnvironment());
                        assertThat(loaded).isNotNull();
                        assertThat(loaded.targetBinding().getBindingId()).isEqualTo("topology-prod");
                    }
                    var binder = Binder.get(context.getEnvironment());
                    var sharding = binder.bind(EgonColaShardingProperties.PREFIX, Bindable.of(EgonColaShardingProperties.class)).get();
                    assertThat(sharding.getMode()).as(profile).isEqualTo(EgonColaShardingProperties.ModeEnum.SHARDING_READWRITE);
                    assertThat(sharding.getDataSources()).as(profile).hasSize(6);
                    var route = new EgonColaTwoLevelRouteStrategy(validation);
                    var yamlLoader = new EgonColaShardingYamlLoader(new EgonColaShardingStrategyFactory(validation, Map.of(
                            "SINGLE", new EgonColaSingleTableShardingStrategy(),
                            "STANDARD_TENANT_ID", new EgonColaStandardTenantIdShardingStrategy(),
                            "TECHNICAL_GROUP", new EgonColaTechnicalGroupShardingStrategy(),
                            "COMPLEX_TENANT_THEN_BUSINESS", new EgonColaComplexTenantThenBusinessShardingStrategy(route))),
                            new DefaultResourceLoader(), context.getEnvironment());
                    var topology = new EgonColaShardingTopologyValidator(validation).validate(sharding, yamlLoader.load(sharding));
                    String migration = new ClassPathResource("db/egon-mp/V20261027_001__align_readwrite_shard_tables.sql")
                            .getContentAsString(StandardCharsets.UTF_8);
                    var sharded = topology.profiles().values().stream()
                            .filter(table -> table.kind() == EgonColaRoutingProfileBO.TableKindEnum.TENANT_LEGACY).toList();
                    assertThat(sharded).as(profile).isNotEmpty();
                    for (var table : sharded) {
                        assertThat(migration.indexOf("LOCK TABLE " + table.logicalTable() + "_0, "
                                + table.logicalTable() + "_1 IN ACCESS EXCLUSIVE MODE"))
                                .isBetween(0, migration.indexOf("IF EXISTS (SELECT 1 FROM " + table.logicalTable() + "_0"));
                        var nodes = table.actualNodes().values().stream().flatMap(java.util.List::stream).toList();
                        assertThat(nodes).as(profile).hasSize(2);
                        for (int index = 0; index < 2; index++) {
                            assertThat(nodes.get(index).group()).isEqualTo("shard_" + index);
                            assertThat(nodes.get(index).table()).isEqualTo(table.logicalTable() + "_t" + index);
                            assertThat(migration).contains("ALTER TABLE " + table.logicalTable() + "_" + index
                                    + " RENAME TO " + table.logicalTable() + "_t" + index);
                            assertThat(migration).contains("EXISTS (SELECT 1 FROM " + table.logicalTable() + "_" + index + " LIMIT 1)");
                        }
                    }
                    var configuration = YamlEngine.unmarshal(new String(topology.yaml(), StandardCharsets.UTF_8), YamlJDBCConfiguration.class);
                    var rules = configuration.getRules().stream().filter(YamlReadwriteSplittingRuleConfiguration.class::isInstance)
                            .map(YamlReadwriteSplittingRuleConfiguration.class::cast).findFirst().orElseThrow();
                    for (String group : new String[]{"master_data", "shard_0", "shard_1"}) {
                        assertThat(rules.getDataSourceGroups().get(group).getWriteDataSourceName()).as(profile).isEqualTo(group);
                        assertThat(rules.getDataSourceGroups().get(group).getReadDataSourceNames()).as(profile).containsExactly(group + "_replica");
                        assertThat(rules.getDataSourceGroups().get(group).getTransactionalReadQueryStrategy()).as(profile).isEqualTo("DYNAMIC");
                    }
                    var mybatis = binder.bind(EgonColaMybatisPlusProperties.PREFIX, Bindable.of(EgonColaMybatisPlusProperties.class)).get();
                    var ddl = mybatis.getDdl();
                    assertThat(ddl.isAutoMigrate()).as(profile).isFalse();
                    String outboxAutoDdl = "egon.cola.component.transactional-outbox.storage.mp.auto-initialize-ddl";
                    assertThat(context.getEnvironment().getProperty(outboxAutoDdl, Boolean.class)).as(profile).isFalse();
                    if ("dev,readwrite".equals(profile)) {
                        devBusinessFingerprint = topology.fingerprint();
                    }
                    if (profile.endsWith(",outbox")) {
                        var technical = List.of("egon_cola_outbox_message", "egon_cola_outbox_queue_member",
                                "egon_cola_outbox_queue_lease");
                        for (String name : technical) {
                            var routing = topology.profiles().get(name);
                            assertThat(routing.kind()).isEqualTo(EgonColaRoutingProfileBO.TableKindEnum.TECHNICAL_GROUP);
                            assertThat(routing.tenantSlotMap().values()).containsExactlyInAnyOrder("master_data", "shard_0", "shard_1");
                            assertThat(routing.actualNodes().values().stream().flatMap(List::stream))
                                    .allSatisfy(node -> assertThat(node.schema()).isEqualTo("egon_outbox"));
                        }
                        assertThat(topology.profiles().get("ddl_history").kind())
                                .isEqualTo(EgonColaRoutingProfileBO.TableKindEnum.SINGLE);
                        assertThat(ddl.getTargets()).hasSize(6);
                        assertThat(ddl.getTargets().stream().filter(target -> "egon_outbox".equals(target.schema())))
                                .hasSize(3).allSatisfy(target -> assertThat(target.manifestResource())
                                        .isEqualTo("classpath:db/egon-outbox-mp/manifest.json"));
                        assertThat(ddl.getPreviousRouteExclusions()).containsExactly(List.of(technical.get(0),
                                technical.get(1), technical.get(2), "ddl_history"));
                        assertThat(mybatis.getTenantId().getIgnoredTables())
                                .containsExactlyInAnyOrderElementsOf(ddl.getPreviousRouteExclusions().getFirst());
                        var previous = new TreeMap<>(topology.profiles());
                        ddl.getPreviousRouteExclusions().getFirst().forEach(previous::remove);
                        assertThat(EgonColaShardingTopologyValidator.fingerprint(previous, topology.schemas()))
                                .isEqualTo(devBusinessFingerprint);
                    } else {
                        assertThat(ddl.getTargets()).as(profile).hasSize(3);
                        assertThat(mybatis.getTenantId().getIgnoredTables()).as(profile).isEmpty();
                        assertThat(topology.profiles()).doesNotContainKey("egon_cola_outbox_message");
                    }
                    TestPropertyValues.of("EGON_MP_AUTO_MIGRATE=true").applyTo(context);
                    var optedIn = Binder.get(context.getEnvironment()).bind(EgonColaMybatisPlusProperties.PREFIX,
                            Bindable.of(EgonColaMybatisPlusProperties.class)).get().getDdl();
                    assertThat(optedIn.isAutoMigrate()).as(profile).isTrue();
                    assertThat(context.getEnvironment().getProperty(outboxAutoDdl, Boolean.class)).as(profile).isTrue();
                }
            }
        }
    }

    private static Path writeBaseline(Path temporary) throws Exception {
        var body = (ObjectNode) DdcConfigCanonicalJson.parse("""
                {"schemaVersion":"1",
                 "scope":{"tenantId":"1001","bizCode":"topology","env":"prod",
                          "appCode":"topology","resourceName":"application.yml"},
                 "source":{"configId":"42","revision":"43"},
                 "enabled":true,"contentSha256":"sha256:%s","restartDigest":"sha256:%s",
                 "rules":[],"restartValues":{},"hotSeed":{},"startupDependencies":{},"secretReferences":{},
                 "targetBindings":[{"bindingId":"topology-prod","bindingRevision":"3","clusterId":"test-cluster",
                      "kubernetesNamespace":"test-namespace","workloadKind":"Deployment","workloadName":"topology",
                      "workloadUid":"test-workload","containerName":"application"}]}
                """.formatted("0".repeat(64), "0".repeat(64)).getBytes(StandardCharsets.UTF_8));
        var mapper = Jackson2ObjectMapperBuilder.json().build();
        var draft = mapper.treeToValue(body, DdcConfigBaselineVO.class);
        body.put("restartDigest", DdcConfigCanonicalJson.restartDigest(draft));
        body.put("contentSha256", DdcConfigCanonicalJson.contentSha256(mapper.treeToValue(body, DdcConfigBaselineVO.class)));
        return Files.writeString(temporary.resolve("baseline.json"), body.toString());
    }
}
