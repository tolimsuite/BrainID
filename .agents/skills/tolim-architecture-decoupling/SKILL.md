---
name: tolim-architecture-decoupling
description: "After a major change, ask the user whether to map project relationships and run a layered decoupling review: assign one clear owner per layer, define input/output contracts at every boundary, keep interfaces stable while internals change, and propose minimal decoupling moves. Use after a major change or when the user asks to map responsibilities, layers or contracts, or says 'decouple', 'layers', '梳理项目关系', '分层解耦', or 'review architecture boundaries'."
compatibility: Requires this repository's AGENTS.md and .agents/rules/.
metadata:
  author: tolim
  version: "1.0.0"
---

Run a layered decoupling pass over the project relationships touched by a major change, so each
layer has one owner and every boundary has an explicit input/output contract.

**Repository rules:** `AGENTS.md` and `.agents/rules/` take precedence over this skill. Read
`.agents/rules/architecture-decoupling.md`, `.agents/rules/code-style.md`, and the rules for every
area in scope before proposing moves. Do not commit or push changes unless the user explicitly
asks.

**When to use:** after a major change — a new module or user-visible feature, a new or changed
boundary interface (service, protocol, SDK contract, persisted, cache or event format), or a
refactor that moves responsibilities across layers — or when the user asks to map project
relationships or decouple layers. Localized bug fixes and internal-only changes that keep
existing contracts unchanged do not need this pass.

## Steps

1. **Ask first.** After a major change, ask the user whether to map the project relationships and
   run the layered decoupling pass before closing the task. If the user declines, record the
   answer and stop. During a decoupling pass, do not refactor structure or change an interface
   without explicit approval; outside a pass, an interface change required by the user's requested
   work proceeds normally after updating consumers, contract fixtures and tests, with
   contract-affecting changes flagged for approval.
2. **Scope the pass.** List the modules, entry points, data and event flows, persisted keys and
   public interfaces involved. Read the implementation and tests first; use
   `codegraph_codegraph_explore` (or `codegraph explore`) when the index exists.
3. **Draw the layers.** Produce a table with one row per module/layer: `layer/module`, `owns`,
   `must not know about`, `allowed dependencies`. Flag responsibilities with no owner, ambiguous
   owners, duplicated behavior, upward dependencies and cycles.
4. **Write the boundary contracts.** For every boundary in scope, record: consumer → provider,
   inputs, outputs, errors/results, invariants and side effects (persistence, events, cache keys,
   cookies), the contract source (type, route, OpenAPI, SDK contract, schema, event) and its
   consumers. Compare the documented contract with code and tests.
5. **Identify coupling violations.** Name transport types leaking into domain layers, cross-layer
   reaches, hidden shared state, duplicated logic and implicit contracts, each with a file and
   line reference.
6. **Propose the smallest move set.** For each move state why it is needed, which boundary or
   contract it touches, whether it is internal-only or an interface change, order, risks,
   compatibility and migration impact, and the tests/commands that prove behavior is unchanged.
   Separate changes that can be done now from changes that need the user's approval.
7. **Deliver the report** in the task summary or PR description (or the OpenSpec change when one
   exists; record accepted structural decisions in existing repository documentation/rules and
   keep `AGENTS.md` and the rules aligned when owners or boundaries change). Only create a new
   standalone generated document when the user asks.
8. **After approval, implement one move at a time.** Keep contracts stable unless an interface
   change was approved; run the repository's full verification and the real main-flow checks
   from `.agents/rules/real-flow-testing.md`.

## Report template

```text
Layers and owners
| Layer/module | Owns | Must not know about | Allowed dependencies |

Boundary contracts
| Consumer → Provider | Input | Output | Errors/side effects | Contract source | Consumers |

Coupling findings
- <severity>: <file:line> — <violation> — <smallest fix>

Proposed moves (ordered)
1. <move> — internal | interface change — risk — verification
```

## Guardrails

- Never change a public interface, persisted format, cache key or protocol contract silently;
  list every consumer and update contract fixtures when an interface change is approved.
- Do not add abstractions for hypothetical future consumers; follow the `AGENTS.md` Workflow
  scoping rules and the `tolim-conservative-code-edits` skill.
- Do not commit or push; use `tolim-commit` only when the user explicitly asks.
