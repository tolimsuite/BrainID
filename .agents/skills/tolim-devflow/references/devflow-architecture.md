---
name: devflow-architecture
description: "Stage 3 of the devflow methodology — system architecture design. Trigger when the PRD/product definition is set and a layered architecture, directory structure, module division, and tech selection principles need to be designed, or the user says \"architecture design\", \"system architecture\", \"how to structure this project\", \"directory structure\", or \"layering\". Outputs a layered architecture plan, directory structure, core module design, and architecture decision records (ADR). General methodology, not tied to a specific framework."
version: 1.0.0
---

# devflow System Architecture Design

## Positioning
Turn the product definition into a technical skeleton: how to layer, how to organize modules, how to arrange directories, which direction dependencies flow, and where key cross-cutting capabilities (authentication/logging/errors/configuration) live. Good architecture lets subsequent development "know where every line of code belongs" and makes the system maintainable, extensible, and testable.

## When to use
- Building the skeleton after the PRD/product definition is finalized
- Clarifying the existing architecture before secondary development
- Making major architecture decisions or refactoring

## Deliverables
Architecture plan (layering diagram + explanation), directory structure, core module design, architecture decision records (ADR).

## Execution steps

### 1. Choose an architecture style (by project type)
- Small-to-medium Web/internal tools: **layered architecture** (presentation layer → application/API layer → domain/business layer → data access layer → storage) is sufficient; do not over-engineer.
- Complex business: consider a modular monolith divided into modules by domain, preferable to adopting microservices too early.
- Use microservices only when there is a clear need for independent deployment/teams/scaling; otherwise it is a burden.
- Principle: **start simple, leave room for evolution**; do not pay for imagined scale.

### 2. Define layers and dependency directions (core discipline)
- Clarify each layer's responsibilities, and require dependencies to flow unidirectionally from top to bottom; **cyclic dependencies are prohibited**.
- The presentation layer (pages/components) only calls application-layer interfaces and **never accesses the database directly**.
- Business logic is concentrated in the domain/business layer, not scattered across routes or pages.
- Data access is unified (ORM/Repository); upper layers do not write raw SQL.

### 3. Design the directory structure
- Organize by layer + by domain, with consistent, predictable naming.
- Clarify where each kind of file belongs: pages/routes, components, business logic, data access, utilities, configuration, types.
- Let people "know the responsibility just from the path."

### 4. Cross-cutting capability design
- **Authentication and authorization**: Unified middleware/guards, with permission checks placed early.
- **Error handling**: Unified error structure and layered propagation strategy.
- **Logging and auditing**: Key operations leave a trail, logs are leveled.
- **Configuration management**: Environment variables/configuration center; sensitive information never in code.
- **Transactions and consistency**: Transaction boundaries for cross-table write operations.

### 5. Core module design
- For the project's most complex/valuable modules (e.g., workflow engine, billing, recommendations, permissions), draw internal structure and interfaces.
- Define module external contracts and hide internal implementations.

### 6. Architecture decision records (ADR)
- Record each important decision: background, alternatives, trade-off rationale, conclusion. Makes it easy for later people (including AI) to understand "why it was designed this way."

## Handoff
- → devflow-tech-stack: The architecture style constrains concrete selections.
- → devflow-database: The domain model maps to the data model.
- → devflow-backend-dev / devflow-frontend-dev: Layering and directories are the coding skeleton.
- Upstream dependency: devflow-product-definition.

## Key pitfalls
- Over-engineering (microservices/complex DDD on small projects) → maintenance costs explode.
- Confused dependency directions, pages connecting directly to the database → coupling, hard to test, leaks.
- Inconsistent cross-cutting capabilities (auth/logging/errors) → duplication everywhere, full of holes.
- No ADRs → later people cannot understand design intent and change things arbitrarily.

## Verification
- Clear layering, unidirectional dependencies, no cyclic dependencies.
- Predictable directory structure, with clear ownership for every kind of file.
- Unified approach for cross-cutting capabilities; interface contracts for core modules.
- Key decisions recorded in ADRs.
