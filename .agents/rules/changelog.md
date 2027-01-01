# Changelog and Release Note Rules

These rules apply whenever changing changelog files or published GitHub release notes.

## Categories

Organize every released version under these categories, in this order; omit a category when it
has no entries:

- `新增功能` / `New Features`
- `体验优化` / `Improvements`
- `问题修复` / `Bug Fixes`
- `其他变更` / `Chores`

- `CHANGELOG.zh.md` uses the Chinese headings above; `CHANGELOG.md` uses the English headings
  above. Keep both files synchronized entry by entry.
- Accumulate unreleased changes under `## [Unreleased]` at the top of both files, using the same
  category order and keeping both languages synchronized. Do not bump `VERSIONS` or Cargo when
  only adding unreleased entries; release scripts render a released version section by name and
  do not consume `[Unreleased]`. Move the entries into the new version section on release.
- Put user-visible capabilities under New Features, usability and workflow improvements under
  Improvements, defect and security fixes under Bug Fixes, and tests, migrations, build/deployment
  changes, and other maintenance under Chores. A milestone announcement such as the first stable
  production release may be the first bullet of New Features / 新增功能 so that it appears in both
  the GitHub release notes and the Feishu card; keep both languages synchronized.
- Published GitHub releases are bilingual, matching the style of
  `https://github.com/deepseek-ai/deepseek-harness/releases`: a `[中文](#cn-vX) | [English](#en-vX)`
  navigation line, Chinese section first, English section second, the first section heading in
  each language carries `<h3 id="cn-vX">` / `<h3 id="en-vX">`, and a final
  `Full Changelog: <compare URL>` line.
- Generate release note bodies from the changelog files with
  `.github/scripts/render_release_notes.py <version> [previous-tag]`; do not hand-write divergent
  notes. The release workflow uses this script for new releases.
- When an existing published release must be corrected, update the changelog files first and then
  run `gh release edit <tag> --notes-file <generated-file>` for every affected tag.
- Feishu release notification cards are generated from `CHANGELOG.zh.md` by
  `.github/scripts/render_release_card.py`. Use a schema 2.0 card with the release title,
   subtitle, `正式发布` tag, summary counts, and one `collapsible_panel` for each non-empty
  category. The first non-empty category (`新增功能` when present) starts expanded, all other
  panels start collapsed, and clicking a panel header toggles it open and closed. Use readable
  light custom backgrounds with dark-theme variants, native `standard_icon` category icons,
   and no right-side chevron or unicode placeholder symbols. The Chinese release title uses the
   Chinese project name `大脑 ID` (`🚀 大脑 ID v<version> 更新说明`).
- Never send Feishu test notifications from local development unless the user explicitly asks.
