---
name: devflow
description: "Master control for the universal software delivery methodology. Applies to end-to-end development from requirements to delivery for any software project (Web/internal tools/API services/mobile/data systems, etc.). Trigger when the user wants to build from scratch or do secondary development of a software system, needs a standardized development process, or mentions devflow, developing by the methodology, end-to-end delivery process, or standardized development. This skill is the orchestration entry point that guides calling each stage sub-skill in order and carries the golden rule \"conversation first, execution second\" along with the global engineering discipline. Not bound to any specific tech stack or business domain."
version: 1.0.0
---

# devflow · Universal Software Delivery Methodology Master Control

This is a **tech-stack-agnostic, business-agnostic** software delivery methodology covering the entire chain from a vague idea to formal delivery. It does not choose frameworks for you or assume your business; instead, it gives you a standard pipeline for "what order to do things in, what each step produces, how to hand off, and how to verify." Any AI (Qoder / Codex / Claude, etc.) or engineer who installs this skill set can advance a project at a unified pace.

> Relationship to `collabflow`: `collabflow` is a **concrete implementation instance** of devflow for "dispatch/collaboration/process management" systems (bound to specific choices such as Next.js/Prisma/Langke Digital-Intelligent Collaboration). For generic projects, use devflow; for similar collaboration systems, you can directly refer to collabflow.

## When to use
- Building any software system from scratch
- Doing standardized secondary development on an existing project
- A team/multiple AIs collaborating and needing a unified development pace and output standard
- The user says "follow the methodology", "go through the standard process", or "standardized development"

## Golden rule: conversation first, execution second
**Before any development action, the requirements conversation (devflow-requirements) must be completed and a written conclusion formed.** Skipping the conversation and writing code directly is not allowed. When requirements are unclear, ask more questions rather than guessing.

## Full pipeline (call sub-skills in order)

| Stage | Sub-skill | Deliverable |
|---|---|---|
| 0 Conversation | `devflow-requirements` | Requirements conclusion minutes |
| 1 Requirements | `devflow-prd` | PRD requirements document |
| 2 Product | `devflow-product-definition` | Role/module/feature matrix |
| 3 Architecture | `devflow-architecture` | Architecture plan + directory structure |
| 4 Prototype | `devflow-prototype` | Page prototypes/wireframes |
| 5 Design | `devflow-design-style` | Design language + visual standards |
| 6 Tech Stack | `devflow-tech-stack` | Tech selection + version locking |
| 7 Conventions | `devflow-code-conventions` | Code style/checks/loop constraints |
| 8 Frontend | `devflow-frontend-dev` | Pages + components |
| 9 Backend | `devflow-backend-dev` | API + business logic |
| 10 Database | `devflow-database` | Data model + change SOP |
| 11 Testing | `devflow-testing` | Test points + smoke tests + metric verification |
| 12 Deployment | `devflow-deployment` | Deployment + operations |
| 13 Documentation | `devflow-docs` | Delivery documentation |

> Stages can reasonably run in parallel: once the PRD is finalized, product definition/architecture/prototype/design/tech stack/database can run in parallel; once the tech stack and conventions are finalized, frontend and backend can run in parallel.

## Global engineering discipline (shared by all sub-skills)
- **Documentation first**: Each stage has a clear deliverable that is confirmed before entering the next stage.
- **Record facts and conventions**: The project's specific selections, versions, paths, and conventions are recorded uniformly in a "Project Facts File" (such as `DEVELOPMENT_GUIDE.md` / `AGENTS.md`); skills only describe methods and never hardcode project details.
- **Unidirectional dependencies**: Clear layering; cyclic dependencies are prohibited; upper layers may depend on lower layers, never the reverse.
- **Boundaries are validation**: All external input is validated at the entry point; all protected operations authenticate first.
- **Write operations must be atomic**: Multi-step data changes use transactions and can roll back on failure.
- **Traceability**: Key state changes leave a trail for auditing and troubleshooting.
- **No fabrication**: Use `XXX` placeholders or ask for unknown information; never invent versions/interfaces/data.

## Execution steps
1. **Identify project type and current state**: New build or secondary development? If code already exists, first read the project facts file and directory structure.
2. **Mandatory conversation**: Call `devflow-requirements` to clarify goals, scope, constraints, and acceptance criteria, and form conclusions.
3. **Advance along the pipeline**: Call each stage's sub-skill in order (or reasonably in parallel), continuing only after each stage's deliverable is confirmed.
4. **Follow discipline throughout**: Obey the global engineering discipline above and the specific conventions in the project facts file.
5. **Delivery wrap-up**: Testing → smoke tests → deployment → documentation.

## Key pitfalls
- Skipping the requirements conversation and writing code directly (violates the golden rule)
- Hardcoding a specific tech stack/version into the generic process (should go into the project facts file)
- Rushing forward before a stage deliverable is confirmed, leading to high rework cost
- Fabricating interfaces/versions/data instead of asking or using placeholders

## Verification
Self-check each stage: Are the deliverables complete? Do they comply with the global discipline? Have they been confirmed? The final system must pass the core test points and smoke tests of `devflow-testing`.
