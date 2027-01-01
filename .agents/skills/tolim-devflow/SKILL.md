---
name: tolim-devflow
description: "Route software development lifecycle work across requirements clarification, PRD, architecture, prototyping, frontend/backend development, data modeling, testing, deployment and delivery documentation, aligning requirements before advancing stage by stage and staying stack-agnostic. Use when starting or iterating on a software project, or when carrying out requirements clarification, PRD, architecture, prototyping, frontend/backend development, data modeling, testing, deployment or delivery documentation work. Also use when the user says \"devflow\", \"use devflow\", \"follow the full development process\", or \"standardized development\". Ordinary Q&A does not need to start the full flow."
license: Apache-2.0
metadata:
  author: tolim
  version: "1.0.0"
---

devflow packages the installed software development lifecycle method into a single loadable entry point. It covers every stage from requirements clarification to delivery documentation, guides aligning requirements first, and then advances stage by stage within the task scope.

**Repository rules:** Facts and conventions in this repository are governed by the root `AGENTS.md` and `.agents/rules/`; this skill only provides method. Use the stages needed for the task scope; do not force the full flow or create new documents. Do not write generated outputs into the repository unless the user asks. See `.agents/rules/testing.md` and `.agents/rules/release.md` for verification commands (indexed by `AGENTS.md`); do not commit or push unless the user explicitly asks.

## Loading and execution

1. **Read the master rules and stage material**

   On first use, read the [master rules](references/devflow.md) first, then read the file for the matching stage in "Stage routing" below for this task; do not read all files at once.

2. **Resolve relative paths from this skill's directory**

   Relative paths resolve from this skill's directory. The stages in the table are reference material packaged here; the host is not required to have same-named sub-skills installed. References in the original text to "calling a devflow sub-skill" mean reading the matching file in this package and applying its method; do not invent tool calls.

3. **Requirements first, stages within scope**

   For a new or iterated software project, clarify through the requirements stage first, produce written conclusions and confirm them; reuse already-confirmed material and only fill gaps affecting the task. When doing only a specified stage, check its required inputs first and do not expand into a full-project redo on your own.

4. **Output proportional to task size**

   Save output proportional to the task size at each stage, confirm and hand off per the original process. Write technical versions, paths and business conventions into project fact files; do not fabricate information, test results or deployment status.

5. **Follow user scope and authorization**

   When the user asks for a lighter process, merge documents and stage reports, and read only the necessary references; follow the user's explicit scope and existing authorization. Database design can be done before coding; order work by real dependencies.

## Stage routing

| Stage | Read | Output |
|---|---|---|
| 0 Requirements clarification | [devflow-requirements](references/devflow-requirements.md) | Requirements conclusion summary |
| 1 Requirements document | [devflow-prd](references/devflow-prd.md) | PRD and acceptance criteria |
| 2 Product definition | [devflow-product-definition](references/devflow-product-definition.md) | Roles, permissions and feature matrix |
| 3 Architecture design | [devflow-architecture](references/devflow-architecture.md) | Layers, directories and architecture decisions |
| 4 Prototype design | [devflow-prototype](references/devflow-prototype.md) | Page layouts and interaction flows |
| 5 Visual design | [devflow-design-style](references/devflow-design-style.md) | Color palette, typography and design tokens |
| 6 Technology selection | [devflow-tech-stack](references/devflow-tech-stack.md) | Tech stack, versions and run conventions |
| 7 Code conventions | [devflow-code-conventions](references/devflow-code-conventions.md) | Naming, validation and error-handling constraints |
| 8 Frontend development | [devflow-frontend-dev](references/devflow-frontend-dev.md) | Page, component and interaction implementation |
| 9 Backend development | [devflow-backend-dev](references/devflow-backend-dev.md) | API, authentication and business logic |
| 10 Database design | [devflow-database](references/devflow-database.md) | Data model and migration plan |
| 11 Testing and verification | [devflow-testing](references/devflow-testing.md) | Test strategy, smoke tests and test report |
| 12 Deployment and operations | [devflow-deployment](references/devflow-deployment.md) | Deployment, verification and rollback instructions |
| 13 Delivery documentation | [devflow-docs](references/devflow-docs.md) | User manual, development and handover docs |

## Host adaptation

- For questioning, document-generation and execution tools mentioned in the original text, use the equivalent capabilities the current platform actually provides. Without a questioning tool, ask directly in the conversation; without Word/PDF tools, output Markdown and state the limitation.
- Do not claim that a tool exists, a command has run or a file has been generated.
- File edits, code execution, deployment and external changes are bounded by host capabilities and user authorization; requirements confirmation does not grant deployment credentials or production-environment access.
- When a runtime environment is missing, provide actionable steps and clearly state what remains unverified.

## Notes

The 15 reference documents (the master devflow skill plus 14 stage documents) are English translations of the upstream devflow skills. This file is the integration entry point added on 2026-10-12 and translated for this repository on 2027-01-01; sources and licenses are in [SOURCE.md](SOURCE.md) and [LICENSE](LICENSE).

For detailed usage and copyable prompts, see the [usage guide](README.md).

## Guardrails

- `AGENTS.md` and `.agents/rules/` take precedence; this skill does not override repository conventions.
- Do not force the full flow or force creating documents; output stays proportional to task size.
- When doing only a specified stage, do not expand into a full-project redo on your own.
- Do not fabricate information, test results, deployment status or tool operations that were not executed.
- Do not write generated outputs into the repository unless the user asks, and do not commit or push unless the user explicitly asks.
- Requirements confirmation does not grant deployment credentials or production-environment access.
