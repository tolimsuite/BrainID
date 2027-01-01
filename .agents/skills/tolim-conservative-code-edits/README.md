# Conservative Code Edits

An agent skill for keeping code changes small, scoped, and project-safe. Works with any AI coding tool that supports skills.

This repository carries an English, TOLIM-branded adaptation named `tolim-conservative-code-edits`. The upstream project is [addxing/conservative-code-edits](https://skills.sh/addxing/conservative-code-edits); its Apache 2.0 license is preserved in `LICENSE.txt`.

## Installation

This repository carries the skill locally as `tolim-conservative-code-edits` under `.agents/skills/`. To install the upstream package separately for reference:

```bash
npx skills add addxing/conservative-code-edits
```

## Usage

After installing the skill, ask your AI coding tool to use it when changing code in an existing project:

```text
Use $tolim-conservative-code-edits to make this UI change.
```

You can also rely on automatic triggering when the task involves editing project code, resources, configuration, tests, or documentation.

## What It Does

This skill guides an agent to:

- make the smallest necessary code change
- preserve existing architecture and implementation style
- avoid unrelated refactors and formatting churn
- ask before editing shared foundation code
- use dynamic color resources when a project supports dark mode

## Files

- `SKILL.md` - the skill instructions
- `README.md` - this guide
- `skills.sh.json` - skills.sh listing metadata
- `LICENSE.txt` - Apache 2.0 license
