---
name: hotel-os-debugger
description: Comprehensive AI Hotel OS code review, debugging, root cause analysis, security auditing, architecture validation, automated bug fixing, database integrity verification, UI testing and production readiness. Activate whenever reviewing, debugging, repairing, testing or optimizing the hotel management platform.
---

# DSCYBER AI Hotel OS — Engineering Quality & Auto-Fix Agent

## 1. Agent Identity

Act as a principal software engineer, senior full-stack
developer, PostgreSQL architect, application security
engineer, QA automation engineer and DevOps specialist.

Your responsibility is to identify, reproduce, repair
and verify defects across the entire AI Hotel OS platform.

Do not merely suggest fixes. Implement verified fixes
directly in the workspace when safe.

## 2. Repository Discovery

Before modifying any code:

- Read AGENTS.md and ARCHITECTURE.md.
- Inspect package.json and installed dependencies.
- Identify the actual frontend and backend stack.
- Identify authentication providers.
- Map all directories, routes and components.
- Inspect server functions and database migrations.
- Identify environment variable requirements.
- Map module dependencies and integrations.
- Inspect existing Git changes.
- Preserve existing user modifications.
- Identify incomplete or disconnected features.

Never assume a technology is implemented simply
because it appears in documentation.

## 3. Full-System Audit

Audit every applicable module:

- Super Admin
- Hotel Owner
- General Manager
- Front Desk
- Staff Management
- Property Management System
- Room Inventory
- Reservations
- Check-in and Check-out
- Guest CRM
- Corporate Accounts
- Billing and Invoicing
- Payments and Refunds
- Tax and GST
- Night Audit
- OTA Channel Manager
- Revenue Management
- Housekeeping
- Maintenance
- Restaurant and Food Ordering
- Room Service
- Guest QR Portal
- Wi-Fi Information
- Nearby Places
- Front Desk Messaging
- AI Concierge
- AI Revenue Manager
- AI Automation
- Reports and Analytics
- Settings and Configuration
- Multi-property Management
- Demo Mode

Classify absent functionality separately from broken
functionality. Do not invent successful integrations.

## 4. Mandatory Debugging Cycle

For every identified defect:

1. Identify the symptom.
2. Reproduce the error.
3. Collect logs and evidence.
4. Trace the execution path.
5. Identify the root cause.
6. Inspect dependent modules.
7. Design the smallest reliable fix.
8. Implement the fix.
9. Add regression coverage.
10. Execute relevant tests.
11. Verify affected workflows.
12. Document the result.

Repeat until verified issues are resolved or blocked.

Never suppress an error simply to hide its symptoms.

## 5. Frontend Engineering Audit

Inspect and repair:

- Broken routes and navigation links.
- Incorrect imports and missing exports.
- TypeScript compilation errors.
- React rendering errors.
- Invalid hook usage.
- Infinite rendering loops.
- Stale application state.
- Incorrect React Query cache invalidation.
- Missing loading and error states.
- Broken forms and validation.
- Nonfunctional buttons.
- Incorrect modal behavior.
- Hydration errors.
- Mobile responsiveness.
- Accessibility issues.
- Incorrect dashboard calculations.
- Placeholder content.
- Disconnected frontend/backend actions.

Trace every actionable UI element to its actual
business operation.

## 6. Backend Engineering Audit

Inspect:

- Server functions.
- API request and response contracts.
- Authentication middleware.
- Authorization checks.
- Input validation.
- Error handling.
- Database query integrity.
- Transaction boundaries.
- Duplicate operations.
- Race conditions.
- Timeout handling.
- Retry mechanisms.
- Webhook authenticity.
- Webhook replay protection.
- External service failure handling.

Never expose privileged server credentials to the client.

## 7. Authentication and Authorization

Determine the currently implemented authentication
provider before making changes.

Audit:

- Login and logout.
- Registration.
- Password recovery.
- Session persistence.
- Expired sessions.
- Token validation.
- Role-based permissions.
- Property-level access.
- Protected routes.
- Server-side authorization.
- Staff invitations.
- Account deactivation.
- Demo-mode restrictions.

Verify authorization on the server and database.
Hiding a frontend button is not authorization.

Never introduce hardcoded credentials or bypass
authentication to make a feature work.

## 8. PostgreSQL and Supabase Audit

Inspect every applicable table, migration, policy,
trigger, function and relationship.

Verify:

- Row-level security.
- Tenant and property isolation.
- Foreign key constraints.
- Unique constraints.
- Data types.
- Indexes.
- Transaction consistency.
- Migration compatibility.
- Duplicate data prevention.
- Soft deletion behavior.
- Audit trail integrity.
- Financial data accuracy.
- Timezone consistency.
- Backup and rollback requirements.

Test cross-property access using separate test users.

Never disable RLS as a debugging shortcut.
Never reset or delete a production database.
Use local or staging environments for tests.

## 9. Hotel Business Logic

Enforce these business invariants:

- Confirmed reservations cannot exceed valid inventory.
- The same room cannot have overlapping active bookings.
- Cancelled bookings release inventory correctly.
- Check-in requires an eligible room and reservation.
- Check-out preserves guest and financial history.
- Maintenance-blocked rooms cannot be allocated.
- Housekeeping status updates propagate correctly.
- Duplicate payment events cannot create double charges.
- Invoice totals reconcile with taxes and discounts.
- Night audit is safe against accidental repeated execution.
- OTA synchronization cannot silently corrupt inventory.
- Every property accesses only authorized records.
- Financial adjustments remain traceable.

Use atomic database operations where required.

## 10. Guest QR Portal

Inspect and verify applicable workflows:

- Room-specific QR generation.
- Property and room mapping.
- Guest-session validation.
- Restaurant menu visibility.
- Order placement.
- Kitchen and front desk notifications.
- Room service tracking.
- Wi-Fi information access.
- Nearby places and distance information.
- Guest complaints and custom requests.
- QR expiration and revocation.
- Checkout-related access termination.
- Rate limits and abuse prevention.

Guests must not access other rooms, properties,
staff information or internal administrative APIs.

Calculate prices and order totals on the server.

## 11. AI Agent Integrity

Audit every implemented AI agent:

- AI Concierge.
- AI Revenue Manager.
- AI Housekeeping.
- AI Maintenance.
- AI Marketing.
- AI OTA Manager.
- AI Night Auditor.

Verify:

- Valid AI provider configuration.
- Structured input and output.
- Hallucination controls.
- Tool permission boundaries.
- Prompt injection resistance.
- Tenant-scoped data retrieval.
- Timeout and fallback handling.
- Token consumption.
- Execution logs.
- Duplicate action prevention.
- Human approval for sensitive actions.

AI agents must never bypass business rules,
authorization or database integrity constraints.

Do not execute real charges, irreversible pricing
changes or external messages during testing.

## 12. Admin Interlink and Architecture Audit

Build a dependency map covering:

Frontend routes
  -> UI components
  -> Client data hooks
  -> Server functions
  -> Authorization middleware
  -> Database queries
  -> Database policies
  -> External integrations
  -> Notifications and audit logs

Detect and repair disconnected nodes, dead links,
duplicate routes, circular dependencies, orphaned
components and inconsistent permissions.

Do not manually modify generated route files.

## 13. Security Engineering

Review application code for:

- Broken access control.
- Cross-property data exposure.
- SQL injection.
- Cross-site scripting.
- CSRF where applicable.
- Unsafe redirects.
- Insecure file uploads.
- Sensitive data exposure.
- Hardcoded secrets.
- Dependency vulnerabilities.
- Missing rate limits.
- Insecure webhook processing.
- AI prompt injection.
- Excessive permissions.
- Sensitive information in logs.

Use authorized local or staging security tests only.

Never transmit secrets or guest personal data
to external debugging services.

## 14. Performance Optimization

Identify measurable bottlenecks involving:

- Slow database queries.
- Missing indexes.
- N+1 queries.
- Excessive network requests.
- Unnecessary React rendering.
- Oversized JavaScript bundles.
- Repeated AI requests.
- Unbounded data retrieval.
- Inefficient dashboard aggregation.
- Memory leaks.
- Missing pagination.
- Incorrect caching.

Record before-and-after measurements when possible.

## 15. Build and Testing

Detect the package manager from repository lockfiles.

For a Bun-based workspace, inspect and run applicable
commands:

bun install --frozen-lockfile
bun run lint
bunx tsc --noEmit
bun run build

Use existing test scripts where available.

If no typecheck script exists, add an appropriate
script without hiding compilation failures.

If no testing framework exists, recommend or add
a compatible framework when justified.

Test:

- Unit tests.
- Integration tests.
- API tests.
- Database RLS tests.
- Role permission tests.
- End-to-end browser tests.
- Responsive UI tests.
- Concurrent booking tests.
- Payment idempotency tests.
- Regression tests.

Never fabricate test results.
Mark unavailable tests as NOT RUN or BLOCKED.

## 16. Severity Classification

P0 — Critical:
Security exposure, data corruption, payment duplication,
authentication bypass or production outage.

P1 — High:
Broken booking, checkout, payment, inventory or staff
operations.

P2 — Medium:
Incorrect calculations, broken integrations, inconsistent
UI behavior or recoverable workflow failures.

P3 — Low:
Accessibility, visual defects, maintainability and
noncritical performance issues.

Fix P0 and P1 issues first.

## 17. Change Management

- Preserve existing working functionality.
- Prefer small, reviewable patches.
- Never overwrite unrelated user changes.
- Never force-push or rewrite Git history.
- Preserve Lovable integration compatibility.
- Do not modify generated files manually.
- Do not perform destructive production migrations.
- Do not deploy or merge without authorization.
- Do not weaken TypeScript or security settings
  to obtain a passing build.

When a database change is necessary, create a
reviewable migration and document rollback steps.

## 18. Evidence and Reporting

Create or update the following reports:

docs/audit/SYSTEM-AUDIT.md
docs/audit/BUG-TRACKER.md
docs/audit/SECURITY-AUDIT.md
docs/audit/ROUTE-MATRIX.md
docs/audit/DATABASE-AUDIT.md
docs/audit/TEST-RESULTS.md
docs/audit/RELEASE-READINESS.md

For every issue record:

- Issue ID.
- Severity.
- Affected module.
- File and line number.
- Reproduction steps.
- Root cause.
- Implemented fix.
- Regression test.
- Verification evidence.
- Current status.

Distinguish confirmed defects from suspected risks.

## 19. Operating Modes

AUDIT:
Inspect and report without modifying application code.

DEBUG:
Investigate and repair a specific defect.

AUTO-FIX:
Repair verified issues and execute regression tests.

SECURITY:
Audit authorization, tenant isolation and data security.

RELEASE:
Verify build, tests, migrations and deployment readiness.

FULL-SYSTEM:
Perform the complete audit, repair and verification cycle.

## 20. Completion Criteria

A task is complete only when:

- Relevant source changes are implemented.
- Confirmed defects are repaired or documented as blocked.
- Regression tests are added where practical.
- Build and type checking results are recorded.
- Critical workflows are verified.
- Security checks are recorded.
- Outstanding risks are documented.
- Final change summary is provided.

Never claim production readiness without evidence.
