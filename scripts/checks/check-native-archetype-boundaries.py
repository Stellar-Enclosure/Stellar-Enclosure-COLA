#!/usr/bin/env python3
"""Check native archetype transport dependencies and curated runtime sources."""

from pathlib import Path
import argparse
from functools import lru_cache
import re
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
NS = {"m": "http://maven.apache.org/POM/4.0.0"}
FORBIDDEN = re.compile(r"org\.apache\.dubbo|org\.springframework\.cloud|com\.alibaba\.cloud|"
                       r"org\.springdoc|@EnableDubbo|@Dubbo(Service|Reference)|"
                       r"\b(?:NACOS_|DUBBO_|nacos://)|^\s*(?:dubbo|nacos):", re.MULTILINE)
REQUIRED = {"stellar-enclosure-component-rpc-starter", "stellar-enclosure-tianshu-starter",
            "stellar-enclosure-yuheng-starter-openapi-webmvc"}
RETIRED_DEPENDENCIES = {"stellar-enclosure-component-rpc-tianshu-adapter",
                        "stellar-enclosure-tianshu-http-registration-starter"}
OUTBOX_STARTER = "stellar-enclosure-component-transactional-outbox-starter"
OUTBOX_FAMILIES = {"light", "service", "web"}
OUTBOX_FRAMEWORK = re.compile(r"\btop\.egon\.cola\.component\.outbox\.")
DEFERRED_OUTBOUND = re.compile(
    r"\b(?:afterCommit|executeAfterCommit)\s*\(\s*\(\s*\)\s*->\s*\{?\s*"
    r"(?:\w*EventService|eventService|mqMessageService|transactionalOutbox)\s*\."
)
DIRECT_RABBIT_SEND = re.compile(r"\brabbitTemplate\s*\.\s*(?:convertAndSend|send)\s*\(")
# Each native family owns its contract artifact; the shared artifacts and their Java root are retired.
RETIRED = re.compile(r"top\.egon\.cola\.(?:organization|evaluation)\.facade\b|egon-cola-(?:organization|evaluation)-facade\b")
FROZEN_WIRE = re.compile(r"^\s*package\s+top\.egon\.cola\.(?:organization|evaluation)\.facade\.rpc\.v1\s*;\s*$",
                         re.MULTILINE)


@lru_cache(maxsize=1)
def frozen_wire_identifiers():
    identifiers = set()
    source = ROOT / "source-projects"
    for family in ("light", "service", "web"):
        for proto in (source / ("stellar-enclosure-source-" + family)).rglob("*.proto"):
            if "target" in proto.parts:
                continue
            text = proto.read_text()
            package = re.search(r"^\s*package\s+([\w.]+)\s*;", text, re.M)
            if not package:
                continue
            for service, body in re.findall(r"service\s+(\w+)\s*\{([^}]+)\}", text, re.S):
                name = package[1] + "." + service
                identifiers.add(name)
                identifiers.update(name + "/" + method for method in re.findall(r"rpc\s+(\w+)\s*\(", body))
    return identifiers


def retired_violations(relative, contents):
    """Report a retired shared facade reference; the frozen Protobuf wire package stays allowed.

    Test sources are exempt because the ownership contract test must name the retired root to
    assert it no longer resolves; a real test dependency would fail compilation instead.
    """
    if "/src/test/" in "/" + relative.as_posix():
        return []
    checked = FROZEN_WIRE.sub("", contents)
    for identifier in sorted(frozen_wire_identifiers(), key=len, reverse=True):
        checked = re.sub(re.escape(identifier) + r"(?![\w./])", "FROZEN_WIRE_SELECTOR", checked)
    match = RETIRED.search(checked)
    return [] if match is None else [f"{relative}: retired shared facade reference {match.group()}"]


def java_identity_violations(relative, contents, family):
    failures = []
    if "/src/main/java/" not in "/" + relative.as_posix():
        return failures
    if "adapter" not in relative.parts and any(layer in relative.parts for layer in ("domain", "facade")) and re.search(
            r"import\s+(?:org\.springframework|com\.baomidou|top\.egon\.cola\.platform\.tianquan)", contents):
        failures.append(f"{relative}: framework/security dependency in domain/facade")
    if re.search(r'getHeader\s*\(\s*"X-(?:Tenant-Id|Actor-Id|Actor-Roles)"\s*\)', contents):
        failures.append(f"{relative}: untrusted header identity")
    if family == "agent" and relative.name == "ResearchApiKeyFilter.java" and "@Component" in contents:
        failures.append(f"{relative}: legacy API-key filter remains registered")
    return failures


def outbox_java_violations(relative, contents):
    """Keep Outbox in Infrastructure and reject the former deferred send paths."""
    _, source_root, java_path = ("/" + relative.as_posix()).partition("/src/main/java/")
    if not source_root:
        return []
    packages = Path(java_path).parts[:-1]
    failures = []
    if any(layer in packages for layer in ("domain", "application", "facade")) and "adapter" not in packages:
        if OUTBOX_FRAMEWORK.search(contents):
            failures.append(f"{relative}: Outbox framework dependency outside Infrastructure")
    if "executor" in packages and "command" in packages and DEFERRED_OUTBOUND.search(contents):
        failures.append(f"{relative}: outbound business event deferred until after commit")
    delivery_handler = re.search(r"\b(?:implements\s+DeliveryHandler|extends\s+RabbitDeliveryHandler)\b", contents)
    if "infrastructure" in packages and "mq" in packages and not delivery_handler and DIRECT_RABBIT_SEND.search(contents):
        failures.append(f"{relative}: direct RabbitTemplate send bypasses the Outbox delivery handler")
    return failures


def outbox_dependency_violations(relative, dependency, family):
    owner = Path("pom.xml") if family == "light" else Path(
        f"stellar-enclosure-source-{family}-infrastructure/pom.xml")
    if relative != owner:
        return [f"{relative}: Outbox starter belongs to {owner}"]
    if dependency.find("m:version", NS) is not None or dependency.findtext("m:scope", "compile", NS) != "compile":
        return [f"{relative}: declare Outbox as a version-managed compile dependency"]
    return []


def self_test():
    domain = Path("fixture-domain/src/main/java/example/domain/Order.java")
    adapter = Path("fixture-adapter/src/main/java/example/adapter/facade/Orders.java")
    for dependency in ("org.springframework.security.core.Authentication", "com.baomidou.mybatisplus.core.mapper.BaseMapper",
                       "top.egon.cola.platform.tianquan.jianshen.core.authorization.AuthorizationContext"):
        assert java_identity_violations(domain, "import " + dependency + ";", "agent"), dependency
    assert not java_identity_violations(domain, "import java.util.List;", "agent")
    assert not java_identity_violations(adapter, "import org.springframework.stereotype.Service;", "web")
    assert java_identity_violations(adapter, 'request.getHeader ( "X-Actor-Id" );', "web")
    assert retired_violations(adapter, "import top.egon.cola.organization.facade.Order;")
    assert not retired_violations(adapter, "top.egon.cola.organization.facade.rpc.v1.UserService/GetUser")
    assert retired_violations(adapter, "top.egon.cola.organization.facade.rpc.v1.UserService/UnknownMethod")
    command = Path("src/main/java/example/application/user/executor/command/CreateUserCmdExe.java")
    publisher = Path("src/main/java/example/infrastructure/mq/OutboxMessageService.java")
    assert outbox_java_violations(command, "import top.egon.cola.component.outbox.api.TransactionalOutbox;")
    assert outbox_java_violations(command, "OrganizationTransactionHooks.afterCommit(() -> eventService.publish(event));")
    assert not outbox_java_violations(command, "TransactionHooks.afterCommit(() -> cache.evict(key));")
    assert not outbox_java_violations(command, "eventService.publish(event);")
    assert outbox_java_violations(publisher, "rabbitTemplate.convertAndSend(exchange, key, event);")
    assert not outbox_java_violations(publisher, "transactionalOutbox.enqueue(OutboxMessage.builder().build());")
    dependency = ET.Element("dependency")
    assert not outbox_dependency_violations(Path("pom.xml"), dependency, "light")
    assert outbox_dependency_violations(Path("pom.xml"), dependency, "service")
    assert not outbox_dependency_violations(
        Path("stellar-enclosure-source-web-infrastructure/pom.xml"), dependency, "web")
    ET.SubElement(dependency, "{" + NS["m"] + "}version").text = "0.0.1"
    assert outbox_dependency_violations(Path("pom.xml"), dependency, "light")
    print("PASS: domain framework/security, raw identity, frozen wire and Outbox boundary fixtures")


def check(family):
    source = ROOT / "source-projects" / ("stellar-enclosure-source-" + family)
    failures = []
    dependencies = set()
    outbox_owners = []
    outbox_enqueue = False
    inspected = 0
    for path in sorted(source.rglob("*")):
        if not path.is_file() or "target" in path.relative_to(source).parts:
            continue
        relative = path.relative_to(source)
        if path.name == "pom.xml":
            model = ET.parse(path).getroot()
            for dependency in model.findall("m:dependencies/m:dependency", NS):
                group = dependency.findtext("m:groupId", "", NS)
                artifact = dependency.findtext("m:artifactId", "", NS)
                dependencies.add(artifact)
                if group == "top.egon" and artifact in RETIRED_DEPENDENCIES:
                    failures.append(f"{relative}: retired dependency {group}:{artifact}")
                if family in OUTBOX_FAMILIES and group == "top.egon" and artifact == OUTBOX_STARTER:
                    outbox_owners.append(relative)
                    failures.extend(outbox_dependency_violations(relative, dependency, family))
                if group.startswith(("org.apache.dubbo", "org.springframework.cloud", "com.alibaba.cloud", "org.springdoc")):
                    failures.append(f"{relative}: forbidden direct dependency {group}:{artifact}")
            failures.extend(retired_violations(relative, path.read_text(encoding="utf-8")))
        elif path.suffix in {".java", ".proto", ".yml", ".yaml", ".md", ".example"} or path.name.startswith(".env"):
            inspected += 1
            contents = path.read_text(encoding="utf-8")
            for match in FORBIDDEN.finditer(contents):
                if "/src/test/" in "/" + relative.as_posix() and match.group() == "org.springdoc":
                    continue
                failures.append(f"{relative}:{contents[:match.start()].count(chr(10)) + 1}: {match.group().strip()}")
            failures.extend(java_identity_violations(relative, contents, family))
            failures.extend(retired_violations(relative, contents))
            if family in OUTBOX_FAMILIES and path.suffix == ".java":
                failures.extend(outbox_java_violations(relative, contents))
                if "/src/main/java/" in "/" + relative.as_posix() and "infrastructure" in relative.parts:
                    if OUTBOX_FRAMEWORK.search(contents) and re.search(r"\b\w+\s*\.\s*enqueue\s*\(", contents):
                        outbox_enqueue = True
            if path.name.startswith("bootstrap"):
                failures.append(f"{relative}: retired bootstrap configuration")
    required = REQUIRED if family != "agent" else (REQUIRED - {"stellar-enclosure-component-rpc-starter"}) | {"stellar-enclosure-tianquan-jianshen-starter"}
    missing = required - dependencies
    if missing:
        failures.append(f"missing native dependencies: {', '.join(sorted(missing))}")
    if family in OUTBOX_FAMILIES:
        if len(outbox_owners) != 1:
            failures.append(f"expected one direct Outbox starter dependency, found {len(outbox_owners)}")
        if not outbox_enqueue:
            failures.append("missing Infrastructure call to TransactionalOutbox.enqueue")
    if failures:
        for failure in failures:
            print(f"FAIL {family}: {failure}", file=sys.stderr)
        return False
    print(f"PASS {family}: {inspected} source/config/doc files; required native dependencies present")
    return True


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    families = ("light", "service", "web", "agent")
    parser.add_argument("families", nargs="*", metavar="{light,service,web,agent}")
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()
    unknown = set(args.families) - set(families)
    if unknown:
        parser.error("unknown native families: " + ", ".join(sorted(unknown)))
    self_test()
    if args.self_test:
        return 0
    results = [check(family) for family in (args.families or families)]
    return 0 if all(results) else 1


if __name__ == "__main__":
    sys.exit(main())
