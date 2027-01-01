---
name: devflow-code-conventions
description: devflow methodology stage 7 — code style and validation/loop conventions. Trigger when naming, structure, error handling, validation style, loop style, or comment conventions need to be unified, or when the user says "code style", "coding conventions", "naming conventions", "validation style", "loop style", or "code review standards". Outputs an actionable, language-agnostic list of code constraints that keeps code consistent and maintainable across multi-person and multi-AI collaboration. General methodology.
version: 1.0.0
---

# devflow Code Style and Validation/Loop Conventions

## Positioning
This is the constitution for "how to write code". The tech stack decides the tools; this skill decides the rules — naming, structure, validation, loops, error handling, comments. The goal is that code written by any successor is indistinguishable from the existing codebase, lowering collaboration and maintenance costs. The principles are language-agnostic; concrete rules land in the language the project uses.

## When to Use
- Align with the conventions before writing any code
- Cross-check during Code Review
- Unify style for new members / new AIs taking over

## Deliverables
A "Code Constraints Checklist", written into the "Project Facts File" as a mandatory standard.

## Execution Steps (Constraint Dimensions)

### 1. Naming
- Unify casing conventions: variables/functions, types/classes, constants, and files/directories each use one style, consistent globally.
- Names carry meaning: booleans use is/has/can prefixes; functions start with verbs; avoid abbreviations and pinyin.
- One concept, one name globally — do not mix user in one place and account in another.

### 2. Structure and Organization
- Single responsibility: one file/function/class does one thing.
- Follow architectural layering; place code in the right directory (per devflow-architecture).
- Prefer early returns (guard clauses) to reduce nesting depth (generally no more than 3 levels).
- Control function length; split when too long; extract reusable logic and eliminate duplication (DRY, but without over-abstraction).

### 3. Validation Style (Checks)
- **Validate at the boundary**: all external input (request bodies, parameters, files, user input) is validated immediately at the entry point; invalid input returns an error at once and never proceeds in a broken state.
- **Permissions first**: protected operations authenticate and authorize before executing; deny immediately when unauthorized.
- **Fail early**: when preconditions are not met, return/throw early instead of deep nested ifs.
- **Clear contracts**: error messages are friendly to users and locatable for developers; never leak internal details/stack traces externally.

### 4. Loop Style
- Prefer functional style (map/filter/reduce) for pure data transformation — intent is clearer.
- Async loops that need sequential awaiting use `for...of` (or the language's equivalent serial construct); **never put async inside forEach** (uncontrolled concurrency, cannot await).
- Batch-run independent async tasks with concurrency primitives (e.g., Promise.all); run serially when there are dependencies.
- Create heavy resources (connections, clients) outside loops, not repeatedly with new inside the loop.
- Paginate/scope before traversing large datasets to avoid full loads.

### 5. Error Handling
- Do not swallow exceptions: no empty catch, no silently discarded errors.
- Handle by layer: low-level layers throw/log, boundary layers convert to unified error responses.
- Multi-step write operations use transactions so failures can roll back and keep consistency.
- Record enough context (what/where/why) for troubleshooting.

### 6. Comments and Documentation
- Comments explain "why", not "what" (the code itself says what).
- Annotate the reason at counterintuitive/breaking/special conventions (e.g., "red line: this table is append-only").
- Write documentation comments for public interfaces/complex algorithms.
- Keep comments in sync with code; stale comments are worse than none.

### 7. Consistency Backstop
- Use linter/formatter to automate what can be automated; humans only review what machines cannot (naming, structure, responsibility).
- Record the conventions in the "Project Facts File" so the team follows them together.

## Handoff
- → devflow-frontend-dev / devflow-backend-dev: this checklist is a mandatory constraint.
- → devflow-testing: validation style determines test assertion points.
- Upstream dependency: devflow-tech-stack (rules become concrete once the language is fixed).

## Key Pitfalls
- Async loops using forEach+async → races, cannot await, lost errors.
- No boundary validation / permissions not first → dirty data, privilege escalation.
- Empty catch swallowing errors → production issues impossible to diagnose.
- Inconsistent naming, multiple words for one concept → high reading cost, misunderstandings.
- Over-abstraction / premature optimization → obscure, hard-to-maintain code.

## Verification
- lint/format passes, no type/static-check errors.
- Spot-check new code against hard clauses such as naming, early returns, boundary validation, transactions, and permissions first.
- The conventions are recorded in the "Project Facts File" and known to the team.
