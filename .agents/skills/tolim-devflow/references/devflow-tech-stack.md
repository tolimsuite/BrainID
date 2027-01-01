---
name: devflow-tech-stack
description: "Stage 6 of the devflow methodology — tech stack selection and version locking. Trigger when frameworks, dependencies, databases, and build/deployment approaches need to be chosen and versions locked for a software project, or the user says \"tech stack\", \"which framework to use\", \"choose dependencies\", \"version locking\", or \"tech selection\". Outputs selection decision methods, a dependency list accurate to version numbers, build/run conventions, and dependency red lines. General methodology, presupposing no specific technology."
version: 1.0.0
---

# devflow Tech Stack Selection and Version Locking

## Positioning
Tech selection is not about chasing novelty; it is about **making the most worry-free choice under constraints**. This stage selects an appropriate tech stack based on project type, team capability, and constraints, locks versions precisely, and writes pitfall points as red lines so any later successor (including AI) does not repeat version pitfalls.

## When to use
- Determining the tech stack before setting up a new project
- Aligning with the existing stack before secondary development
- Assessing impact before upgrading dependencies

## Deliverables
A "Tech Stack and Dependency List": selection rationale + exact versions + build/run commands + dependency red lines, written into the "Project Facts File."

## Execution steps

### 1. Select by constraints (decision dimensions)
- **Project type**: Web app / internal tool / API service / mobile / data system / desktop, each with its mainstream stacks.
- **Team familiarity**: Prefer technologies the team already knows; learning cost > technical sophistication.
- **Constraints**: Deployment environment, performance requirements, compliance, budget, existing system integration.
- **Ecosystem and maintenance**: Choose mature technologies with active communities, complete documentation, and long-term maintenance; avoid obscure or abandoned projects.
- **Principle**: Sufficient is enough, do not over-select; boring mature technology beats exciting new technology.

### 2. Layered selection checklist
Determine layer by layer and explain the rationale:
- Language and runtime
- Frontend framework / UI approach / styling approach / icons
- Backend framework / API style (REST/GraphQL/RPC)
- Database / ORM or data access layer / cache
- Authentication and authorization approach
- Build tools / package manager / runtime version
- Deployment and process management approach

### 3. Version locking (key discipline)
- **Record the exact version number of every dependency** (distinguishing `^`/`~`/exact lock). Locking down key frameworks is recommended.
- Record runtime version requirements (e.g., Node/Python/Go versions).
- **Red line**: Major versions often contain breaking changes. Before writing any framework code, read the official documentation for that version (local `node_modules` or the official site); **do not rely on memory**—APIs may have changed.

### 4. Dependency red lines
- Explicitly prohibit things from being introduced (e.g., prohibiting heavy UI libraries to stay lightweight, prohibiting libraries with duplicate functionality).
- Before adding a dependency, evaluate: Is it necessary? Maintenance status? Size? Does it conflict with the existing stack?
- Fewer dependencies are better; each addition is a long-term maintenance burden.

### 5. Build/run conventions
- Fix the install / build / dev / test / start commands.
- Record environment specifics (e.g., special build flags, mirror registries, environment variables, Node version switching).

## Handoff
- → devflow-database: The selected ORM/database constrains schema design.
- → devflow-frontend-dev / devflow-backend-dev: The list is their technical prerequisite.
- → devflow-deployment: Build/run conventions are the basis for deployment.
- Upstream dependency: Layering and selection principles from devflow-architecture.

## Key pitfalls
- Writing framework APIs from memory (without reading the current version's docs) → using deprecated patterns, causing build/run errors.
- Not locking versions → different environments install different versions, "it works on my machine but not yours."
- Chasing novelty with immature technology → pitfalls with no community support.
- Introducing too many dependencies → large size, many conflicts, heavy maintenance.

## Verification
- The list covers every layer, with each item having a version number and selection rationale.
- In a clean environment, the standard commands install, build, and run successfully on the first try.
- Dependency red lines are clearly recorded, with no redundant dependencies.
