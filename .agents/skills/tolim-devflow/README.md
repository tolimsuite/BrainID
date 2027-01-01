# Devflow Usage Guide

## What This Is
Devflow is a software-development methodology skill suite containing 1 orchestration entry point and 14 stage modules. It helps an Agent turn vague ideas into clear requirements, then progressively complete design, implementation, verification, and delivery.

It provides a working methodology and does not ship models, terminals, browsers, databases, or deployment accounts. Actually writing files, running code, testing, and deploying depends on the Agent using it already having the corresponding tools and permissions; a pure chat environment mainly produces plans and text.

## Installation and Activation
Install and enable this skill in a client or agent that supports skills. In this repository the skill is registered as `tolim-devflow`; the 14 stage documents remain internal references under `references/` rather than separately installed skills. The upstream single-entry zip packages (`devflow-qianwen-1.0.0.zip`, `devflow-original-15-skills.zip`) are historical upstream packaging and are not part of this repository.

## The Simplest Way to Start
After installing, say in the conversation:

> Use devflow; I want to build an inventory management system. First help me clarify the usage scenarios, core features, and acceptance criteria, then proceed through the full workflow.

First answer the Agent's requirements questions and confirm the "Requirements Summary Minutes", then proceed stage by stage. You can also use natural language such as "develop using the devflow methodology" or "follow the standard full software delivery process". If a specific client supports explicit skill selection, select `tolim-devflow` from the skill list; Qianwen is not required to support `$tolim-devflow` syntax.

## Common Prompts

### Full Workflow for a New Project
> Use devflow to develop an appointment management system for administrators and customers. First clarify the requirements, define the v1 scope and acceptance criteria, then proceed through PRD, design, development, testing, and delivery.

### Adding a Feature to an Existing Project
> Use devflow to add role and permission management to the current project. First read the existing code and project documentation, confirm the scope of changes, stay on the existing tech stack, then provide implementation and testing plans.

### Running a Single Stage
> Use devflow's architecture design stage. Requirements and the PRD are confirmed; based on the existing materials, output the module breakdown, directory structure, and key architecture decisions without coding.

> Use devflow's testing stage to check test coverage against the current acceptance criteria; if there is an execution environment, run the tests; otherwise output an executable test checklist and flag unmeasured items.

In the integrated edition, stages are specified through this natural language; the 14 stage files are internal reference material, and there is no claim that the platform registers them as separate skills. The original multi-skill edition allows selecting each corresponding skill separately.

### Streamlined Workflow, Saving Tokens
> Use devflow in streamlined mode. After requirements are confirmed, merge the PRD, architecture, implementation conventions, and verification records into one Markdown file. Read only the material necessary for the current stage, avoid restating existing conclusions, ask only about critical gaps that affect implementation, and keep stage reports brief.

This reduces repeated content, does not guarantee a fixed token-saving ratio, and does not omit necessary requirements clarification and verification.

### Continuing an Unfinished Project
> Continue with devflow; first read the Project Facts File and existing stage outputs, state the current stage, confirmed content, and next step, and avoid redoing the requirements interview from scratch.

## Stages and Deliverables
The main entry `tolim-devflow` routes by requirements. Stage numbers follow the original skills; when dependencies exist, adjust by dependency order — for example, the data model may be settled before frontend/backend implementation, rather than mechanically waiting until coding finishes.

| Stage | Module | Work | Main Deliverables |
|---|---|---|---|
| 0 | `devflow-requirements` | Requirements clarification | Requirements Summary Minutes |
| 1 | `devflow-prd` | Requirements document | PRD and acceptance criteria |
| 2 | `devflow-product-definition` | Product definition | Roles, permissions, and feature matrix |
| 3 | `devflow-architecture` | Architecture design | Layers, directories, and architecture decisions |
| 4 | `devflow-prototype` | Prototype design | Page layouts and interaction flows |
| 5 | `devflow-design-style` | Visual design | Color palette, typography, and design tokens |
| 6 | `devflow-tech-stack` | Tech selection | Tech stack, versions, and runtime conventions |
| 7 | `devflow-code-conventions` | Code conventions | Naming, validation, and error-handling constraints |
| 8 | `devflow-frontend-dev` | Frontend development | Pages, components, and interaction implementation |
| 9 | `devflow-backend-dev` | Backend development | APIs, authorization, and business logic |
| 10 | `devflow-database` | Database design | Data model and migration plan |
| 11 | `devflow-testing` | Testing and verification | Test strategy, smoke tests, and test report |
| 12 | `devflow-deployment` | Deployment and operations | Deployment, verification, and rollback instructions |
| 13 | `devflow-docs` | Delivery documentation | User manual, developer documentation, and handoff documents |

## Suggested Information to Provide
State who the software is for, what problem it solves, must-have features for v1, the existing project path or materials, tech stack constraints, and the deployment environment. Missing information is clarified by the Agent; it does not fabricate business rules or test results.

By default, align on requirements before writing code; each stage produces a checkable deliverable. Actual project paths, technology versions, and conventions go into the Project Facts File; the generic skill itself stores no personal project information.

## Capability Boundaries
- Does not automatically gain local file or production environment permissions, and does not guarantee one-click go-live for arbitrary projects.
- When Word/PDF is needed in the documentation stage, use the document tooling available on the target platform; with only text tools, deliver Markdown first and state the limitation.
- Database, deployment, and external service operations depend on the actual environment and user authorization.
- The package contains no project source code, accounts, secrets, or project scan records.

## Source
Upstream: https://github.com/wanghecv/devflow-agent-skills
License: Apache-2.0, with the LICENSE retained in the package.
Packaging date: 2026-10-12. The original edition was taken from locally installed content and does not claim to match the latest upstream version; the integrated edition adds the routing entry and keeps the 15 reference documents (the master rules plus 14 stage documents) as English translations of the original skills (translated for this repository on 2027-01-01; see `SOURCE.md`).
