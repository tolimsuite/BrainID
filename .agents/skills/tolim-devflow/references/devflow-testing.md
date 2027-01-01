---
name: devflow-testing
description: devflow methodology stage 11 — testing and smoke tests. Trigger when a test strategy or test points need to be defined, a test report written, a smoke test run, non-functional metrics such as performance/robustness/efficiency verified, or when the user says "testing", "smoke test", "test report", "performance verification", "acceptance", or "unit testing". Outputs a layered test strategy, a smoke checklist, non-functional metric verification methods, and a test report structure. General methodology, not bound to a specific framework or business metric.
version: 1.0.0
---

# devflow Testing and Smoke Tests

## Positioning
Testing verifies three things: whether functionality is correct, whether non-functional metrics meet targets, and whether go-live is stable. Test points come directly from the PRD acceptance criteria, the product definition's permission matrix/state machines, and the architecture's key capabilities. This skill provides a general testing methodology; specific metrics are decided by the project's PRD.

## When to Use
- Feature development is done and needs verification
- Writing a test report before delivery
- Running smoke tests before deployment
- Verifying non-functional metrics such as performance/robustness/security

## Deliverables
Layered test cases, a smoke test checklist, and a "Test Report".

## Execution Steps

### 1. Layered Test Strategy (Test Pyramid)
- **Unit layer**: core business logic, state machines (legal/illegal transitions), permission decisions, calculation/aggregation functions, utility functions. Cover boundary and exception branches.
- **Integration/API layer**: for each endpoint test normal (200)/unauthenticated (401)/unauthorized (403)/invalid input (400)/not found (404); for multi-step write operations test transaction atomicity (mid-way failure should roll back with no dirty data).
- **Data layer**: constraints take effect, append-only audit trails (exactly one record per operation, history immutable), referential integrity.
- **End-to-end/UI layer**: key user journeys complete (login → core action → result), covering the four states loading/empty/error/no permission.
- Priority: core business paths and security/permissions are mandatory to test; peripheral UI may be sampled.

### 2. Smoke Tests (the minimal set that must run after deployment)
1. The application is reachable and health checks pass.
2. Logging in with an admin/regular account succeeds (authentication chain works).
3. Walk the core business main flow once; data lands correctly in the database, state advances, and an audit trail exists.
4. Unauthorized access to restricted resources is correctly rejected (403).
5. Key pages/endpoints have no fatal errors and logs show no anomalies.
> Smoke tests only verify "is it alive and does the main path work"; they do not aim for full coverage — release quickly.

### 3. Non-Functional Metric Verification (as defined in the PRD)
For each quantitative metric in the PRD, define a verification method:
- **Performance (e.g., response time/throughput)**: make enough requests to the target endpoint/operation, record P50/P95/P99 and the maximum, and judge whether targets are met. The sample must be large enough to avoid mean distortion.
- **Robustness (e.g., concurrency/long-running/large data volume)**: construct concurrent and batch data, verify no data races (guaranteed by transactions/locks), correct isolation, still accurate after long-term accumulation, and no abnormal resource growth (memory/connections).
- **Efficiency/business-benefit metrics**: first define the measurement definition and baseline, compare before and after go-live, and calculate the improvement. Without baseline data, use the XXX placeholder and give the collection method and calculation formula.
- **Security**: common items such as injection, privilege escalation, XSS/CSRF, and sensitive-information leakage.

### 4. Test Report Structure
Cover/overview → test environment (version, deployment method) → test scope and methods → itemized results (each with cases, steps, expected, actual, conclusion; tabular) → defects and fixes → non-functional metrics actuals and judgment → conclusion (whether targets are met / ready for go-live). Use the XXX placeholder for unknown information.

### 5. Defect Management
- Record defects: reproduction steps, expected vs. actual, severity, fix status.
- Regression verification: retest after fixing and run related smoke tests to prevent regressions.

## Handoff
- → devflow-deployment: a passing smoke test is a precondition for deployment release.
- → devflow-docs: test conclusions feed into the test report/acceptance document.
- Upstream dependencies: the implementations from backend-dev / frontend-dev / database and the PRD acceptance criteria.

## Key Pitfalls
- Testing only the happy path without unauthorized/invalid-input/illegal-transition cases → security and consistency holes slip through.
- Not verifying transaction rollback → inconsistent data under concurrency.
- Too few performance samples → distorted metrics; use enough iterations for P95/P99.
- Efficiency metrics without a baseline definition → improvement cannot be proven; define the measurement first.
- Fixing without regression → fixing one thing breaks another.

## Verification
- All smoke steps pass.
- Every quantitative PRD metric has measured data/calculation method and a clear conclusion.
- Core business paths, permissions, transactions, and audit trails are covered by tests; defects are closed.
