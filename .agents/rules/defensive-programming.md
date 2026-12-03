# Defensive Programming Rules

These rules restrict defensive programming to system boundaries. They apply to production code,
test code, and code review.

## Principle

- Validate once at the boundary and trust the value after it. Boundaries are HTTP input,
  configuration, external payloads, files, messages, and rows read from storage.
- Fail loudly. An impossible state is a defect; surface it where it is detected instead of
  converting it into a default value, an empty result, or a log line.
- Every guard must name the concrete input or state that reaches it. If no such input exists today,
  delete the guard.

## Prohibited

- Null checks on values that cannot be null: injected collaborators, objects created in the same
  method, records, and values already enforced by a constructor.
- `Objects.requireNonNull` calls that only restate a required constructor parameter.
- `try`/`catch` that logs and continues, returns a fallback, or rethrows the same exception.
- Catching `Exception` or `Throwable` outside a boundary handler.
- Empty catch blocks and ignored exceptions.
- Defaults that hide failure: `orElse(0)`, `orElse("")`, empty collections returned on error,
  unbounded retries, and best-effort branches that report nothing.
- The same validation repeated in controller, service, and repository. Validate where the rule is
  owned; downstream layers assume it.
- `Optional` parameters, fields, and collection elements, and `Optional` used only to avoid a null
  check.
- Defensive copies of immutable values and of collections that are never mutated.
- Type checks and casts for types the signature already guarantees.
- Parameters, overloads, flags, and abstractions added for hypothetical callers.
- Hardening of code the task does not touch: new guards, retries, or fallbacks on unrelated paths.
- Wrapping an exception without adding context.
- Injecting a required bean as `Optional` or `ObjectProvider` to tolerate its absence.

## Required

- Validate request bodies with `@Valid` and records, configuration at startup, and external
  payloads at the adapter that receives them.
- Enforce invariants in constructors and factory methods so callers never re-check them.
- When a guard is necessary, throw an exception that names the violated invariant and the offending
  value.
- Prefer types that make illegal states unrepresentable: records, sealed types, enums, and required
  constructor parameters.
- Handle an error only in the layer that can act on it; otherwise let it propagate.
- Return an empty collection only when empty is a valid answer; never use it as an error mask.
- Do not test states the types or schema make impossible; test boundary rejection instead.

## Review

- For every added `if`, `try`, `catch`, null check, `orElse`, default, and retry, ask which concrete
  input reaches it. Remove it when the answer is hypothetical.
- Inspect new catch blocks:

```bash
rg -n --glob '*.java' 'catch\s*\(' <touched Java paths>
```

- Report each removed guard and the failure it claimed to prevent.
