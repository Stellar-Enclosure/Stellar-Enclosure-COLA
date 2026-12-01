#!/usr/bin/env python3
"""Check Java source boundaries and optionally inspect the resolved Agent runtime."""

import argparse
import hashlib
import json
from pathlib import Path
import re
import sys
import tempfile
import xml.etree.ElementTree as ET


NS = {"m": "http://maven.apache.org/POM/4.0.0"}
FAMILIES = ("light", "service", "web", "agent")
RETIRED_DISCOVERY = {
    ("org.springframework.cloud", "spring-cloud-starter-bootstrap"),
    ("com.alibaba.cloud", "spring-cloud-starter-alibaba-nacos-discovery"),
    ("com.alibaba.cloud", "spring-cloud-starter-alibaba-nacos-config"),
}
AI = {
    ("top.egon", "stellar-enclosure-component-agent-flow-starter"),
    ("org.springframework.ai", "spring-ai-openai"),
    ("org.springframework.ai", "spring-ai-mcp"),
}
CORE = ("top.egon", "stellar-enclosure-component-common-core")
SHARED_FACADES = frozenset({"egon-cola-organization-facade", "egon-cola-evaluation-facade"})
FACADE_FAMILIES = ("service", "web")


def value(node, name):
    return node.findtext("m:" + name, default="", namespaces=NS).strip()


def declarations(pom):
    """Managed BOM entries and test/provided dependencies are not runtime edges."""
    return {(value(d, "groupId"), value(d, "artifactId"))
            for d in pom.findall("m:dependencies/m:dependency", NS)
            if value(d, "scope") not in ("test", "provided", "system")}


def native(coordinate):
    group, artifact = coordinate
    return group == "top.egon" and artifact.startswith((
        "stellar-enclosure-component-rpc-", "stellar-enclosure-tianshu",
        "stellar-enclosure-yuheng-starter-openapi"))


AGENT_TECHNICAL = frozenset({
    ("top.egon", "stellar-enclosure-tianshu-starter"),
    ("top.egon", "stellar-enclosure-yuheng-starter-openapi-webmvc"),
    ("top.egon", "stellar-enclosure-tianquan-jianshen-starter"),
})
AGENT_TECHNICAL_RUNTIME = AGENT_TECHNICAL | {
    ("top.egon", "stellar-enclosure-component-rpc-api"), ("top.egon", "stellar-enclosure-component-rpc-common"),
    ("top.egon", "stellar-enclosure-component-rpc-provider-starter"), ("top.egon", "stellar-enclosure-component-rpc-consumer-starter"),
    ("top.egon", "stellar-enclosure-component-rpc-starter"), ("top.egon", "stellar-enclosure-yuheng-starter-openapi"),
}


def agent_violations(coordinates, runtime=False):
    failures = []
    for group, artifact in sorted(coordinates):
        approved = (group, artifact) in (AGENT_TECHNICAL_RUNTIME if runtime else AGENT_TECHNICAL)
        retired_discovery = (group, artifact) in RETIRED_DISCOVERY or group.startswith("com.alibaba.nacos") or "nacos" in artifact
        if retired_discovery or (native((group, artifact)) and not approved) or (
                group.startswith("org.apache.dubbo")
                or (group.startswith("org.apache.shardingsphere") and not runtime)
                or (group == "top.egon" and artifact.endswith("-admin"))):
            failures.append(f"agent: forbidden runtime dependency {group}:{artifact}")
    for group, artifact in sorted((AI | {CORE}) - coordinates):
        failures.append(f"agent: missing required dependency {group}:{artifact}")
    if runtime and not any(g == "com.google.adk" for g, _ in coordinates):
        failures.append("agent: resolved Agent Flow runtime must retain Google ADK")
    return failures


def runtime_coordinates(text):
    return {(m[0], m[1]) for m in re.findall(
        r"(?:^|\s)([\w.-]+):([\w.-]+):(jar|pom|war):[^\s]+", text, re.M)}


def persistence_violations(root, family):
    """Check the source-owned MP boundary without connecting to a database."""
    failures = []
    java = [path for path in root.rglob("*.java") if "/src/main/java/" in path.as_posix() and "/target/" not in path.as_posix()]
    for path in java:
        text = path.read_text()
        if any(token in text for token in ("EgonColaIService", "EgonColaServiceImpl", "QueryChainWrapper", ".lambdaQuery(", ".query().")):
            failures.append(f"{family}: obsolete persistence API in {path.name}")
        if "/domain/" in path.as_posix() and "component.common.mybatis" in text:
            failures.append(f"{family}: domain depends on MP in {path.name}")
    if family == "agent":
        migrations = [path.name for path in root.rglob("V20260913_001__egon_model_repository.sql") if "/target/" not in path.as_posix()]
        if len(migrations) != 1:
            failures.append("agent: expected exactly one forward model correction")
        return failures
    repositories = [path for path in java if path.name.endswith("Repository.java") and "extends EgonColaRepository<" in path.read_text()]
    expected = 5 if family.startswith("service") else 8
    if len(repositories) != expected:
        failures.append(f"{family}: expected {expected} concrete repositories, found {len(repositories)}")
    manifests = [path for path in root.rglob("repository-manifest.json") if "/target/" not in path.as_posix()]
    if len(manifests) != 1:
        failures.append(f"{family}: expected one managed DDL manifest")
    else:
        manifest = json.loads(manifests[0].read_text())
        scripts = manifest.get("scripts", [])
        expected_scripts = [("20260913_001", "db/egon-mp/V20260913_001__initialize_repository_schema.sql")]
        if family == "light":
            expected_scripts.append(("20261015_001", "db/egon-mp/V20261015_001__scope_user_uniqueness_to_tenant.sql"))
        expected_scripts.append(("20261027_001", "db/egon-mp/V20261027_001__align_readwrite_shard_tables.sql"))
        forward_migrations = {
            "light": "db/egon-mp/V20261201_001__scope_teaching_and_authorization_uniqueness.sql",
            "service": "db/egon-mp/V20261201_001__scope_business_keys_to_tenant_and_soft_delete.sql",
            "web": "db/egon-mp/V20261201_001__scope_business_keys_to_tenant_and_soft_delete.sql",
        }
        if family in forward_migrations:
            expected_scripts.append(("20261201_001", forward_migrations[family]))
            expected_scripts.append(("20261201_002",
                                     "db/egon-mp/V20261201_002__prepare_transactional_outbox_schema.sql"))
        if manifest.get("family") != family or [(s.get("version"), s.get("path")) for s in scripts] != expected_scripts:
            failures.append(f"{family}: incorrect managed DDL manifest")
        for script in scripts:
            resource = manifests[0].parents[2] / script["path"]
            if not resource.is_file() or hashlib.sha256(resource.read_bytes()).hexdigest() != script["sha256"]:
                failures.append(f"{family}: managed DDL checksum mismatch")
    return failures


def shared_facade_violations(coordinates):
    """The retired cross-family facade artifacts must not be a dependency of any source project."""
    return [f"retired shared facade dependency {group}:{artifact}"
            for group, artifact in sorted(coordinates) if artifact in SHARED_FACADES]


def facade_violations(root, family):
    """Every facade family publishes its own Protobuf contract and consumes it locally."""
    poms = [root / "pom.xml", *sorted(root.glob("*/pom.xml"))]
    coordinates = set().union(*(declarations(ET.parse(pom).getroot()) for pom in poms))
    failures = shared_facade_violations(coordinates)
    facade = root / (root.name + "-facade")
    if not list(facade.glob("src/main/proto/**/*.proto")):
        failures.append("missing local facade Protobuf contract")
    if not any(artifact == facade.name for _, artifact in coordinates):
        failures.append("missing local facade consumer")
    return [f"{family}: {failure}" for failure in failures]


def module_violations(pom, family):
    artifact = value(pom, "artifactId")
    suffixes = () if family.startswith("light") else ("common", "domain", "application", "infrastructure", "adapter", "starter")
    if family in FACADE_FAMILIES:
        suffixes += ("facade",)
    expected = {artifact + "-" + suffix for suffix in suffixes}
    modules = [(module.text or "").strip() for module in pom.findall("m:modules/m:module", NS)]
    if len(modules) != len(expected) or set(modules) != expected:
        return [f"{family}: unexpected module topology {modules}; expected {sorted(expected)}"]
    return []


def retired_family_violations(root):
    return [f"retired Open archetype path: {path.relative_to(root)}"
            for directory in ("source-projects", "definitions")
            for path in sorted((root / directory).glob("*-open"))]


def cqers_violations(root, family):
    """Check real application inputs, matching executors and their entry-point calls."""
    failures = []
    sources = [p for p in root.rglob("*.java")
               if "/src/main/java/" in p.as_posix() and "target" not in p.relative_to(root).parts]
    callers = "\n".join(p.read_text(encoding="utf-8") for p in sources)
    expected = set()
    for path in sources:
        if path.name == "package-info.java" or path.parent.name not in ("command", "query", "event"):
            continue
        if path.parent.parent.name != "pojo" or "application" not in path.parts:
            continue
        kind = path.parent.name
        suffix = {"command": "Command", "query": "Query", "event": "Event"}[kind]
        if not path.stem.endswith(suffix):
            failures.append(f"{family}: unexpected {kind} input name {path}")
            continue
        exe_name = (path.stem[:-len("Command")] + "CmdExe" if kind == "command" else path.stem + "Exe")
        exe = path.parent.parent.parent / "executor" / kind / (exe_name + ".java")
        expected.add(exe)
        if not exe.is_file():
            failures.append(f"{family}: {path.name} has no matching {exe_name}")
            continue
        text = exe.read_text(encoding="utf-8")
        if not re.search(r"\bexecute\s*\([^)]*\b" + re.escape(path.stem) + r"\b", text, re.DOTALL):
            failures.append(f"{family}: {exe_name} does not execute {path.stem}")
        bean = exe_name[0].lower() + exe_name[1:]
        if not re.search(r"\b" + re.escape(bean) + r"\.execute\s*\(", callers):
            failures.append(f"{family}: {exe_name} is not invoked by an entry point")
    if not expected:
        failures.append(f"{family}: no CQERS inputs found")
    for path in sources:
        if path.name.endswith("Exe.java") and "executor" in path.parts and path not in expected:
            failures.append(f"{family}: executor without matching application input: {path}")
    return failures


def self_test():
    assert agent_violations(AI), "missing Common must fail"
    assert agent_violations(AI | {CORE} | RETIRED_DISCOVERY), "retired discovery must fail"
    assert agent_violations(AI | {CORE, ("top.egon", "stellar-enclosure-component-rpc-starter")}), "undeclared native integration must fail"
    assert not agent_violations(AI | {CORE, ("io.grpc", "grpc-core")}), "ADK gRPC is permitted"
    assert agent_violations(AI | {CORE, ("org.apache.shardingsphere", "shardingsphere-jdbc")})
    assert not agent_violations(AI | {CORE, ("com.google.adk", "google-adk"),
                                     ("org.apache.shardingsphere", "shardingsphere-jdbc")}
                                | AGENT_TECHNICAL_RUNTIME, runtime=True), "MP-owned ShardingSphere runtime stays allowed"
    assert not agent_violations(AI | {CORE} | AGENT_TECHNICAL), "approved Agent SDK owners pass"
    for retired in ("stellar-enclosure-component-rpc-tianshu-adapter", "stellar-enclosure-tianshu-http-registration-starter"):
        assert agent_violations(AI | {CORE} | AGENT_TECHNICAL | {("top.egon", retired)}), retired
    assert agent_violations(AI | {CORE, ("top.egon", "stellar-enclosure-tianshu-admin")}), "Agent admin dependency fails"
    assert agent_violations(AI | {CORE, ("top.egon", "stellar-enclosure-tianquan-jianshen-admin")}), "Agent identity admin dependency fails"
    pom = ET.fromstring('<project xmlns="http://maven.apache.org/POM/4.0.0"><dependencyManagement><dependencies><dependency><groupId>top.egon</groupId><artifactId>stellar-enclosure-component-rpc-starter</artifactId></dependency></dependencies></dependencyManagement></project>')
    assert not declarations(pom), "managed dependencies must not become runtime edges"
    assert runtime_coordinates('[INFO] +- io.grpc:grpc-core:jar:1.76.2:compile') == {("io.grpc", "grpc-core")}
    assert shared_facade_violations({("top.egon", "egon-cola-organization-facade")}), "shared facade must fail"
    assert not shared_facade_violations({("top.egon.internal.archetype.source", "stellar-enclosure-source-web-facade")}), "owned facade coordinates must pass"
    agent = ET.fromstring('<project xmlns="http://maven.apache.org/POM/4.0.0"><artifactId>fixture-agent</artifactId><modules>'
                          + ''.join('<module>fixture-agent-' + suffix + '</module>' for suffix in
                                    ("common", "domain", "application", "infrastructure", "adapter", "starter"))
                          + '</modules></project>')
    assert not module_violations(agent, "agent"), "six-layer Agent passes"
    ET.SubElement(agent.find("m:modules", NS), "{" + NS["m"] + "}module").text = "fixture-agent-extra"
    assert module_violations(agent, "agent"), "extra module must fail"
    with tempfile.TemporaryDirectory(prefix="cqers-check-") as temp:
        assert not retired_family_violations(Path(temp))
        retired = Path(temp) / "definitions/stellar-enclosure-archetype-light-open"
        retired.mkdir(parents=True)
        assert retired_family_violations(Path(temp)), "retired Open family must fail"
        fixture = Path(temp) / "src/main/java/example/application/user"
        model = fixture / "pojo/command/CreateUserCommand.java"
        model.parent.mkdir(parents=True)
        model.write_text("class CreateUserCommand {}", encoding="utf-8")
        assert cqers_violations(Path(temp), "fixture"), "missing executor must fail"
        executor = fixture / "executor/command/CreateUserCmdExe.java"
        executor.parent.mkdir(parents=True)
        executor.write_text("class CreateUserCmdExe { void execute(CreateUserCommand command) {} }", encoding="utf-8")
        assert cqers_violations(Path(temp), "fixture"), "uninvoked executor must fail"
        caller = fixture / "manage/UserManage.java"
        caller.parent.mkdir(parents=True)
        caller.write_text("class UserManage { void call() { createUserCmdExe.execute(null); } }", encoding="utf-8")
        assert not cqers_violations(Path(temp), "fixture"), "matched and invoked executor must pass"
    print("PASS: missing Common/native injection/Agent infrastructure/BOM/runtime parser/shared facade/extra-module fixtures")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[2])
    parser.add_argument("--runtime-trees", type=Path, help="Directory containing the Agent Maven runtime tree as agent.txt")
    parser.add_argument("--effective-poms", type=Path, help="Directory containing the Agent effective reactor POM as agent.xml")
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()
    self_test()
    if args.self_test:
        return 0
    failures = retired_family_violations(args.root)
    agent = args.root / "source-projects" / "stellar-enclosure-source-agent"
    coords = set()
    for path in [agent / "pom.xml", *sorted(agent.glob("*/pom.xml"))]:
        declared = declarations(ET.parse(path).getroot())
        coords.update(declared)
        for coordinate in declared & AGENT_TECHNICAL:
            if not path.parent.name.endswith("-starter") and not (
                    path.parent.name.endswith("-adapter") and coordinate[1] == "stellar-enclosure-tianquan-jianshen-starter"):
                failures.append(f"agent: technical SDK in wrong module {path.parent.name}: {coordinate[1]}")
    failures.extend(agent_violations(coords))
    if args.effective_poms:
        effective = ET.parse(args.effective_poms / "agent.xml").getroot()
        projects = [effective] if effective.tag.endswith("project") else effective.findall("m:project", NS)
        failures.extend(agent_violations(set().union(*(declarations(p) for p in projects))))
    if args.runtime_trees:
        text = (args.runtime_trees / "agent.txt").read_text()
        failures.extend(agent_violations(runtime_coordinates(text), runtime=True))
    print(f"CHECK agent: {len(coords)} declared runtime coordinates; managed BOMs excluded")
    for family in FAMILIES:
        source = args.root / "source-projects" / ("stellar-enclosure-source-" + family)
        failures.extend(module_violations(ET.parse(source / "pom.xml").getroot(), family))
        failures.extend(persistence_violations(source, family))
        failures.extend(cqers_violations(source, family))
        if family in FACADE_FAMILIES:
            failures.extend(facade_violations(source, family))
    for failure in failures:
        print("ERROR: " + failure, file=sys.stderr)
    if failures:
        return 1
    print("PASS: Java archetype structure and Agent dependency boundaries")
    return 0


if __name__ == "__main__":
    sys.exit(main())
