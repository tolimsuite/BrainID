# Architecture Decoupling Rules

These rules apply after any major change and whenever a change crosses layer, crate, service,
package or protocol boundaries.

## Trigger

- A major change is a new module or user-visible feature, a new or changed boundary interface
  (service, protocol, SDK contract, persisted, cache or event format), or a refactor that moves
  responsibilities across layers. Localized bug fixes and internal-only changes that keep
  existing contracts unchanged are not major changes and do not require a decoupling pass.
- After completing a major change, ask the user explicitly whether to map the project
  relationships and run a layered decoupling pass before closing the task. During a decoupling
  pass, do not start a structural refactor or change an interface without the user's approval; use
  the answer to scope the pass. Outside a decoupling pass, an interface change required by the
  user's requested work proceeds normally after updating every consumer, contract fixture and
  test; flag contract-affecting changes (protocol, SDK contract, public API, persisted data) for
  explicit approval.
- Use the `tolim-architecture-decoupling` skill for the procedure and report format.

## Layers and Ownership

- Draw the layers the repository already uses (for example `brainid-support`, `brainid-communal`,
  `brainid-core`, the application and protocol crates, the four `apps/*` services, `web/apps`,
  `web/packages`, and the SDK core/adapter split) and name every module in scope.
- Every responsibility has exactly one owning layer or module. State what each owner owns, what
  it must not know about, and which direction its dependencies may point. Do not duplicate a
  responsibility across layers and do not let a lower layer depend on an upper layer.
- Name the allowed entry points. If two layers need the same behavior, the shared behavior lives
  in the lower layer or a shared package, not in copy-pasted helpers.

## Interfaces Before Internals

- For every boundary between layers, write down the contract: inputs, outputs, error/result
  shape, invariants, side effects (persistence, events, cache keys, cookies) and who is allowed to
  call it. Use the repository's existing request/response, trait, struct, event and protocol
  types as the source of truth.
- Once the contract is agreed, the internals may change freely without changing callers.
  Interfaces change only deliberately: update every consumer, the committed API/contract/SDK
  fixtures and tests together, and state the compatibility or migration impact. Never let an
  interface change silently as a side effect of a refactor.
- Prefer explicit typed boundaries over passing raw maps, strings, `serde_json::Value` or
  transport DTOs across layers.
- Do not add an abstraction for a hypothetical future consumer; follow the scoping rules in
  `AGENTS.md` Workflow (keep changes scoped) and the `tolim-conservative-code-edits` skill
  (`.agents/skills/tolim-conservative-code-edits/SKILL.md`).

## Deliverable

- Produce a compact report: layer map, ownership/responsibility table, boundary contracts, where
  coupling or ownership violates the rules, the smallest set of moves that fixes it (ordered),
  risks and the verification that proves behavior is unchanged.
- Accepted structural decisions are recorded in existing repository documentation or rules (or
  an OpenSpec change artifact), keeping `AGENTS.md` and the rules aligned whenever boundaries or
  owners change; only new standalone generated reports require an explicit user request.
- Keep the report itself in the task summary or PR description unless a repository/OpenSpec
  document or the user asks for it there.

## Review

- Confirm each layer has one clear owner, dependencies point in one direction without cycles,
  every boundary has an agreed contract, and the change adds no behavior regression.
- Contract-affecting moves require the repository's full verification commands and, when a
  protocol or SDK contract changed, the three-SDK conformance updates.
