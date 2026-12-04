# Comment rule

## Scope

- Comments are allowed only in Java source files.
- Never add comments to SQL, XML, YAML, JSON, Gradle, shell, properties or Markdown files.
- Existing comments outside Java are not permission to add more; do not copy them into new files.
- This rule applies to new and changed code. Do not mass-rewrite untouched files.

## Format

- The only permitted form is a short English single-line comment introduced by `//`.
- Write the comment directly above the statement, field, method or class it explains.
- Do not use `/* ... */`, Javadoc `/** ... */`, consecutive `//` blocks, banners, separators,
  disabled code or decorative slash runs.
- Keep one idea per comment. If the idea needs a paragraph, improve the code or move the
  explanation to a task summary or note.

## Content

- Explain why the code exists, the constraint it preserves or the failure it prevents.
- Do not restate what a clear name already says.
- Update or delete a comment when the code changes; stale comments are defects.
- Rename code instead of adding a comment that explains a poor name.
- Do not leave commented-out code. Delete it; Git retains the history.
- A `TODO` or `FIXME` is allowed only when it names a tracked task and a concrete reason the work
  cannot be completed now.
- Do not add generated, boilerplate or author-tag comments.

## Generated-code exemption

- Files produced by the shadcn CLI under `brainid-web/packages/share-ui/src/components/ui/`
  may keep the headers and inline comments that the generator emits.
- Files produced by the OpenAPI generator under `brainid-web/packages/api-client/src/` may keep
  the generated banner and comments that the generator emits.
- The exemption covers only those generated files as emitted. Do not copy their comments into
  hand-written files, do not add new comments while editing them, and prefer regenerating over
  editing generated code.
- The Java-only rule above still applies to every other file.

## Review

For touched Java files, scan for forbidden forms:

```bash
rg -n --glob '*.java' '/\*' <touched Java paths>
rg -n -U --glob '*.java' '^\s*//.*\n\s*//' <touched Java paths>
```

Inspect added lines for comments in non-Java files:

```bash
git diff --cached -- '*.sql' '*.xml' '*.yml' '*.yaml' '*.json' '*.gradle' '*.sh' '*.md'
```

Omit `--cached` when reviewing unstaged changes.

Report any removed violations and why each remaining comment earns its place.
