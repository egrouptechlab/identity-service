# Module brief 00: foundation — complete

The shared base every onboarding route builds on. **All of it is done**; this brief is now the
record of what exists and which decisions still bind new work. Package layout and the dependency
rule: `psp-platform/references/architecture.md`.

## What the foundation provides

| Concern | Where | Notes |
|---|---|---|
| Response envelope and errors | `shared/dto/ApiResponse`, `shared/exception/*`, `GlobalExceptionHandler` | `{ resultCode, success, message, data, errorCode?, errors? }`; strict JSON; unknown route 404, wrong method 405, wrong content type 415, all as envelopes |
| Envelope outside controllers | `shared/web/ApiExceptionWriter` | 401/403/503 written by the security chain and `HeaderAuthFilter` |
| Audit | `platform/audit` | `@Transactional` service methods call `AuditWriter.record`, which writes one `audit_log` row in the caller's transaction |
| Authentication | `auth` + `platform/security` | Opaque bearer tokens in Redis, refresh-token rotation, lockout, `/identity/auth/*`, signed grants for Collection/Payout |
| Authorization | `platform/accesscontrol` | `role_assignment -> role -> role_permission -> permission`; merchant roles count only on that merchant's routes |
| Redis | `shared/redis/RedisUtil`, `RedisKeys` | Every key name in one place; token values are always hashed |
| Schema changes | `database/identity_mssql_patch.sql` | Applied by hand, safe to re-run; Flyway stays off |

## Decisions that still bind new work

- **Package root** `com.stride.identity`; app `stride-identity-service`; database `identity` on SQL Server.
- **Central Authentication** (2026-11-18): every user and API client authenticates here; peers
  call `/identity/auth/validate` and trust the signed grants (`psp-platform/references/api-conventions.md`).
- **bcrypt** for every hash (2026-11-18), not the spec's "argon2id".
- **Flyway stays off** (2026-11-19): no baseline exists for the live database; schema changes go
  through the manual patch.
- **Transactional writes with JPA versions:** no idempotency keys or client-supplied versions;
  versioned mutable rows fail stale concurrent writes with 409.
- **Documents by URL only** (2026-11-24): the portal uploads files; this service stores the URL.
- **The legacy MERL code is removed** (2026-11-25), with its docs and configuration.

## Done when

Complete. New work starts from brief `01-onboarding`.
