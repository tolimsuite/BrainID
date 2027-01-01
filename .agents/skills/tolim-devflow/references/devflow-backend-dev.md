---
name: devflow-backend-dev
description: devflow methodology stage 9 — backend API and business logic development. Trigger when API endpoints, authentication and authorization, business logic, transactions, data aggregation, or external integrations need to be implemented, or when the user says "write backend", "API endpoints", "auth", "business logic", or "server side". Outputs API conventions that follow layered architecture, patterns for authentication/permissions/transactions/errors/audit trails, and key implementation points for business logic. General methodology, not bound to a specific framework.
version: 1.0.0
---

# devflow Backend API and Business Logic Development

## Positioning
The backend carries business logic, data consistency, authentication/authorization, and auditing. It all lives in the lower layers of the layered architecture (API layer → business/domain layer → data access layer): a thin API layer, cohesive business logic, and centralized data access. This skill is language/framework-agnostic and focuses on general engineering concerns.

## When to Use
- Adding/modifying any API endpoint
- Implementing authentication/authorization, business rules, transactions, data aggregation
- Integrating with external systems
- Troubleshooting auth/consistency/performance issues

## Deliverables
API endpoints + business logic + data access that pass build and lint, with contracts aligned with the frontend.

## Execution Steps

### 1. API Layer Conventions
- Design routes by resource, with semantic HTTP methods (GET read/POST create/PATCH update/DELETE delete) or a unified RPC style, consistent globally.
- Unified response structure: success returns the data body; failure returns a unified error structure `{ error/code/message }` + an appropriate status code (400 bad parameters/401 unauthenticated/403 forbidden/404 not found/409 conflict/500 server error).
- Keep the API layer "thin": only input validation, authorization, calling the business layer, and assembling responses — no piling up of business logic.
- Version the API (e.g., /v1/) to allow evolution.

### 2. Authentication and Authorization (General RBAC)
- Authentication: issue/verify tokens (e.g., JWT), parse the current user identity from the request. Hash credentials such as passwords for storage, never plaintext; encrypt sensitive transport.
- **Permissions first**: the first step of a protected endpoint is authentication — get the current user → check role/permission (against the permission matrix in devflow-product-definition) → deny with 403 immediately if unauthorized, before any business logic.
- Centralize permission checks in shared middleware/guards/utility functions; do not scatter repeated implementations in each endpoint.
- Filter data-level permissions (own/own department/all) in the query layer, not merely by hiding buttons in the frontend.

### 3. Business Logic Layer
- Business rules are concentrated in the domain/business layer, independently testable, and not dependent on a specific HTTP framework.
- Implement complex state transitions with a state machine: validate transition legality (reject illegal transitions) → execute side effects → record the audit trail.
- Workflow/approval systems: extract the workflow engine into an independent module exposing a clear contract externally and hiding implementation internally (serial/parallel/countersign and other patterns are configurable).

### 4. Transactions and Consistency
- Write operations spanning multiple tables/steps must be wrapped in a transaction to guarantee atomicity — all succeed or all roll back.
- Typical scenarios: state change + audit trail + related updates must be in the same transaction; never split them apart.
- Guard against races in concurrent writes with transaction isolation/optimistic locking/idempotency keys.

### 5. Auditing and Audit Trails
- Key operations write to an audit log/trail table (append-only, insert-only, never modified).
- Record who/when/what/before-after for traceability and compliance.

### 6. Data Aggregation and External Integration
- Aggregation/statistics logic lives in the business layer, called by pages/APIs; scope/paginate queries before aggregating to avoid full table scans.
- External integrations: read configuration (endpoint/key) from config/secret management, never hardcode; set timeouts and retries on calls; degrade gracefully or fail explicitly; mind rate limiting and idempotency.

### 7. Error Handling and Security
- Wrap business code in try/catch; catch logs context and returns the unified error structure without leaking stack traces externally.
- Prevent injection (parameterized queries), privilege escalation, XSS/CSRF; validate all input; mask sensitive information.

## Handoff
- → devflow-testing: API contracts, the permission matrix, transaction atomicity, and state machines are the test focus.
- → devflow-frontend-dev: agree on request/response structures.
- Upstream dependencies: devflow-database / devflow-code-conventions / devflow-architecture / devflow-product-definition.

## Key Pitfalls
- API layer stuffed with business logic → hard to test, hard to reuse.
- Forgetting permissions first or only hiding in the frontend → unauthorized access.
- Writing state changes and the audit trail separately without a transaction → inconsistent data on mid-way failure.
- Writing framework APIs from memory (e.g., async params needing await) → runtime errors.
- Hardcoded secrets, external calls without timeouts → leaks, cascading failures.

## Verification
- Build + lint pass.
- Manual testing: normal (200)/unauthenticated (401)/unauthorized (403)/invalid input (400)/illegal transition (rejected)/transaction rollback all behave as expected.
- Each key operation has exactly one corresponding audit record; aggregation results are accurate.
