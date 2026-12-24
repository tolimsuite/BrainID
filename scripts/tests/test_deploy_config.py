import os
import re
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
REQUIRED_SECRETS = [
    "BRAINID_DATASOURCE_PASSWORD",
    "BRAINID_RABBITMQ_PASSWORD",
    "BRAINID_AUTH_CLIENTS_UC_SECRET",
    "BRAINID_AUTH_CLIENTS_MGT_SECRET",
    "BRAINID_AUTH_UC_CLIENT_SECRET",
    "BRAINID_AUTH_MGT_CLIENT_SECRET",
]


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

    def test_env_example_ships_empty_secret_values(self):
        example = read("deploy/.env.example")
        for name in [*REQUIRED_SECRETS, "BRAINID_REDIS_PASSWORD", "BRAINID_ELASTICSEARCH_PASSWORD"]:
            self.assertRegex(example, rf"(?m)^{re.escape(name)}=$")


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
        self.assertIn("ARG NODE_IMAGE=node:24-alpine", read("Dockerfile"))

    def test_version_check_covers_node_baseline_and_route_coverage(self):
        version_check = read("web/scripts/sync-version.mjs")
        self.assertIn("requiredNodeMajor = '24'", version_check)
        self.assertIn("scripts/route-coverage.py", version_check)
        self.assertIn("apis_api_${version}.json", version_check)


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


if __name__ == "__main__":
    unittest.main()
