import hashlib
import json
import os
import re
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
VERSIONS = (ROOT / "VERSIONS").read_text(encoding="utf-8").strip().splitlines()[0].strip()
VERSION_MATCH = re.fullmatch(r"(\d+)\.(\d+)\.(\d+)\.(\d+)\+R(\d{4})", VERSIONS)
if VERSION_MATCH is None:
    raise AssertionError(f"VERSIONS must use MAJOR.MINOR.BUILD.PATCH+RYYYY: {VERSIONS}")
MAJOR, MINOR, BUILD, PATCH, YEAR = VERSION_MATCH.groups()
OCI_VERSION = f"{MAJOR}.{MINOR}.{BUILD}.{PATCH}-R{YEAR}"
SEMVER_VERSION = f"{MAJOR}.{MINOR}.{BUILD}+R{YEAR}.{PATCH}"
REQUIRED_SECRETS = [
    "BRAINID_DATASOURCE_PASSWORD",
    "BRAINID_RABBITMQ_PASSWORD",
    "BRAINID_AUTH_CLIENTS_UC_SECRET",
    "BRAINID_AUTH_CLIENTS_MGT_SECRET",
    "BRAINID_AUTH_UC_CLIENT_SECRET",
    "BRAINID_AUTH_MGT_CLIENT_SECRET",
]
SECRET_NAME = r"[A-Z0-9_]*(?:PASSWORD|PASSWD|SECRET|TOKEN)[A-Z0-9_]*"
PLACEHOLDER_VALUE = re.compile(r"^\$\{[A-Z0-9_]+(?::\?[^}]*|:-[^}]*)?\}$")


def read(relative):
    return (ROOT / relative).read_text(encoding="utf-8")


def server_blocks(configuration):
    blocks = []
    lines = configuration.splitlines()
    index = 0
    while index < len(lines):
        if lines[index].strip() != "server {":
            index += 1
            continue
        depth = 0
        block = []
        while index < len(lines):
            line = lines[index]
            block.append(line)
            depth += line.count("{") - line.count("}")
            index += 1
            if depth == 0:
                break
        blocks.append("\n".join(block))
    return blocks


class ComposeSecretsTest(unittest.TestCase):
    def test_generic_compose_requires_secrets_without_fallbacks(self):
        compose = read("deploy/docker-compose.yml")
        self.assertNotIn("changemechangeme", compose)
        self.assertNotIn("BRAINID_DATASOURCE_PASSWORD:-", compose)
        self.assertNotIn("BRAINID_RABBITMQ_PASSWORD:-", compose)
        for name in REQUIRED_SECRETS:
            self.assertIn(f"{name}=${{{name}:?{name} is required}}", compose)

    def test_1panel_compose_requires_secrets_and_has_no_inline_values(self):
        compose = read("deploy/docker-compose-1panel.yml")
        for name in [
            *REQUIRED_SECRETS,
            "BRAINID_REDIS_PASSWORD",
            "BRAINID_ELASTICSEARCH_PASSWORD",
        ]:
            self.assertIn(f"{name}=${{{name}:?{name} is required}}", compose)
        environment = compose.split("environment:", 1)[1].split("ports:", 1)[0]
        secret_lines = 0
        for line in environment.splitlines():
            match = re.match(rf"^\s*(?:-\s*)?({SECRET_NAME})=(.*)$", line)
            if not match:
                continue
            secret_lines += 1
            value = match.group(2).strip()
            self.assertRegex(
                value,
                PLACEHOLDER_VALUE,
                f"{match.group(1)} must use a compose placeholder, got {value!r}",
            )
        self.assertGreaterEqual(secret_lines, 9)

    def test_compose_files_have_no_literal_secret_assignments(self):
        for path in [
            "deploy/docker-compose.yml",
            "deploy/docker-compose-1panel.yml",
            "deploy/docker-compose.local.yml",
        ]:
            with self.subTest(path=path):
                for line in read(path).splitlines():
                    match = re.match(rf"^\s*(?:-\s*)?({SECRET_NAME})=(.*)$", line)
                    if not match:
                        continue
                    value = match.group(2).strip()
                    self.assertTrue(
                        value == "" or PLACEHOLDER_VALUE.match(value),
                        f"{path}: {match.group(1)}={value}",
                    )

    def test_env_example_ships_empty_secret_values(self):
        example = read("deploy/.env.example")
        for name in [*REQUIRED_SECRETS, "BRAINID_REDIS_PASSWORD", "BRAINID_ELASTICSEARCH_PASSWORD"]:
            self.assertRegex(example, rf"(?m)^{re.escape(name)}=$")
        self.assertIn("chmod 600 deploy/.env", example)
        self.assertRegex(example, rf"(?m)^BRAINID_VERSION={re.escape(OCI_VERSION)}$")
        self.assertIn("BRAINID_REDIS_TLS=false", example)
        self.assertIn("BRAINID_RABBITMQ_TLS=false", example)
        self.assertIn("BRAINID_DATASOURCE_PASSWORD_FILE=", example)


class ComposeHardeningTest(unittest.TestCase):
    def test_images_are_version_or_digest_pinned_without_mutable_latest(self):
        for path in ["deploy/docker-compose.yml", "deploy/docker-compose-1panel.yml"]:
            with self.subTest(path=path):
                compose = read(path)
                code = "\n".join(
                    line for line in compose.splitlines() if not line.lstrip().startswith("#")
                )
                self.assertNotIn(":latest", code)
                self.assertIn(f"BRAINID_VERSION:-{OCI_VERSION}", code)
                self.assertIn("BRAINID_IMAGE", code)
        local = read("deploy/docker-compose.local.yml")
        images = re.findall(r"(?m)^\s*image:\s*(\S+)\s*$", local)
        self.assertEqual(len(images), 4)
        for image in images:
            self.assertRegex(image, r"@sha256:[0-9a-f]{64}$")
            self.assertNotIn(":latest", image)

    def test_containers_are_hardened_with_read_only_and_dropped_capabilities(self):
        for path in ["deploy/docker-compose.yml", "deploy/docker-compose-1panel.yml"]:
            with self.subTest(path=path):
                compose = read(path)
                self.assertIn("read_only: true", compose)
                self.assertIn("cap_drop:\n    - ALL", compose)
                self.assertRegex(compose, r"cap_add:\n(?:    - [A-Z_]+\n)+")
                for capability in ["CHOWN", "DAC_OVERRIDE", "KILL", "SETGID", "SETUID"]:
                    self.assertIn(f"- {capability}", compose)
                self.assertIn("no-new-privileges:true", compose)
                self.assertRegex(compose, r"ulimits:\n\s+core:\n\s+soft: 0\n\s+hard: 0")
                for writable_path in [
                    "/tmp:",
                    "/app/run:",
                    "/etc/nginx/conf.d:",
                    "/var/lib/nginx:",
                    "/var/log/nginx:",
                ]:
                    self.assertIn(writable_path, compose)

    def test_1panel_session_cookie_defaults_to_lax(self):
        compose = read("deploy/docker-compose-1panel.yml")
        self.assertIn(
            "BRAINID_SESSION_COOKIE_SAME_SITE=${BRAINID_SESSION_COOKIE_SAME_SITE:-lax}",
            compose,
        )
        self.assertNotIn("BRAINID_SESSION_COOKIE_SAME_SITE=none", compose)

    def test_middleware_tls_flags_are_exposed(self):
        for path in ["deploy/docker-compose.yml", "deploy/docker-compose-1panel.yml"]:
            with self.subTest(path=path):
                compose = read(path)
                self.assertIn("BRAINID_REDIS_TLS=${BRAINID_REDIS_TLS:-false}", compose)
                self.assertIn("BRAINID_RABBITMQ_TLS=${BRAINID_RABBITMQ_TLS:-false}", compose)


class ContainerImageTest(unittest.TestCase):
    def test_base_images_and_toolchain_are_pinned(self):
        dockerfile = read("Dockerfile")
        for argument in ["NODE_IMAGE", "BUN_IMAGE", "RUST_IMAGE", "RUNTIME_IMAGE"]:
            match = re.search(rf"(?m)^ARG {argument}=(\S+)$", dockerfile)
            self.assertIsNotNone(match, f"missing ARG {argument}")
            self.assertRegex(match.group(1), r"^[^@\s]+@sha256:[0-9a-f]{64}$")
        channel_match = re.search(r'(?m)^channel = "([^"]+)"', read("rust-toolchain.toml"))
        self.assertIsNotNone(channel_match)
        channel = channel_match.group(1)
        self.assertEqual(channel, "1.101.0")
        self.assertIn(f"ARG RUST_IMAGE=rust:{channel}-bookworm@sha256:", dockerfile)
        self.assertIn("COPY rust-toolchain.toml ./", dockerfile)

    def test_runtime_separates_nginx_and_application_users(self):
        dockerfile = read("Dockerfile")
        self.assertIn("user www-data;", dockerfile)
        self.assertNotRegex(dockerfile, r"(?m)^USER brainid$")
        self.assertIn("useradd --uid 10001 --gid brainid", dockerfile)
        self.assertIn(
            "chown -R root:root /app/bin /app/frontends /app/config /app/run "
            "/etc/nginx/templates /etc/nginx/conf.d /usr/local/bin /etc/nginx/nginx.conf",
            dockerfile,
        )
        self.assertIn("chown -R brainid:brainid /data /app/logs", dockerfile)
        self.assertIn("org.opencontainers.image.revision", dockerfile)
        self.assertIn("ARG BRAINID_REVISION", dockerfile)

    def test_supervisord_runs_rust_services_as_brainid_and_keeps_pid_under_app_run(self):
        supervisor = read("deploy/supervisord.conf")
        self.assertIn("pidfile=/app/run/supervisord.pid", supervisor)
        self.assertEqual(supervisor.count("user=brainid"), 4)
        nginx_block = supervisor.split("[program:nginx]", 1)[1]
        self.assertNotIn("user=brainid", nginx_block)
        for program in ["auth", "mgt", "uc", "open-api"]:
            block = supervisor.split(f"[program:{program}]", 1)[1].split("[program:", 1)[0]
            self.assertIn("user=brainid", block)

    def test_runtime_scripts_disable_core_dumps_and_prepare_nginx_state(self):
        run_rust = read("deploy/scripts/run-rust.sh")
        self.assertIn("ulimit -c 0", run_rust)
        self.assertIn("umask 027", run_rust)
        run_nginx = read("deploy/scripts/run-nginx.sh")
        self.assertIn("ulimit -c 0", run_nginx)
        self.assertIn("install -d -o www-data -g www-data -m 0755 /var/lib/nginx /var/log/nginx", run_nginx)
        self.assertIn("install -d -o root -g root -m 0755 /etc/nginx/conf.d /app/run", run_nginx)

    def test_dockerignore_excludes_env_local_and_test_artifacts_but_keeps_workspace_manifests(self):
        ignore = read(".dockerignore")
        for pattern in [".env", ".env.*", "*.local", "*.log", "web/e2e/tests", "logs", "web/e2e/test-results"]:
            self.assertIn(pattern, ignore)
        for kept in [
            "web/tsconfig.base.json",
            "web/e2e/package.json",
            "web/scripts",
            "Cargo.toml",
            "rust-toolchain.toml",
        ]:
            self.assertNotIn(f"\n{kept}\n", ignore)
        self.assertNotIn("web/\n", ignore)


class NginxTemplateTest(unittest.TestCase):
    def test_every_server_block_serves_healthz(self):
        for path, expected in [
            ("deploy/nginx/http.conf.template", 4),
            ("deploy/nginx/tls.conf.template", 5),
        ]:
            with self.subTest(path=path):
                blocks = server_blocks(read(path))
                self.assertEqual(len(blocks), expected)
                for block in blocks:
                    self.assertRegex(block, r"location\s*=\s*/healthz\s*\{")
                    self.assertIn('return 200 "ok\\n";', block)

    def test_tls_8080_redirects_every_request_except_healthz(self):
        blocks = server_blocks(read("deploy/nginx/tls.conf.template"))
        plain = [block for block in blocks if "listen 8080 default_server;" in block]
        self.assertEqual(len(plain), 1)
        block = plain[0]
        for domain in ["UC", "MGT", "OPENAPI", "AUTH"]:
            self.assertIn(f"${{BRAINID_{domain}_DOMAIN}}", block)
        self.assertEqual(
            re.findall(r"location\s+([^{]+?)\s*\{", block),
            ["= /healthz", "/"],
        )
        self.assertIn(
            "return 301 https://$host${BRAINID_HTTPS_REDIRECT_PORT}$request_uri;",
            block,
        )
        for forbidden in ["root ", "try_files ", "proxy_pass ", "Cache-Control"]:
            self.assertNotIn(forbidden, block)

    def test_spa_html_locations_send_the_default_content_security_policy(self):
        rust_web = read("crates/brainid-core/src/web.rs")
        matched = re.search(r'pub const CSP: &str = "([^"]+)";', rust_web)
        self.assertIsNotNone(matched, "web.rs CSP default not found")
        expected = f'add_header Content-Security-Policy "{matched.group(1)}" always;'
        for path in [
            "deploy/nginx/http.conf.template",
            "deploy/nginx/tls.conf.template",
        ]:
            with self.subTest(path=path):
                blocks = server_blocks(read(path))
                frontend_blocks = [b for b in blocks if "root /app/frontends/" in b]
                self.assertEqual(len(frontend_blocks), 3)
                for block in frontend_blocks:
                    self.assertEqual(block.count("add_header Content-Security-Policy"), 2)
                    self.assertIn(expected, block)
                    for location in ["location / {", "location @brainid_spa {"]:
                        section = block.split(location, 1)[1].split("\n    }", 1)[0]
                        self.assertIn("Content-Security-Policy", section)
                    backend = block.split("location @brainid_backend", 1)[1]
                    backend = backend.split("\n    }", 1)[0]
                    self.assertNotIn("Content-Security-Policy", backend)


class RuntimeDefaultsTest(unittest.TestCase):
    def test_code_default_session_same_site_is_none_and_compose_keeps_lax(self):
        self.assertIn(
            'BRAINID_SESSION_COOKIE_SAME_SITE = "none"', read("config/default.toml")
        )
        self.assertIn(
            "BRAINID_SESSION_COOKIE_SAME_SITE=${BRAINID_SESSION_COOKIE_SAME_SITE:-lax}",
            read("deploy/docker-compose.yml"),
        )
        for readme in ["README.md", "README.zh-CN.md"]:
            with self.subTest(readme=readme):
                self.assertRegex(
                    read(readme), r"BRAINID_SESSION_COOKIE_SAME_SITE[^\n]*`none`"
                )

    def test_web_image_matches_node_24_baseline(self):
        self.assertRegex(read("Dockerfile"), r"ARG NODE_IMAGE=node:24-alpine@sha256:[0-9a-f]{64}")

    def test_version_check_covers_node_baseline_and_route_coverage(self):
        version_check = read("web/scripts/sync-version.mjs")
        self.assertIn("requiredNodeMajor = '24'", version_check)
        self.assertIn("scripts/route-coverage.py", version_check)
        self.assertIn("MAJOR.MINOR.BUILD.PATCH+RYYYY", version_check)
        self.assertIn("apis_api_${ociVersion}.json", version_check)
        self.assertRegex(version_check, r"semverVersion = `\$\{major\}\.\$\{minor\}\.\$\{build\}\+R\$\{year\}\.\$\{patch\}`")
        self.assertRegex(version_check, r"ociVersion = `\$\{major\}\.\$\{minor\}\.\$\{build\}\.\$\{patch\}-R\$\{year\}`")
        self.assertRegex(VERSIONS, r"^\d+\.\d+\.\d+\.\d+\+R\d{4}$")
        self.assertRegex(SEMVER_VERSION, r"^\d+\.\d+\.\d+\+R\d{4}\.\d+$")
        self.assertRegex(OCI_VERSION, r"^\d+\.\d+\.\d+\.\d+-R\d{4}$")

    def test_release_version_projections_match_manifests(self):
        cargo = read("Cargo.toml")
        self.assertIn(f'version = "{SEMVER_VERSION}"', cargo)
        pyproject = read("platform/oapi-sdk-python/pyproject.toml")
        self.assertIn(f'version = "{SEMVER_VERSION}"', pyproject)
        gradle = read("platform/oapi-sdk-java/build.gradle")
        self.assertIn(f"version = '{SEMVER_VERSION}'", gradle)
        rust_sdk = read("platform/oapi-sdk-rust/Cargo.toml")
        self.assertIn(f'version = "{SEMVER_VERSION}"', rust_sdk)
        openapi = read(f"api-docs/openapi/v3_0/apis_api_{OCI_VERSION}.json")
        self.assertIn(f'"version" : "{VERSIONS}"', openapi)
        version_ts = read("web/packages/site-ui/src/version.ts")
        self.assertIn(f"export const APP_VERSION = '{VERSIONS}';", version_ts)


class SecurityToolingTest(unittest.TestCase):
    def test_gitleaks_uses_default_rules_and_env_secret_rule_with_narrow_allowlists(self):
        config = read(".gitleaks.toml")
        self.assertIn("[extend]", config)
        self.assertIn("useDefault = true", config)
        self.assertIn('id = "env-secret-literal"', config)
        self.assertIn("secretGroup = 1", config)
        self.assertNotIn("docker-compose-1panel", config)
        self.assertNotIn("1panel", config)
        self.assertNotIn("platform/oapi-sdk-python/tests/.*", config)
        self.assertNotIn("platform/oapi-sdk-java/src/test/resources/.*", config)
        self.assertIn(r"platform/oapi-sdk-python/tests/test_12_saml\.py", config)
        self.assertIn(r"platform/oapi-sdk-java/src/test/resources/wrong-key\.pem", config)
        self.assertIn(r"platform/oapi-sdk-java/src/test/resources/wrong-cert\.pem", config)
        self.assertIn(r"platform/contract-fixtures/.*", config)

    def test_gitleaks_baseline_only_contains_commit_qualified_historical_fingerprints(self):
        ignore = read(".gitleaksignore")
        entries = [
            line.strip()
            for line in ignore.splitlines()
            if line.strip() and not line.lstrip().startswith("#")
        ]
        self.assertEqual(len(entries), 75)
        self.assertIn(
            "71c9bffa8a0960c6c3b1fd183404bf51ec3da7bd:platform/oapi-sdk-python/tests/test_15_hardening.py:generic-api-key:36",
            entries,
        )
        for entry in entries:
            self.assertRegex(entry, r"^[0-9a-f]{40}:[^:]+:[a-z0-9-]+:\d+$")
        leaked = [entry for entry in entries if ":deploy/docker-compose-1panel.yml:" in entry]
        self.assertEqual(
            [entry.rsplit(":", 1)[1] for entry in leaked],
            ["22", "25", "28", "38", "39", "40", "41"],
        )
        for entry in leaked:
            self.assertTrue(entry.startswith("7372248db1211d933274bf5104b6f8396e9995e6:"))
        self.assertNotIn("deploy/docker-compose-1panel.yml\n", ignore.replace("\r", ""))

    def test_semgrepignore_no_longer_exempts_compose_files(self):
        ignore = read(".semgrepignore")
        self.assertNotIn("docker-compose-1panel", ignore)
        self.assertNotIn(".*", ignore)
        for line in ignore.splitlines():
            if line.strip() and not line.lstrip().startswith("#"):
                self.assertTrue(line.endswith((".pem", ".json", ".py")), line)

    def test_semgrep_custom_rules_exist(self):
        rules = read(".github/security/semgrep-rules/brainid-rust.yml")
        self.assertTrue(rules.startswith("rules:\n"))
        for rule_id in [
            "brainid-rust-tls-verification-disabled",
            "brainid-rust-shell-command-interpolation",
            "brainid-config-literal-secret-default",
        ]:
            self.assertIn(f"- id: {rule_id}", rules)

    def test_scanner_images_are_digest_pinned(self):
        compose = read(".github/security/docker-compose.yml")
        images = re.findall(r"(?m)^\s*image:\s*(\S+)\s*$", compose)
        self.assertEqual(len(images), 3)
        for image in images:
            self.assertRegex(image, r"@sha256:[0-9a-f]{64}$")

    def test_deny_config_has_documented_advisory_and_license_policy(self):
        deny = read("deny.toml")
        for marker in [
            "[advisories]",
            "RUSTSEC-2023-0071",
            "RUSTSEC-2026-0459",
            "RUSTSEC-2026-0543",
            "[licenses]",
            "private = { ignore = true }",
            "[sources]",
            "unknown-registry = \"deny\"",
        ]:
            self.assertIn(marker, deny)
        policy = read(".github/security/README.md")
        self.assertIn("MEDIUM", policy)
        self.assertIn("7372248d", policy)
        self.assertIn("positive control", policy.lower())

    def test_workflow_actions_are_pinned_to_commit_shas(self):
        for path in [".github/workflows/ci.yml", ".github/workflows/release.yml"]:
            with self.subTest(path=path):
                uses = re.findall(r"uses:\s*(\S+)", read(path))
                self.assertGreater(len(uses), 0)
                for reference in uses:
                    self.assertRegex(reference, r"^[^@\s]+@[0-9a-f]{40}$")

    def test_ci_runs_full_history_gitleaks_positive_control_and_supply_chain_gates(self):
        ci = read(".github/workflows/ci.yml")
        self.assertIn("fetch-depth: 0", ci)
        self.assertNotIn("--no-git", ci)
        self.assertIn("git --config=/src/.gitleaks.toml", ci)
        self.assertIn("--gitleaks-ignore-path=/src/.gitleaksignore", ci)
        self.assertIn('--log-opts="-1 7372248d"', ci)
        self.assertIn("rm -f /tmp/positive-control-repo/.gitleaksignore", ci)
        self.assertIn("/tmp/positive-control-out/positive-control.json", ci)
        self.assertIn("--severity WARNING", ci)
        self.assertIn("--severity ERROR", ci)
        self.assertIn("--baseline-commit", ci)
        self.assertIn("rustsec/audit-check@", ci)
        self.assertIn("EmbarkStudios/cargo-deny-action@", ci)
        self.assertIn("actions/dependency-review-action@", ci)
        self.assertIn("bun audit --registry https://registry.npmjs.org", ci)
        self.assertIn("--manifest-path vendor/bd-token/Cargo.toml", ci)
        self.assertIn("image --input /src/.ci-image.tar", ci)
        self.assertIn("--format cyclonedx", ci)
        self.assertIn("actions/upload-artifact@", ci)
        self.assertIn("--severity HIGH,CRITICAL --ignore-unfixed", ci)
        self.assertIn("BRAINID_REVISION=${{ github.sha }}", ci)
        self.assertIn("BRAINID_VERSION=${{ env.VERSION }}", ci)
        self.assertIn("OCI_VERSION=${version//+/-}", ci)
        self.assertIn("BRAINID_VERSION: ${{ env.OCI_VERSION }}", ci)

    def test_release_workflow_is_hardened_and_splits_permissions(self):
        release = read(".github/workflows/release.yml")
        self.assertNotIn("git fetch --tags --force", release)
        self.assertNotIn("version=\"${{", release)
        self.assertNotIn("docker push", release)
        self.assertNotIn("docker/login-action", release)
        self.assertIn('version="$VERSION"', release)
        self.assertIn("VERSION: ${{ steps.version.outputs.version }}", release)
        self.assertIn("VERSION: ${{ needs.release.outputs.version }}", release)
        self.assertIn("--verify-tag", release)
        self.assertIn('--target "$GITHUB_SHA"', release)
        self.assertIn("needs: verify-ci", release)
        self.assertIn("needs: release", release)
        self.assertEqual(release.count("contents: write"), 1)
        self.assertGreaterEqual(release.count("persist-credentials: false"), 3)
        self.assertIn("--workflow ci.yml", release)
        self.assertIn("FEISHU_WEBHOOK_URL", release)

    def test_dependabot_covers_platform_ecosystems_and_splits_action_groups(self):
        dependabot = read(".github/dependabot.yml")
        self.assertIn("package-ecosystem: pip", dependabot)
        self.assertIn("package-ecosystem: gradle", dependabot)
        self.assertIn("directory: /platform/oapi-sdk-rust", dependabot)
        self.assertIn("directory: /vendor/bd-token", dependabot)
        for group in ["actions-core:", "actions-docker:", "actions-rust:", "actions-bun:"]:
            self.assertIn(group, dependabot)

    def test_apply_patch_placeholder_guard(self):
        # Guard against accidental literal secret values in the example environment file.
        example = read("deploy/.env.example")
        for line in example.splitlines():
            match = re.match(rf"^({SECRET_NAME})=(.*)$", line)
            if match:
                self.assertEqual(match.group(2), "", line)


class DocumentationTest(unittest.TestCase):
    def test_readmes_document_upgrade_and_release_hardening(self):
        for path in ["README.md", "README.zh-CN.md"]:
            with self.subTest(path=path):
                text = read(path)
                for expected in [
                    "chmod 600 deploy/.env",
                    "release-sign.sh",
                    "cosign verify",
                    "BRAINID_REDIS_TLS",
                    "BRAINID_RABBITMQ_TLS",
                    "BRAINID_VERSION",
                    "*_FILE",
                ]:
                    self.assertIn(expected, text)

    def test_agents_and_release_rule_document_hardening(self):
        agents = read("AGENTS.md")
        self.assertIn(".agents/rules/deployment.md", agents)
        deployment = read(".agents/rules/deployment.md")
        self.assertIn("nginx", deployment)
        self.assertIn("www-data", deployment)
        self.assertIn("read-only", deployment)
        self.assertIn("*_FILE", deployment)
        self.assertIn("release-sign.sh", read(".agents/rules/release.md"))


class BootstrapDatabaseTest(unittest.TestCase):
    def copy_bootstrap(self, directory):
        script = Path(directory) / "scripts" / "bootstrap-db.sh"
        script.parent.mkdir(parents=True)
        shutil.copy2(ROOT / "scripts" / "bootstrap-db.sh", script)
        master = Path(directory) / "migrations" / "db" / "brainid-changelog-master.xml"
        master.parent.mkdir(parents=True)
        master.write_text("<databaseChangeLog/>", encoding="utf-8")
        return script

    def test_pins_liquibase_image_and_jdbc_driver_checksum(self):
        script = read("scripts/bootstrap-db.sh")
        self.assertIn(
            'PG_JDBC_SHA256="9776fca62dfc84f312d5c1aff9791f6f3cf56d518a8eca4a3a8dca7a95ef8881"',
            script,
        )
        self.assertIn(
            "liquibase/liquibase:5.0.5@sha256:215960c6d9530618ebd13d89fdd350df624b99c6f553d91a8ca4656baea2df1f",
            script,
        )
        self.assertNotIn("liquibase/liquibase:latest", script)

    def test_liquibase_password_is_passed_via_environment_not_argv(self):
        script = read("scripts/bootstrap-db.sh")
        self.assertNotIn("--password", script)
        self.assertIn('LIQUIBASE_COMMAND_PASSWORD="$liquibase_password"', script)
        self.assertIn("-e LIQUIBASE_COMMAND_PASSWORD", script)
        self.assertNotIn("-e LIQUIBASE_COMMAND_PASSWORD=", script)

    def test_rejects_cached_jdbc_driver_with_wrong_checksum(self):
        with tempfile.TemporaryDirectory() as directory:
            script = self.copy_bootstrap(directory)
            jar = Path(directory) / "driver.jar"
            jar.write_bytes(b"not the pinned driver")
            environment = dict(os.environ)
            environment.update(
                {
                    "BRAINID_DATASOURCE_URL": "jdbc:postgresql://localhost:5432/test",
                    "BRAINID_PG_JDBC_JAR": str(jar),
                }
            )
            result = subprocess.run(
                ["bash", str(script)],
                capture_output=True,
                text=True,
                env=environment,
                check=False,
            )
            self.assertNotEqual(result.returncode, 0)
            self.assertIn("checksum mismatch for PostgreSQL JDBC driver", result.stderr)

    def test_rejects_downloaded_jdbc_driver_with_wrong_checksum(self):
        with tempfile.TemporaryDirectory() as directory:
            script = self.copy_bootstrap(directory)
            tools = Path(directory) / "bin"
            tools.mkdir()
            curl = tools / "curl"
            curl.write_text(
                "#!/usr/bin/env bash\n"
                "while [ $# -gt 0 ]; do\n"
                "  if [ \"$1\" = \"-o\" ]; then printf 'not the pinned driver' > \"$2\"; exit 0; fi\n"
                "  shift\n"
                "done\n"
                "exit 1\n",
                encoding="utf-8",
            )
            curl.chmod(0o755)
            cache = Path(directory) / "cache"
            environment = dict(os.environ)
            environment.update(
                {
                    "BRAINID_DATASOURCE_URL": "jdbc:postgresql://localhost:5432/test",
                    "XDG_CACHE_HOME": str(cache),
                    "PATH": str(tools) + os.pathsep + environment.get("PATH", ""),
                }
            )
            environment.pop("BRAINID_PG_JDBC_JAR", None)
            result = subprocess.run(
                ["bash", str(script)],
                capture_output=True,
                text=True,
                env=environment,
                check=False,
            )
            self.assertNotEqual(result.returncode, 0)
            self.assertIn("checksum mismatch", result.stderr)
            self.assertFalse((cache / "brainid" / "postgresql-42.7.15.jar").exists())


class ShellSyntaxTest(unittest.TestCase):
    def test_shell_scripts_parse(self):
        scripts = [
            ROOT / "scripts" / "bootstrap-db.sh",
            ROOT / "scripts" / "release-sign.sh",
            *sorted((ROOT / "deploy" / "scripts").glob("*.sh")),
        ]
        for script in scripts:
            with self.subTest(script=str(script)):
                result = subprocess.run(
                    ["bash", "-n", str(script)], capture_output=True, text=True, check=False
                )
                self.assertEqual(result.returncode, 0, result.stderr)


class ReleaseSignScriptTest(unittest.TestCase):
    def run_script(self, *arguments, environment=None):
        env = dict(os.environ)
        if environment:
            env.update(environment)
        return subprocess.run(
            ["bash", str(ROOT / "scripts" / "release-sign.sh"), *arguments],
            capture_output=True,
            text=True,
            env=env,
            check=False,
        )

    def test_generates_manifest_with_digests_binaries_and_sbom_hash(self):
        with tempfile.TemporaryDirectory() as directory:
            binaries = Path(directory) / "bin"
            binaries.mkdir()
            expected = {}
            for name in ["brainid-auth", "brainid-uc", "brainid-mgt", "brainid-open-api"]:
                payload = f"fixture-{name}".encode()
                (binaries / name).write_bytes(payload)
                expected[name] = hashlib.sha256(payload).hexdigest()
            output = Path(directory) / "release"
            sbom = Path(directory) / "sbom.json"
            sbom.write_text('{"bomFormat":"CycloneDX"}\n', encoding="utf-8")
            result = self.run_script(
                "manifest",
                "--version",
                "9.9.9.9+R2099",
                "--commit",
                "0123456789abcdef0123456789abcdef01234567",
                "--output-dir",
                str(output),
                "--binaries-dir",
                str(binaries),
                "--sbom-file",
                str(sbom),
                "--index-digest",
                "sha256:" + "a" * 64,
                "--amd64-digest",
                "sha256:" + "b" * 64,
                "--arm64-digest",
                "sha256:" + "c" * 64,
            )
            self.assertEqual(result.returncode, 0, result.stderr)
            manifest = json.loads((output / "release-manifest.json").read_text(encoding="utf-8"))
            self.assertEqual(manifest["version"], "9.9.9.9+R2099")
            self.assertEqual(manifest["tag"], "v9.9.9.9+R2099")
            self.assertEqual(
                manifest["imageReference"],
                "ccr.ccs.tencentyun.com/tolim/brainid:9.9.9.9-R2099",
            )
            self.assertEqual(manifest["commit"], "0123456789abcdef0123456789abcdef01234567")
            self.assertEqual(manifest["indexDigest"], "sha256:" + "a" * 64)
            self.assertEqual(manifest["platforms"]["linux/amd64"], "sha256:" + "b" * 64)
            self.assertEqual(manifest["platforms"]["linux/arm64"], "sha256:" + "c" * 64)
            for name, digest in expected.items():
                self.assertEqual(manifest["binaries"][name]["sha256"], digest)
            self.assertEqual(
                manifest["sbom"]["sha256"],
                hashlib.sha256(sbom.read_bytes()).hexdigest(),
            )
            self.assertEqual(manifest["sbom"]["tool"], "provided")

    def test_signs_and_verifies_image_digest_and_manifest_with_cosign(self):
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory) / "release"
            output.mkdir()
            manifest = {
                "schemaVersion": 1,
                "version": "9.9.9-test",
                "indexDigest": "sha256:" + "d" * 64,
            }
            (output / "release-manifest.json").write_text(json.dumps(manifest), encoding="utf-8")
            key = output / "cosign.key"
            pubkey = output / "cosign.pub"
            key.write_text("key", encoding="utf-8")
            pubkey.write_text("pub", encoding="utf-8")
            tools = Path(directory) / "bin"
            tools.mkdir()
            log = Path(directory) / "cosign.log"
            cosign = tools / "cosign"
            cosign.write_text(
                "#!/usr/bin/env bash\n"
                f"printf '%s\\n' \"$*\" >> '{log}'\n"
                "while [ $# -gt 0 ]; do\n"
                "  case \"$1\" in\n"
                "    --output-signature) printf sig > \"$2\"; shift 2 ;;\n"
                "    --bundle) printf bundle > \"$2\"; shift 2 ;;\n"
                "    *) shift ;;\n"
                "  esac\n"
                "done\n"
                "exit 0\n",
                encoding="utf-8",
            )
            cosign.chmod(0o755)
            result = self.run_script(
                "sign",
                "--output-dir",
                str(output),
                "--cosign-key",
                str(key),
                "--cosign-pubkey",
                str(pubkey),
                "--allow-dirty",
                environment={"PATH": str(tools) + os.pathsep + os.environ.get("PATH", "")},
            )
            self.assertEqual(result.returncode, 0, result.stderr)
            lines = log.read_text(encoding="utf-8").splitlines()
            image_ref = "ccr.ccs.tencentyun.com/tolim/brainid@sha256:" + "d" * 64
            self.assertEqual(
                lines,
                [
                    f"sign --yes --key {key} {image_ref}",
                    f"sign-blob --yes --key {key} --output-signature {output / 'release-manifest.sig'} {output / 'release-manifest.json'}",
                    f"verify --key {pubkey} {image_ref}",
                    f"verify-blob --key {pubkey} --signature {output / 'release-manifest.sig'} {output / 'release-manifest.json'}",
                ],
            )

    def test_rejects_non_hybrid_release_version(self):
        result = self.run_script("manifest", "--version", "9.9.9-test", "--allow-dirty")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("MAJOR.MINOR.BUILD.PATCH+RYYYY", result.stderr)

    def test_sign_requires_a_key_or_keyless_mode(self):
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory) / "release"
            output.mkdir()
            (output / "release-manifest.json").write_text(
                json.dumps({"indexDigest": "sha256:" + "e" * 64}), encoding="utf-8"
            )
            result = self.run_script(
                "sign", "--output-dir", str(output), "--allow-dirty"
            )
            self.assertNotEqual(result.returncode, 0)
            self.assertIn("key-based", result.stderr)


if __name__ == "__main__":
    unittest.main()
