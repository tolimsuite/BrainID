---
name: devflow-requirements
description: "Stage 0 of the devflow methodology — requirements conversation and clarification. Trigger when the user proposes building some software but the requirements are vague, needs to converge ideas into executable conclusions, or says \"let's talk about requirements first\", \"help me clarify what to build\", \"start a new project\", or \"requirements clarification\". This is the mandatory prerequisite step for the entire development process; it turns vague ideas into written requirements conclusion minutes through structured questioning, without writing any code. Tech-stack agnostic and business agnostic."
version: 1.0.0
---

# devflow Requirements Conversation and Clarification

## Positioning
Converge a vague idea like "I want to build an XX" into an executable, verifiable requirements conclusion minutes through structured questioning. This is the landing point of the golden rule "conversation first, execution second," and the step that most easily saves money in the whole project—asking one more question in the requirements stage saves a day of rework in the development stage.

## When to use
- The user proposes building software but the requirements are unclear
- The first step of starting a new project
- Scope needs to be re-aligned before secondary development
- The user says "let's talk first" or "help me sort out the requirements"

## Deliverable
A "Requirements Conclusion Minutes" document, used as input to the PRD stage.

## Execution steps

### 1. Open the topic with structured questions (focus on a few key questions at a time; do not ask 20 at once)
Prefer multiple-choice tools like AskUserQuestion to reduce the user's answering effort. Core clarification dimensions:
- **Goals and motivation**: What problem does this solve? Who is it for? What does success look like?
- **Users and roles**: What types of users are there? What are each one's core needs and permission differences?
- **Core scenarios**: What are the 3–5 most frequent and important usage scenarios?
- **Scope boundaries**: What will this phase do, and what will it explicitly not do (MVP boundary)?
- **Constraints**: Is the tech stack already decided? Deployment environment? Compliance/security requirements? Time/budget?
- **Data and integration**: Which external systems/data sources need integration?
- **Acceptance criteria**: What counts as done? Are there quantitative metrics (performance/efficiency/capacity)?

### 2. Follow-up and clarification techniques
- Use 5 Whys to get at the root cause of vague statements ("I want a backend" → a backend for whom, managing what, and why now).
- For each feature, ask "who uses it in what situation to accomplish what," distinguishing real needs from pseudo-needs.
- Proactively surface assumptions: "I understand you mean X, correct?" Let the user confirm or correct.
- Distinguish "Must/Should/Could" to pave the way for scope trade-offs.

### 3. Converge into conclusion minutes (structured write-down)
The minutes should include: a one-sentence project definition, goals and non-goals, user role list, core scenario list, MVP scope boundary, known constraints (technical/environmental/compliance/time), external integrations, acceptance criteria and quantitative metrics, and open questions (marked with XXX or "to be confirmed").

### 4. Confirmation loop
Read the minutes back to the user for confirmation, and proceed to the PRD stage only after reaching agreement. Resolve disagreements on the spot; do not move forward with unresolved questions.

## Handoff
- → devflow-prd: The minutes are expanded directly into the formal PRD.
- → devflow-product-definition: Roles and scenarios are inputs to the feature matrix.
- → devflow-tech-stack: Constraints (whether the tech stack is decided, deployment environment) determine the selection space.

## Key pitfalls
- Throwing too many questions at once, fatiguing the user → batch them and use multiple-choice questions.
- Recording whatever the user says without digging into root causes → pseudo-requirements enter development.
- Being afraid to surface assumptions and silently misunderstanding → restate to confirm.
- Not drawing scope boundaries → requirements expand endlessly and never finish.
- Not recording open questions → later everyone guesses differently, creating disagreement.

## Verification
- The minutes cover all dimensions above with nothing missing.
- The user has explicitly confirmed the minutes.
- All open items are marked, with no hidden assumptions.
