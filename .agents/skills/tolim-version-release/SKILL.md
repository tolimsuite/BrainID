---
name: tolim-version-release
description: "Ask the user whether to release after each completed change and propose the next BrainID hybrid version number (MAJOR.MINOR.BUILD.PATCH+RYYYY). Use after completing any change with passing verification, when the user asks for the next version number, whether to release, or says '发版本', '版本号', or 'release version'."
compatibility: Requires this repository's AGENTS.md and .agents/rules/.
metadata:
  author: tolim
  version: "1.0.0"
---

Ask about the next release after every completed change and compute the next version number
under `.agents/rules/versioning.md`. Repository rules take precedence over this skill.

**Repository rules:** Read `.agents/rules/versioning.md`, `.agents/rules/release.md`,
`.agents/rules/changelog.md` and `.agents/rules/commit.md` before acting. Do not commit, push,
tag or publish unless the user explicitly asks.

## Steps

1. **Read the current version and release state.**
   - Read `VERSIONS` (current canonical or legacy value).
   - Find the last release commit: `git log -p -- VERSIONS` and the latest `v*` tag.
   - Inspect unreleased changes since that commit: `git log --oneline <commit>..HEAD` and the
     working tree, plus `CHANGELOG*.md` `[Unreleased]` entries.

2. **Classify the unreleased change and compute the next version.**
   - Use the increment table in `.agents/rules/versioning.md`; the highest-precedence class
     wins: `MAJOR` (breaking contract) > `MINOR` (backward-compatible feature) > `BUILD` (new
     build / maintenance / hardening / internal) > `PATCH` (fix or hotfix on the current build).
   - Reset lower segments per the rule: new `MAJOR` or `MINOR` starts at `BUILD=1, PATCH=1`;
     new `BUILD` starts at `PATCH=1`.
   - Set `RYYYY` to the release year in UTC+8.
   - Legacy state: if `VERSIONS` is still `0.1.14-ga` (or another pre-hybrid value), the first
     hybrid candidate is the fresh baseline `1.0.1.1+R<year>` — for a 2027 release,
     `1.0.1.1+R2027`.
   - If only repository internals (docs, rules, skills) changed, state that there is no product
     behavior change and propose a `BUILD` increment or no release.

3. **Ask the user before touching any release file.**
   Present a compact table: current version, proposed next version (canonical), every segment
   `old → new`, the change class that set it, and whether the first hybrid release still needs
   the tooling migration from `.agents/rules/versioning.md`. Ask whether to release this
   version. Wait for the answer; do not edit `VERSIONS`, manifests, changelogs, tags or run any
   release step before approval.

4. **On approval, prepare the release.**
   - If the hybrid tooling migration is not in place and the agreed version is hybrid, make the
     migration change described in `.agents/rules/versioning.md` first (sync-version, route
     coverage, release-sign, workflows, OpenAPI filename, tests), then proceed.
   - Update `VERSIONS`, the root `Cargo.toml` `[workspace.package].version`, and SDK manifests
     per `.agents/rules/release.md`; run `bun run version:sync` from `web/`.
   - Move `[Unreleased]` entries into the new `## [<version>]` section in both changelog files
     following `.agents/rules/changelog.md`, and update the OpenAPI document name if the
     projection changes.
   - Run the full verification commands from `.agents/rules/testing.md` and
     `.agents/rules/web-workspace.md` (`bash scripts/verify-all.sh`, `bun run version:check`,
     `bun run build:api-client`, `bun run typecheck`, `bun run test`, SDK and route coverage),
     and report their results.

5. **Report and stop at the authorized boundary.**
   Report what changed and the verification evidence. Commit, push, tag, create the GitHub
   release and publish/sign containers only when the user explicitly asks for each step,
   following `tolim-commit` and `.agents/rules/release.md`.

## Guardrails

- Always ask before every release, even for small changes; never bump `VERSIONS` silently.
- Never skip numbers, reuse a released version, or invent a projection different from the table
  in `.agents/rules/versioning.md`.
- Never claim a version was released, tagged or published without running and observing it.
