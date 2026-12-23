#!/usr/bin/env python3
import glob
import json
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
HTTP = os.path.join(ROOT, "rust", "app-cases", "http")

for path in glob.glob(os.path.join(HTTP, "auth-public-*.toml")):
    text = open(path).read()
    patched = re.sub(r"Expires=[^;]+ GMT", "Expires=[..] GMT", text)
    if patched != text:
        open(path, "w").write(patched)

for path in glob.glob(os.path.join(HTTP, "example-001-get-healthz.*")):
    os.remove(path)

config_path = os.path.join(ROOT, "rust", "app-cases", "rust-anything.json")
config = json.load(open(config_path))
config["recorded"] = [name for name in config.get("recorded", []) if not name.startswith("example-")]
json.dump(config, open(config_path, "w"), indent=2)
