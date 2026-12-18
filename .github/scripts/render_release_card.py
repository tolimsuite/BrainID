#!/usr/bin/env python3
"""Render the Feishu release notification card from CHANGELOG.zh.md."""

import json
import os
import sys

sys.dont_write_bytecode = True

from render_release_notes import extract_body

CATEGORY_ORDER = ["新增功能", "体验优化", "问题修复", "其他变更"]
PROJECT_NAME_ZH = "大脑 ID"
CATEGORY_STYLES = {
    "新增功能": ("feature-bg", "blue", "add_outlined", "blue"),
    "体验优化": ("feature-bg", "blue", "adjustment_outlined", "blue"),
    "问题修复": ("neutral-bg", "grey", "setting_outlined", "grey"),
    "其他变更": ("neutral-bg", "grey", "more_outlined", "grey"),
}


def parse_categories(body: str) -> dict[str, list[str]]:
    items: dict[str, list[str]] = {category: [] for category in CATEGORY_ORDER}
    current = None
    for raw_line in body.splitlines():
        line = raw_line.rstrip()
        if line.startswith("### "):
            current = line[4:].strip()
            continue
        if not line.strip() or current is None:
            continue
        if line.startswith("- "):
            items[current].append(line[2:].strip())
        elif line.startswith("  ") and items[current]:
            previous = items[current][-1]
            addition = line.strip()
            if (
                previous
                and addition
                and previous[-1].isascii()
                and previous[-1].isalnum()
                and addition[0].isascii()
                and addition[0].isalnum()
            ):
                items[current][-1] = f"{previous} {addition}"
            else:
                items[current][-1] = previous + addition
    return {category: values for category, values in items.items() if values}


def subtitle_for(categories: dict[str, list[str]]) -> str:
    if "新增功能" in categories and "体验优化" in categories:
        return "新功能与体验优化"
    for category in CATEGORY_ORDER:
        if category in categories:
            return category
    return "更新说明"


def build_card_content(
    title: str,
    tag_text: str,
    summary_title: str,
    categories: dict[str, list[str]],
    release_url: str,
) -> dict:
    summary = " · ".join(
        f"{len(categories[category])} 项{category}"
        for category in CATEGORY_ORDER
        if category in categories
    )

    elements = [
        {
            "tag": "column_set",
            "flex_mode": "none",
            "background_style": "summary-bg",
            "columns": [
                {
                    "tag": "column",
                    "width": "weighted",
                    "weight": 1,
                    "vertical_spacing": "4px",
                    "padding": "12px 16px 12px 16px",
                    "elements": [
                        {
                            "tag": "markdown",
                            "content": f"**{summary_title}**",
                        },
                        {
                            "tag": "markdown",
                            "content": summary,
                            "text_size": "notation",
                        },
                    ],
                }
            ],
        }
    ]

    first_category = next(category for category in CATEGORY_ORDER if category in categories)
    for index, category in enumerate(CATEGORY_ORDER):
        if category not in categories:
            continue
        lines = "\n".join(f"- {item}" for item in categories[category])
        background_color, title_color, icon_token, icon_color = CATEGORY_STYLES[category]
        elements.append(
            {
                "tag": "collapsible_panel",
                "element_id": f"section_{index}",
                "expanded": category == first_category,
                "background_color": background_color,
                "direction": "vertical",
                "vertical_spacing": "8px",
                "padding": "8px 16px 8px 16px",
                "header": {
                    "title": {
                        "tag": "markdown",
                        "content": (
                            f"<font color={title_color}>**{category} · "
                            f"{len(categories[category])}**</font>"
                        ),
                    },
                    "vertical_align": "center",
                    "padding": "4px 0px 4px 4px",
                    "icon": {
                        "tag": "standard_icon",
                        "token": icon_token,
                        "color": icon_color,
                        "size": "12px 12px",
                    },
                    "icon_position": "left",
                    "icon_expanded_angle": 180,
                },
                "elements": [{"tag": "markdown", "content": lines}],
            }
        )

    elements.append(
        {
            "tag": "markdown",
            "content": f"[查看完整更新说明]({release_url})",
            "text_size": "notation",
        }
    )

    return {
        "schema": "2.0",
        "config": {
            "update_multi": True,
            "summary": {"content": title.removeprefix("🚀 ")},
            "style": {
                "color": {
                    "summary-bg": {
                        "light_mode": "rgba(244,246,255,1)",
                        "dark_mode": "rgba(40,46,64,1)",
                    },
                    "feature-bg": {
                        "light_mode": "rgba(243,247,255,1)",
                        "dark_mode": "rgba(35,46,65,1)",
                    },
                    "neutral-bg": {
                        "light_mode": "rgba(247,248,250,1)",
                        "dark_mode": "rgba(38,40,44,1)",
                    },
                }
            },
        },
        "header": {
            "title": {"tag": "plain_text", "content": title},
            "subtitle": {
                "tag": "plain_text",
                "content": subtitle_for(categories),
            },
            "text_tag_list": [
                {
                    "tag": "text_tag",
                    "text": {"tag": "plain_text", "content": tag_text},
                    "color": "blue",
                }
            ],
            "template": "wathet",
            "padding": "12px 16px 12px 16px",
        },
        "body": {"elements": elements},
    }


def build_card(version: str) -> dict:
    body = extract_body("zh", version)
    categories = parse_categories(body)
    if not categories:
        raise SystemExit(f"CHANGELOG.zh.md: no release items found for v{version}")
    repository = os.environ.get("GITHUB_REPOSITORY", "tolimsuite/BrainID")
    return build_card_content(
        title=f"🚀 {PROJECT_NAME_ZH} v{version} 更新说明",
        tag_text="正式发布",
        summary_title="本次更新已发布",
        categories=categories,
        release_url=f"https://github.com/{repository}/releases/tag/v{version}",
    )


def build_test_card() -> dict:
    categories = {
        "新增功能": [
            "测试新增功能条目一：验证默认展开与点击收起交互。",
            "测试新增功能条目二：仅用于测试发布通知卡片。",
        ],
        "体验优化": ["测试体验优化条目：验证折叠面板分组与样式。"],
        "问题修复": ["测试问题修复条目：验证分类数量统计和折叠状态。"],
        "其他变更": ["测试其他变更条目：不包含当前版本的实际更新内容。"],
    }
    return build_card_content(
        title=f"🚀 {PROJECT_NAME_ZH} 发布卡片测试",
        tag_text="测试",
        summary_title="本次测试卡片已发送",
        categories=categories,
        release_url="https://github.com/tolimsuite/BrainID/releases",
    )


def main() -> None:
    if len(sys.argv) != 2:
        raise SystemExit("usage: render_release_card.py <version-without-v>|--test")
    if sys.argv[1] == "--test":
        card = build_test_card()
    else:
        version = sys.argv[1].removeprefix("v")
        card = build_card(version)
    payload = {"msg_type": "interactive", "card": card}
    sys.stdout.write(json.dumps(payload, ensure_ascii=False) + "\n")


if __name__ == "__main__":
    main()
