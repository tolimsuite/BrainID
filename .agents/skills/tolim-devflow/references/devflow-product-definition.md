---
name: devflow-product-definition
description: "Stage 2 of the devflow methodology — product definition. Trigger when the PRD needs to be refined into a role model, feature module matrix, page/interface list, and business rules, or the user says \"product definition\", \"feature matrix\", \"role permission design\", \"module division\", or \"page list\". Outputs a role-permission matrix, feature module list, page route list, and business/state rule definitions. General methodology, not tied to business."
version: 1.0.0
---

# devflow Product Definition

## Positioning
Translate the PRD's "functional requirements list" into a structure that the product can implement: who (roles) can do what (features/permissions) where (modules/pages), following which rules (business processes/state machines). This is the bridge connecting "requirements" and "architecture/development," and the source of the permission system and information architecture.

## When to use
- After the PRD is finalized, the product structure needs to be refined
- A role permission system needs to be designed
- Module division, page list, and state transition rules need to be sorted out

## Deliverables
Role-permission matrix, feature module list, page/route list, business and state rule definitions.

## Execution steps

### 1. Role modeling
- List all roles (including administrator/regular user/guest/auditor, etc.).
- For each role, clearly state: core needs, typical operations, data visibility scope.
- Identify hierarchy and mutual exclusion relationships between roles.

### 2. Feature module division
- Group features into modules by domain (e.g., user management / core business / reports / system settings).
- List sub-features under each module, marking priority and iteration.
- Clear module boundaries, high cohesion and low coupling, preparing for architectural layering.

### 3. Role-permission matrix (core deliverable)
- A two-dimensional matrix: rows = roles, columns = feature/resource operations (view/create/edit/delete/approve/export...).
- Each cell is marked allow / deny / condition (e.g., "self only", "own department only").
- Define permission dimensions (feature-level, data-level, field-level, operation-level) as the basis for backend authorization.

### 4. Page/route list
- List all pages with their routes, owning modules, and accessible roles.
- Mark page types (list/detail/form/dashboard/settings).

### 5. Business and state rules
- Define the state machine of core entities (state set + legal transitions + triggering actions + post-transition side effects).
- Clearly state business rules (constraints, validation, calculation definitions, approval rules).
- When processes/approvals are involved, define serial/parallel/countersign modes, etc.

## Handoff
- → devflow-architecture: Module division and permission dimensions determine layering and authorization design.
- → devflow-prototype: The page list is the prototype blueprint.
- → devflow-database: Roles, entities, and state machines map to data models.
- → devflow-backend-dev: The permission matrix and state rules are the basis for authorization and business logic.
- Upstream dependency: devflow-prd.

## Key pitfalls
- Missing roles or operation dimensions in the permission matrix → privilege escalation or rework to add permissions later.
- Missing definitions of illegal transitions in state machines → dirty states appear in the business.
- Blurry module boundaries → architectural coupling and unclear responsibilities.
- Page list does not specify accessible roles → frontend and authorization do not match.

## Verification
- The four elements—roles, modules, pages, and state machines—are all present.
- Every role×operation combination in the permission matrix has a clear conclusion.
- Every state in the state machine has incoming/outgoing transitions and no deadlocks.
