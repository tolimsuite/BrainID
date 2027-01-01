---
name: devflow-prd
description: "Stage 1 of the devflow methodology — expand the requirements conclusion minutes into a formal PRD. Trigger when the requirements conversation is complete and a structured requirements document needs to be produced, or the user says \"write a PRD\", \"requirements document\", \"organize the requirements into a document\", or \"requirements specification\". Outputs a complete PRD containing background, goals, roles, feature list, processes, non-functional requirements, and acceptance criteria. Tech-stack and business agnostic, applicable to any software project."
version: 1.0.0
---

# devflow PRD Requirements Document

## Positioning
Expand the "Requirements Conclusion Minutes" produced by the requirements conversation into a formal, structured, reviewable PRD that serves as the basis for development. The PRD is the shared baseline for all subsequent stages (product definition/architecture/testing/acceptance), clearly stating "what to build, for whom, and to what extent completion counts."

## When to use
- The requirements conversation is complete and a formal document is needed
- Requirements baseline needs to be aligned with the team/client
- Rebuilding the requirements document before secondary development

## Deliverable
A complete PRD (Markdown or Word).

## Execution steps

### 1. Standard PRD structure
1. **Document information**: Version, author, date, status, revision history (use XXX when unknown).
2. **Background and problem**: Why do this, current pain points, opportunities.
3. **Goals and non-goals**: Clearly state what is to be achieved and what will not be done in this phase (to prevent scope creep).
4. **Target users and roles**: Role profiles, each one's needs and permission differences.
5. **Core scenarios/user stories**: Describe high-frequency scenarios as "As an X, I want Y, so that Z."
6. **Functional requirements list**: Number, module, feature description, priority (Must/Should/Could), acceptance points.
7. **Business process description**: Steps/state transitions of key processes (text or flowchart).
8. **Non-functional requirements**: Performance (response time/throughput), availability, security and compliance, scalability, compatibility, capacity. Quantitative metrics must be testable.
9. **Data and integration**: Data entities involved, external system integrations.
10. **Acceptance criteria**: What counts as complete overall, verifiable item by item.
11. **Open questions/risks**: Items to be confirmed, assumptions, dependencies and risks.

### 2. Writing tips
- Requirements must be **verifiable**: avoid vague words like "good experience" or "fast"; replace them with "list load P95 ≤ 1s".
- Feature entries must be **atomic**: one entry covers one thing, making decomposition and testing easier.
- Make priorities explicit: use MoSCoW or RICE to help rank, with clear MVP boundaries.
- Put non-functional requirements in their own chapter; do not bury them in feature descriptions.
- Always use `XXX` placeholders for unknown information; do not fabricate.

### 3. Review loop
After producing the document, review it with the requester for confirmation and record revisions. Once agreed, freeze it as the baseline; subsequent changes go through a change process.

## Handoff
- → devflow-product-definition: The feature list is refined into a role-permission matrix and module matrix.
- → devflow-architecture: Non-functional requirements (performance/scalability/security) constrain architecture choices.
- → devflow-testing: Acceptance criteria and non-functional metrics are the source of test cases.
- Upstream dependency: the conclusion minutes from devflow-requirements.

## Key pitfalls
- Non-verifiable requirements → cannot test or accept.
- Missing non-goals → scope expands endlessly.
- Missing or vague non-functional requirements → architecture has no basis and performance issues arise.
- Feature entries too large and non-atomic → hard to decompose and estimate.
- Fabricating unknown information instead of using placeholders → distorted baseline.

## Verification
- All 11 structural chapters are present, and features are numbered with priorities.
- Every requirement is verifiable, and non-functional metrics are quantified.
- The requester has reviewed and confirmed it, and open items are marked.
