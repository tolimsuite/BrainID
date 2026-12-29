# CodeGraph Rules

These rules apply when exploring or indexing the repository with CodeGraph.

## Index

- The local CodeGraph index lives in `.codegraph/`. Only `.codegraph/.gitignore` is tracked;
  `codegraph.db`, sockets, PID files, and logs stay local and are ignored.
- Do not stage or commit `.codegraph/codegraph.db` or other generated index files.
- Run `codegraph init` only when the user explicitly asks; do not create or replace the index on
  your own. Do not run a full `codegraph index` rebuild unless asked. When the index exists, use
  it read-only.

## Synchronization

- When the index is stale, automatic refresh did not pick up changes, or CodeGraph reports
  missing/outdated symbols, run `codegraph sync` manually from the repository root as the
  fallback. Run it after large structural moves before relying on CodeGraph results.
- `codegraph sync` only updates the local ignored index; it must not change tracked files. If
  synchronization fails because of a stale lock, stop and report it instead of deleting state
  outside the workspace.

## Exploration

- When `.codegraph/` exists, use `codegraph_codegraph_explore` (or `codegraph explore`) before
  grep/find or reading files when locating or understanding code.
- Pass the repository path as `projectPath` when the server has no default project.
- Treat CodeGraph output as a snapshot used for navigation; confirm current source before editing
  files that may have changed since indexing.
- If the index is missing or stale for an area, try the manual `codegraph sync` fallback first;
  if it is unavailable or still stale, fall back to Grep/Glob/Read and say so instead of relying
  on stale symbol data.
