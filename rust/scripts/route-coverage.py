#!/usr/bin/env python3
"""Rough OpenAPI operation coverage: a path counts as present when its static prefix occurs in app source."""
import glob
import json
import os

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SPEC = os.path.join(ROOT, "api-docs", "openapi", "v3_0", "apis_api_0.1.7-ga.json")
PREFIX = "/apis/brainid.tolim.cn/v1"


def main():
    spec = json.load(open(SPEC))
    source = ""
    for path in glob.glob(os.path.join(ROOT, "apps", "*", "src", "**", "*.rs"), recursive=True):
        source += open(path, errors="ignore").read()
    covered = []
    missing = []
    for path in spec["paths"]:
        suffix = path[len(PREFIX):] if path.startswith(PREFIX) else path
        static = suffix.split("{")[0].rstrip("/")
        if static and static in source:
            covered.append(path)
        else:
            missing.append(path)
    print(f"static-prefix coverage: {len(covered)}/{len(spec['paths'])} paths")
    for path in missing:
        print("missing", path)


if __name__ == "__main__":
    main()
