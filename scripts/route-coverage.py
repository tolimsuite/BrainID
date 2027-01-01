#!/usr/bin/env python3
"""Rough OpenAPI operation coverage: a path counts as present when its static prefix occurs in app source."""
import glob
import json
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PREFIX = "/apis/brainid.tolim.cn/v1"
VERSION_PATTERN = re.compile(r"^(\d+\.\d+\.\d+\.\d+)\+R(\d{4})$")


def read_version():
    with open(os.path.join(ROOT, "VERSIONS"), encoding="utf-8") as file:
        version = file.read().strip()
    if not version:
        raise SystemExit("VERSIONS is empty")
    return version


def document_version(version):
    match = VERSION_PATTERN.fullmatch(version)
    if not match:
        raise SystemExit(
            f"VERSIONS must use MAJOR.MINOR.BUILD.PATCH+RYYYY: {version}"
        )
    return f"{match.group(1)}-R{match.group(2)}"


def spec_path():
    return os.path.join(
        ROOT,
        "api-docs",
        "openapi",
        "v3_0",
        f"apis_api_{document_version(read_version())}.json",
    )


def main():
    with open(spec_path(), encoding="utf-8") as file:
        spec = json.load(file)
    source = ""
    for path in glob.glob(os.path.join(ROOT, "apps", "*", "src", "**", "*.rs"), recursive=True):
        with open(path, errors="ignore") as file:
            source += file.read()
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
