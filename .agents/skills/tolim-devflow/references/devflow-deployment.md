---
name: devflow-deployment
description: devflow methodology stage 12 — deployment and operations. Trigger when software needs to be deployed to a server, runtime environments configured, processes/containers hosted, builds released, or canary/rollback handled, or when the user says "deploy", "ship", "release", "build", "restart service", "operations", or "CI/CD". Outputs a standard deployment flow, environment and configuration management, process/container hosting, database change ordering, and troubleshooting. General methodology, not bound to a specific platform.
version: 1.0.0
---

# devflow Deployment and Operations

## Positioning
Releases development results stably to the runtime environment and maintains them continuously. The core deployment discipline is: **repeatable process, reproducible environment, reversible changes, diagnosable failures**. This skill provides a general deployment methodology; concrete platforms/commands are decided by the project's environment and recorded in the "Project Facts File".

## When to Use
- Code changes are done and need to go live
- First deployment or environment switch
- Troubleshooting "no change after deployment"/build errors
- Releases after schema or configuration changes

## Deliverables
Deployment process documentation, deployment scripts, runtime configuration, and a troubleshooting quick-reference.

## Execution Steps

### 1. Clarify the Deployment Mode (per project conventions)
First confirm and record how this project deploys:
- Where is the build done (local/CI/server)? How is release done (pull/push/upload/image)?
- What hosts the runtime (process managers like PM2/systemd, containers like Docker, Serverless, PaaS)?
- Environment facts: paths, ports, runtime versions, domains, dependent services.
> Example: one class of projects uses the mode "edit source locally without building → incremental FTP upload → install+build on the server → restart via process manager". Different projects differ; always align first, never blindly copy.

### 2. Standard Deployment Flow (common skeleton)
1. Prepare: confirm runtime versions, load environment variables/configuration.
2. Install dependencies (execute in the right environment; mind registry mirrors/network).
3. **Database changes** (if schema changed): generate types/clients first → then migrate/create tables — the order cannot be reversed (see the devflow-database change SOP).
4. Build artifacts.
5. Release/restart the service.
6. Verify: health checks + smoke tests (devflow-testing).

### 3. Environment and Configuration Management
- Keep environment variables/secrets separate from code — never hardcode, never commit to version control.
- Separate dev/staging/prod configuration, injected via environment variables or a configuration center.
- Pin runtime versions (e.g., Node/Python versions) to avoid "works locally, fails in production".

### 4. Key Red Lines (the most common deployment pitfalls)
- **Changing code and only restarting without rebuilding → changes do not take effect**. A restart only loads the old build artifacts; build first, then restart.
- **Use the right build command/flags**: use the project's prescribed build method, not memory (special environments may need specific flags or some toolchain disabled).
- **Schema change order**: generate/migrate first, then build and deploy; otherwise the new model fails type checks at build time.
- **Database migrations must include table creation**: generating types without creating tables → runtime "table does not exist".
- **Install dependencies in the target environment**: local environments may be unusual (e.g., external disks) and cause install failures; follow project conventions and run on the server/CI.

### 5. Process/Container Hosting
- Configure process management (process name, port, host, instance count, auto-restart, restart on memory cap) or container orchestration.
- Single instance vs. multiple instances: watch consistency when session/in-memory state is involved.

### 6. Rollback and Release Safety
- Every release is rollback-ready: keep the previous artifacts/images, back up before database changes.
- Breaking changes are stepwise and reversible; high-risk releases consider canary/blue-green.
- After release, check logs and health checks to confirm success.

### 7. Operations Troubleshooting
- Read logs (process-manager logs/container logs/application logs) to locate issues.
- Resource monitoring: CPU/memory/connections/port occupancy.
- Database troubleshooting with the project's available clients/scripts (note that some command-line tools do not echo query results; use an application-layer script instead).

## Handoff
- → devflow-testing: run smoke tests after deployment for release sign-off.
- Upstream dependencies: devflow-tech-stack (build/runtime conventions), devflow-database (change ordering).

## Key Pitfalls
- Restarting without building → changes do not take effect.
- Changing schema without migrating/generating first → build type errors or runtime "table does not exist".
- Hardcoded secrets/configuration committed to version control → leaks.
- No rollback plan → cannot recover quickly when a release goes wrong.
- Wrong build command/flags from memory → build failure.

## Verification
- Build produces artifacts successfully; service process/container is online.
- Visiting the target address shows the latest changes; health checks pass; smoke tests pass.
- Configuration and secrets are injected from the environment, not hardcoded; the rollback plan is ready.
