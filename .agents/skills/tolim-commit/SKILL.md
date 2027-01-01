---
name: tolim-commit
description: "Stage and create a Conventional Commit in this repository. Use when the user explicitly asks to commit changes. Also use when the user says \"commit\", \"commit these changes\", or \"make a commit\"."
compatibility: Requires git.
metadata:
  author: tolim
  version: "1.0.0"
---

Stage and create a Conventional Commit, executing only after the user explicitly asks to commit.

**Repository rules:** `AGENTS.md` and the rules in `.agents/rules/` take precedence over this skill. Read `.agents/rules/commit.md`, `.agents/rules/comment.md`, and `.agents/rules/testing.md` first; `.agents/rules/commit.md` is authoritative for the message format, branch workflow and commit boundaries.

**Steps**

1. **Inspect the worktree**

   Run:

   ```bash
   git branch --show-current
   git status --short
   git diff --stat
   git diff --cached --stat
   ```

   Check the current branch. Commit on a dedicated feature branch, never directly on `main`; create a branch from the current `HEAD` only when starting an unrelated feature or after the current branch is merged, using an explicit name such as `feat/<short-subject>`, `fix/<short-subject>`, `docs/<short-subject>`, `refactor/<short-subject>`, or `chore/<short-subject>`. Do not rename, delete, or rewrite an existing branch unless the user asks.

   Inspect the relevant unstaged and staged diffs. Identify the coherent changes that belong to the requested task and leave unrelated changes out. If the scoped work contains multiple independent changes, commit them separately. If a boundary cannot be separated safely, stop and ask instead of including unrelated work.

   Treat changes that were already staged as user-owned. Do not unstage or overwrite them. Because `git commit` includes the entire index, stop and ask when pre-existing staged changes are outside the requested commit.

2. **Validate**

   Skip generated output and files ignored by Git. Run the repository's documented full verification command before committing; skip it only when the user explicitly waives testing. Report failures instead of bypassing them. Also run:

   ```bash
   git diff --check
   git diff --cached --check
   ```

   If a required check fails, fix the cause when it is within scope; otherwise stop and report the failure. Do not bypass Git hooks.

3. **Stage intentionally**

   Stage explicit paths, for example:

   ```bash
   git add -- path/to/file
   ```

   For files containing both intended and unrelated hunks, stage only the intended hunks. Use `git add -p` when interactive selection is available; otherwise generate a filtered patch and apply it with `git apply --cached`. Do not use `git add -A`, `git add .`, or `git commit -am`.

   Then verify the index:

   ```bash
   git status --short
   git diff --cached --check
   git diff --cached --stat
   git diff --cached
   ```

   Confirm there are no secrets, local configuration files, build artifacts, temporary files, or unrelated changes in the staged diff. Review staged diffs for comment additions that violate `.agents/rules/comment.md`. If the change is non-trivial, use the `tolim-review` skill before creating the commit.

4. **Create the commit**

   Write one single-line subject that follows `.agents/rules/commit.md`:

   ```text
   <type>: <subject>
   <type>!: <subject>
   ```

   Keep the complete message to one line and at most 72 characters. Use lowercase English, imperative mood, and no trailing period. Do not add a body, change list, or extra trailers. If the environment appends a mandatory attribution trailer, allow only that trailer.

   Create the commit without bypassing hooks:

   ```bash
   git commit -m "<subject>"
   ```

   If multiple coherent changes were requested, repeat the inspect, validate, stage, and commit steps for each one. Do not amend an existing commit unless the user explicitly asks.

5. **Verify and report**

   Confirm the result:

   ```bash
   git log -1 --format='%h %s'
   git status --short
   ```

**Output**

Report:
- The commit hash and subject
- Whether the worktree is clean
- Any remaining unstaged or untracked changes

**Guardrails**
- Execute this workflow only after the user explicitly asks to commit; never stage or commit on your own initiative
- Never push or update a remote ref
- Do not amend an existing commit unless the user explicitly asks
- Do not bypass Git hooks or report the task as complete when a required check fails
- Do not unstage or overwrite user-owned staged changes, and do not include pre-existing staged changes that fall outside the requested commit without asking first
- Do not use `git add -A`, `git add .`, or `git commit -am`
- Commit on the dedicated feature branch required by `.agents/rules/commit.md`; never commit directly on `main`
- Do not use, pop, apply, drop, or modify a stash unless the user explicitly instructs it
