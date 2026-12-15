#!/usr/bin/env python3
"""Render bilingual GitHub release notes from CHANGELOG.zh.md and CHANGELOG.md."""

import os
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
FILES = {
    "zh": "CHANGELOG.zh.md",
    "en": "CHANGELOG.md",
}
CATEGORIES = {
    "zh": ["新增功能", "体验优化", "问题修复", "其他变更"],
    "en": ["New Features", "Improvements", "Bug Fixes", "Chores"],
}
ANCHORS = {"zh": "cn", "en": "en"}


def extract_body(language: str, version: str) -> str:
    path = ROOT / FILES[language]
    text = path.read_text(encoding="utf-8")
    heading = re.search(rf"^## \[{re.escape(version)}\][^\n]*$", text, re.MULTILINE)
    if heading is None:
        raise SystemExit(f"{path}: missing section for version {version}")
    start = heading.end()
    next_heading = re.search(r"^## \[", text[start:], re.MULTILINE)
    end = start + next_heading.start() if next_heading else len(text)
    body = text[start:end].strip("\n")
    if not body:
        raise SystemExit(f"{path}: empty section for version {version}")

    allowed = CATEGORIES[language]
    seen = []
    for line in body.splitlines():
        if line.startswith("### "):
            title = line[4:].strip()
            if title not in allowed:
                raise SystemExit(
                    f"{path}: unsupported section heading {title!r} for version {version}"
                )
            seen.append(title)
        elif line.startswith("#"):
            raise SystemExit(f"{path}: unexpected heading {line!r} for version {version}")
    if not seen:
        raise SystemExit(f"{path}: no category heading for version {version}")
    if [allowed.index(title) for title in seen] != sorted(
        allowed.index(title) for title in seen
    ):
        raise SystemExit(f"{path}: category headings are out of order for version {version}")
    return body


def add_anchor(body: str, language: str, tag: str) -> str:
    lines = body.splitlines()
    for index, line in enumerate(lines):
        if line.startswith("### "):
            title = line[4:].strip()
            lines[index] = f'<h3 id="{ANCHORS[language]}-{tag}">{title}</h3>'
            return "\n".join(lines)
    raise SystemExit("No category heading found to attach the anchor")


def main() -> None:
    if len(sys.argv) < 2 or len(sys.argv) > 3:
        raise SystemExit(
            "usage: render_release_notes.py <version-without-v> [previous-tag]"
        )
    version = sys.argv[1].removeprefix("v")
    previous_tag = sys.argv[2] if len(sys.argv) == 3 else ""
    tag = f"v{version}"
    repository = os.environ.get("GITHUB_REPOSITORY", "tolimsuite/BrainID")

    zh_body = add_anchor(extract_body("zh", version), "zh", tag)
    en_body = add_anchor(extract_body("en", version), "en", tag)
    if previous_tag:
        compare = (
            f"https://github.com/{repository}/compare/{previous_tag}...{tag}"
        )
    else:
        compare = f"https://github.com/{repository}/commits/{tag}"

    notes = "\n".join(
        [
            f"[中文](#cn-{tag}) | [English](#en-{tag})",
            "",
            zh_body,
            "",
            en_body,
            "",
            f"Full Changelog: {compare}",
            "",
        ]
    )
    sys.stdout.write(notes)


if __name__ == "__main__":
    main()
