import importlib.util
import io
import json
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MODULE_PATH = ROOT / "scripts" / "route-coverage.py"


def load_route_coverage():
    spec = importlib.util.spec_from_file_location("route_coverage", MODULE_PATH)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


class RouteCoverageTest(unittest.TestCase):
    def test_document_version_projects_hybrid_version(self):
        module = load_route_coverage()
        self.assertEqual(module.document_version("1.0.1.1+R2027"), "1.0.1.1-R2027")
        with self.assertRaises(SystemExit):
            module.document_version("0.1.14-ga")

    def test_spec_path_follows_versions_file(self):
        module = load_route_coverage()
        original_root = module.ROOT
        try:
            with tempfile.TemporaryDirectory() as directory:
                root = Path(directory)
                (root / "VERSIONS").write_text("1.2.3.4+R2027\n", encoding="utf-8")
                module.ROOT = str(root)
                self.assertEqual(
                    module.spec_path(),
                    str(root / "api-docs" / "openapi" / "v3_0" / "apis_api_1.2.3.4-R2027.json"),
                )
                spec = root / "api-docs" / "openapi" / "v3_0" / "apis_api_1.2.3.4-R2027.json"
                spec.parent.mkdir(parents=True)
                spec.write_text(
                    json.dumps({"paths": {"/apis/brainid.tolim.cn/v1/items": {}}}),
                    encoding="utf-8",
                )
                source = root / "apps" / "demo" / "src"
                source.mkdir(parents=True)
                (source / "lib.rs").write_text(
                    'pub const PATH: &str = "/items";\n', encoding="utf-8"
                )
                output = io.StringIO()
                with redirect_stdout(output):
                    module.main()
                self.assertIn("static-prefix coverage: 1/1 paths", output.getvalue())
        finally:
            module.ROOT = original_root


if __name__ == "__main__":
    unittest.main()
