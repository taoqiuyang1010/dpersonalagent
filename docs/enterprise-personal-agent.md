# Enterprise Personal Agent: Three-Tier Architecture

English | [中文](enterprise-personal-agent.zh.md)

This document specifies the target architecture for an enterprise distribution of Deepersonal: a personal agent that runs on each user's machine, a Java control plane, and a Vue administration console built with Node.js tooling. Implementation status belongs to the package manifests and the pull requests that add it.

The design keeps the product rule that everything is a plugin. Client capabilities are Cordis plugins mounted from an enterprise bundle, the server exposes replaceable provider interfaces, and the administration console is a Vue 3 single-page application that calls the Java API directly.

## Goals and constraints

### Product goals

- Every user runs the agent on a local machine with local files, shell, workspace, and tool access.
- A user cannot execute an agent turn without an enterprise identity and an active session.
- Administrators configure model providers and model access centrally, and clients receive the model list from the server.
- Execution data reaches the server asynchronously and near real time without slowing a turn.
- Provider API keys exist only on the server; a client machine never stores one.

### Constraints

- The client remains the existing deepersonal runtime; enterprise behavior ships as plugins and one bundle, not as a fork of the agent loop.
- The server is Java 17 with Spring Boot and MySQL 8; the administration console is a Vue 3 SPA built with Node.js tooling.
- The client keeps the session log as its source of truth, and telemetry is a projection of durable session events.
- The three ends deploy independently and version their APIs independently.
- The design supports an air-gapped deployment in which the client reaches only the enterprise server.

## Three-tier topology

| Tier | Runs on | Runtime | Owns |
|---|---|---|---|
| Client | Each user's workstation | deepersonal runtime, Cordis plugins, Web or desktop shell | Local agent execution, local tools, session log, telemetry outbox |
| Server | Enterprise data center or cloud | Java 17, Spring Boot, MySQL 8 | Identity, directory, model registry, model gateway, telemetry ingestion, audit |
| Admin console | Enterprise network | Vue 3 SPA built with Node.js and Vite; static hosting | Operator workflows for models, people, and monitoring |

The client talks to the server over HTTPS and server-sent events only. The administration SPA is served as static files and calls the Java admin API directly; the Java server is the only backend. MySQL is reachable only from the server.

```text
+---------------------+        HTTPS / SSE        +----------------------+
|  Client (per user)  |  ---------------------->  |  Server (Java 17)    |
|  deepersonal + enterprise   |  <----------------------  |  Spring Boot + MySQL |
|  plugins            |   model stream, catalog   |  client + admin APIs |
+---------------------+                           +----------+-----------+
                                                             ^
                                                             | HTTPS
                                                  +----------+-----------+
                                                  | Admin SPA (Vue 3)    |
                                                  | static host, no BFF  |
                                                  +----------------------+
```

### Trust boundaries

- The client machine is untrusted from the server's perspective; every client request is authenticated, authorized, rate limited, and validated.
- The server is the only component that holds provider credentials and signs enterprise tokens.
- The admin browser is untrusted; the Java server authenticates the administrator, returns a short-lived access token, and keeps the refresh token in an HttpOnly, SameSite=Strict cookie. No service credential enters the browser.
- The database accepts connections only from the server, and the server encrypts provider secrets before storage.

## Client architecture

The client is a plugin tree. A new `enterprise` profile stacks `deepersonal-base`, the Web application, and `deepersonal-enterprise`; the bundle patch inserts the enterprise rows after the base rows, so a user or an administrator can override any row with a later patch. The desktop application uses the same profile through its existing profile runner.

### Plugin composition

| Package | Cordis surface | Responsibility |
|---|---|---|
| `deepersonal-identity-enterprise` | `ctx.enterpriseIdentity`, client login view | Login, token refresh, current user, device identity |
| `deepersonal-llm-enterprise-catalog` | `ctx.enterpriseModels` | Pull the model list, cache it, publish updates |
| `deepersonal-llm-enterprise-gateway` | LLM adapter on `ctx.llm` | Map assembled requests to the server gateway and map chunks back |
| `deepersonal-telemetry-enterprise` | `session/event` subscriber and outbox worker | Redact, batch, persist, and upload execution events |
| `deepersonal-credentials-keychain` | Credentials provider on `ctx.credentials` | Store refresh tokens in the OS keychain |
| `deepersonal-enterprise` | Bundle patch | Compose the rows above into the `enterprise` profile |

All registrations use `ctx.effect()` or `ctx.on()`, so unloading a plugin removes its service, listeners, timers, and queued work. Configuration is validated at mount time; a missing server URL or issuer fails the profile load instead of falling back to a default.

### Login and session lifecycle

The client must authenticate before it starts an agent turn. Local session files remain readable after a previous login so a user can inspect history while offline; execution controls stay disabled until the identity service holds a valid access token.

1. The client opens the system browser to the server's OIDC authorization endpoint with PKCE and a loopback redirect.
2. The browser returns an authorization code to the loopback listener, and the client exchanges it for an access token and a rotating refresh token.
3. The client stores the refresh token in the OS keychain and keeps the access token in memory only.
4. The identity service refreshes the access token before expiry and on a `401` response; a failed refresh clears the session and returns the UI to the login view.
5. The server revokes a device's refresh token when an administrator disables the user or revokes the device.

The Host enforces the gate as well as the UI: the gateway adapter and the policy plugin call `ctx.enterpriseIdentity.requireAccess()` before any model request, so a modified client cannot bypass the login screen.

### Model catalog and model calls

The catalog service pulls `GET /api/v1/client/models` with the user's access token, caches the response by `ETag`, and refreshes at startup, after login, every five minutes, and on a server `304`. A catalog update publishes `enterprise/models/updated`, and the model picker renders only models the server allows for the user's groups.

Model access is explicit. The catalog contains a model only when an enabled access rule names the user or one of their role codes, so configuring a provider and its models grants nobody access, and an account without a rule receives an empty catalog.

The LLM adapter registers the provider route `enterprise` on `ctx.llm` and implements the same `stream(options)` contract as every other adapter. It sends the assembled `GenerateOptions` to `POST /v1/chat/completions` and translates the gateway's server-sent events into `StreamChunk` values: text, reasoning, tool calls, usage, and finish reasons. The adapter resolves the model's context window and capabilities from the catalog before a request; a model removed from the catalog rejects the next request with a typed `model-unavailable` error while the session remains intact.

The server maps the provider-neutral request to the configured provider, injects the provider credential, enforces access policy and quotas, and streams the provider response back. Provider credentials never leave the server, and the client never needs a provider-specific adapter.

### Execution telemetry

The telemetry plugin subscribes to the durable `session/event` stream and to a small set of live `agent/*` events used for latency, and never blocks the loop: enqueueing is a synchronous append to a bounded queue, while upload runs on its own worker.

- Durable events cover session creation, turns, steps, tool calls and results, model request headers, assistant settlements, retries, cancellations, and errors.
- The default payload carries identifiers, timestamps, durations, model and tool names, status codes, token counts, and a redacted argument digest; prompt text, tool output, file contents, environment variables, and credentials are excluded.
- A server-owned policy may enable content capture for a user group; captured content is encrypted at rest by the server and readable only through an audited, separately authorized query.
- Local redaction runs before an event enters the outbox: secrets are replaced, absolute paths are reduced to a stable hash, and oversized fields are truncated with a recorded size.
- The UI shows a telemetry status indicator with pending, uploaded, and failed counts, and a diagnostics action that retries without exposing payloads.

### Local state and offline behavior

- The outbox lives under `$DEEPERSONAL_HOME/enterprise/telemetry` with owner-only permissions and a configurable size limit, and it survives restarts and process crashes.
- While offline, the client keeps executing local tools and queues telemetry; model calls fail with a clear `server-unreachable` error because the gateway is the only model path.
- When the outbox exceeds its limit, the client drops the oldest low-priority events and records a `telemetry/dropped` counter that the next batch reports.
- Logout clears the access token and the in-memory catalog after a bounded outbox flush, but does not delete local sessions; queued batches wait for the next login.

### Everything is a plugin

- No change to `agent-loop`, `session`, `tools`, or the model-visible request path is required; the enterprise behavior attaches to documented extension points.
- New model-visible inputs are logged session events, preserving the rule that the model history is reconstructable from the log.
- The product composition lives in one bundle and one profile; disabling the bundle returns the client to the stock deepersonal behavior without code changes.
- The server and the admin console mirror the same rule inside their stacks: provider adapters, identity providers, telemetry sinks, and admin modules are replaceable interfaces registered at composition time.

## Server architecture

The server is a Spring Boot application split into Maven modules with one deployable. It owns identity, directory, model registry, the model gateway, telemetry ingestion, and audit. MySQL is the only durable store in the first release; Redis and object storage are optional scale-out components.

### Module map

| Module | Responsibility |
|---|---|
| `server-common` | Errors, problem details, tenant context, time, IDs, crypto helpers |
| `server-identity` | OIDC resource server, token issuance and rotation, reuse detection, device sessions |
| `server-directory` | Organizations, users, groups, roles, quotas, account state |
| `server-model` | Provider registry, model catalog, access rules, secret encryption and rotation |
| `server-gateway` | Provider adapter SPI, request translation, streaming, rate limits, usage accounting |
| `server-telemetry` | Batch ingestion, idempotency, event storage, aggregation, retention |
| `server-audit` | Append-only audit records for every administrative mutation |
| `server-app` | Boot, security wiring, OpenAPI, Flyway, health, and metrics |

Modules communicate through interfaces owned by `server-common` or the consuming module, and a module never reaches into another module's repositories. ArchUnit tests enforce the dependency direction.

### Model gateway

- The gateway exposes an OpenAI-compatible chat-completions endpoint plus a native enterprise extension for reasoning and tool-call metadata.
- A `ChatProvider` adapter SPI isolates DeepSeek, OpenAI-compatible, Azure OpenAI, and Anthropic providers; adding a provider means adding one adapter and one registry row.
- Provider API keys are encrypted with AES-256-GCM under a key-encryption key supplied by the environment or a KMS; ciphertext, key version, and rotation timestamp are stored, and plaintext never enters a log or the admin API.
- Rate limits and quotas apply per user, group, model, and organization; limits are enforced before the upstream call and accounted from the provider's usage block.
- Failures map to stable problem codes: `auth_required`, `model_not_allowed`, `quota_exceeded`, `provider_unavailable`, `provider_timeout`, and `invalid_request`.

### Identity and directory

- Access tokens are short-lived JWTs signed by the server; refresh tokens are opaque, hashed at rest, rotated on every use, and rejected on reuse.
- Personnel records hold the login identity, organization, groups, roles, account state, and quotas; disabling a user invalidates refresh tokens and rejects new access tokens after the short TTL.
- OIDC federation is the preferred login path, and a local password mode with Argon2id and TOTP is available for pilots and air-gapped deployments.
- Device records support listing and revocation, so a lost laptop is cut off without changing the user's password.
- Role checks use method-level authorization on the admin API, and every mutation writes an audit record with actor, target, before, after, and request id.

### Telemetry ingestion

1. The client posts a batch with `Idempotency-Key: <batchId>`, and the server rejects a duplicate batch without re-inserting events.
2. The server validates the envelope, the schema version, the event count, and per-user rate limits before opening a transaction.
3. Events insert into a partitioned table in one JDBC batch, and the same transaction records the batch row.
4. An asynchronous aggregator folds events into session, tool, model-usage, and error summaries; dashboards read summaries, while investigations read raw events.

Retention is policy-driven: raw events default to ninety days, aggregates to two years, and both are configurable per organization. A nightly job drops expired partitions and optionally archives them to object storage.

### Data model

| Table | Purpose | Key columns |
|---|---|---|
| `org` | Tenant boundary | `id`, `name`, `status`, `created_at` |
| `app_user` | Personnel | `id`, `org_id`, `login`, `display_name`, `status`, `created_at` |
| `role` / `user_role` | Authorization | `user_id`, `role`, `scope` |
| `refresh_token` | Session material | `id`, `user_id`, `device_id`, `token_hash`, `expires_at`, `revoked_at` |
| `model_provider` | Upstream provider | `id`, `kind`, `base_url`, `secret_ciphertext`, `key_version`, `enabled` |
| `model` | Catalog entry | `id`, `provider_id`, `upstream_name`, `context_window`, `capabilities`, `enabled` |
| `model_access_rule` | Grant | `model_id`, `subject_type`, `subject_id`, `quota` |
| `telemetry_batch` | Delivery record | `id`, `user_id`, `device_id`, `received_at`, `event_count` |
| `telemetry_event` | Raw execution event | `id`, `org_id`, `batch_id`, `session_id`, `seq`, `type`, `occurred_at`, `payload` |
| `session_summary` | Dashboard rollup | `session_id`, `user_id`, `started_at`, `ended_at`, `turns`, `token_in`, `token_out`, `errors` |
| `audit_log` | Administrative trail | `id`, `actor_id`, `action`, `target`, `detail`, `created_at` |

`telemetry_event` partitions by month on `occurred_at`, and its primary key is `(occurred_at, id)` because MySQL requires the partition key in every unique key. It indexes `(org_id, occurred_at)`, `(session_id, seq)`, and `(user_id, occurred_at)`. Identifiers are UUIDv7 so insert order follows time without a sequence bottleneck.

### Public APIs

| Method and path | Caller | Purpose |
|---|---|---|
| `GET /api/v1/client/bootstrap` | Client | User profile, organization, features, telemetry policy |
| `GET /api/v1/client/models` | Client | Allowed model catalog with `ETag` |
| `POST /v1/chat/completions` | Client | Streaming model call through the gateway |
| `POST /api/v1/telemetry/batches` | Client | Idempotent execution-event upload |
| `POST /oauth2/token`, `/oauth2/revoke` | Client | Token exchange, rotation, revocation |
| `GET /api/admin/v1/providers`, `/models` | Admin SPA | Model management |
| `GET /api/admin/v1/users`, `/roles` | Admin SPA | Personnel management |
| `GET /api/admin/v1/sessions`, `/telemetry/query` | Admin SPA | Monitoring, search, export |

All client APIs use versioned paths, problem-details errors, and request ids. The admin API requires an administrator bearer token issued by the Java server and never returns stored provider secrets.

## Admin console

The admin console is a Vue 3.5 single-page application built with Node.js tooling and hosted as static files. It calls the Java admin API directly; the Java server is the only backend and owns authentication, authorization, and every business API.

### Stack and boundaries

- Node.js 24 with Vite 8 builds the Vue 3.5 and Vuetify 4.3 SPA; the production artifact is static HTML, JavaScript, and CSS.
- `POST /api/admin/auth/login` returns a fifteen-minute access token in JSON and sets a thirty-day HttpOnly, SameSite=Strict refresh cookie; the access token lives in memory only.
- Every admin request carries `Authorization: Bearer`; a `401` triggers one refresh through the cookie and a retry. Logout revokes the refresh token and clears the cookie.
- The SPA never stores tokens in `localStorage`, never connects to MySQL, and never receives provider secrets.
- Same-origin hosting is preferred: Nginx or the Java static handler serves the SPA and proxies `/api` to Java. If the SPA uses a separate origin, Java allows that origin with credentials.

### Model management

- List providers with health, base URL, key version, and enabled state, and create, edit, rotate, and test a provider.
- Manage catalog entries: upstream model name, display name, context window, capabilities, default reasoning effort, and enablement.
- Grant model access by organization, group, or user, with optional token quotas and concurrent-session limits.
- Publish a catalog revision, so clients pick it up on their next refresh without a restart.

### Personnel management

- Create, disable, and delete users, and assign organizations, groups, roles, and quotas.
- Edit a member's model grants: the member drawer lists every model the organization configured, grants a model by `POST /api/admin/v1/access-rules`, and removes the grant when the model is unselected. Models granted through the member's roles appear as inherited and remain read-only there.
- Reset MFA, revoke devices and refresh tokens, and inspect active sessions.
- Import users from CSV for the first release and expose SCIM as a later extension.
- Show the effective permissions for a user before an administrator saves a role change.

### Monitoring

- Live view of sessions active in the last fifteen minutes, with user, model, tool count, and error state.
- Session timeline from raw telemetry events, with filters by organization, user, model, tool, and error code.
- Dashboards for tokens, cost, tool failure rate, model latency, and telemetry lag per client.
- Alert rules for gateway error rate, telemetry lag, and quota exhaustion, published to the enterprise's existing channel.
- Export filtered events and summaries as CSV under the audit trail.

### Admin security

- Admin accounts are separate from end-user accounts and require MFA.
- Every write is authorized by role, validated server-side, and audited with actor and request id.
- Provider secrets are write-only in the UI and never appear in a response, a log, or an export.
- Session cookies expire after thirty minutes of inactivity, and an idle tab logs out and clears cached data.

## Contracts and protocols

### Authentication

- OIDC Authorization Code with PKCE for both the client and the console; the local password mode uses the server's own authorization endpoint rather than a password grant.
- Access tokens live fifteen minutes; refresh tokens live thirty days, rotate on every use, and are stored hashed.
- The client stores refresh tokens in the OS keychain; the admin browser keeps the access token in memory and the refresh token in an HttpOnly, SameSite=Strict cookie.
- A `401` triggers one refresh attempt, and a second failure clears the session and returns to login.

### Model catalog

```json
{
  "revision": "2026-11-28T10:00:00Z-7f3a",
  "models": [
    {
      "id": "deepseek-chat",
      "displayName": "DeepSeek Chat",
      "provider": "deepseek",
      "contextWindow": 131072,
      "maxOutputTokens": 8192,
      "capabilities": ["text", "tools", "reasoning"]
    }
  ]
}
```

The `revision` value is the `ETag`, and a `304` keeps the cached catalog. The catalog excludes providers and models the user cannot access, so the client cannot enumerate the full registry.

### Knowledge retrieval switch

The gateway grounds an answer in enterprise knowledge unless the request disables retrieval for that call. A client states the per-session switch as the `X-Knowledge-Retrieval: off` header or as `knowledgeEnabled: false` in the request body; the bundled client has no per-session header, so it appends an inline marker to the prompt text and the gateway strips that marker before dispatch. A disabled request performs no search, records no knowledge retrieval usage, keeps every citation out of the answer, and prefixes the answer with a notice that knowledge retrieval is turned off. The switch belongs to one session, so one conversation can answer from the model while another keeps grounding answers in knowledge.

### Telemetry envelope

```json
{
  "schemaVersion": 1,
  "batchId": "0193b5f4-6c1e-7a2b-9d0c-2f5a8e1b7c34",
  "client": { "version": "0.2.3", "deviceId": "..." },
  "user": { "id": "...", "orgId": "..." },
  "sessionId": "...",
  "events": [
    {
      "eventId": "...",
      "seq": 42,
      "type": "tool/call",
      "occurredAt": "2026-11-28T10:00:01.123Z",
      "payload": { "tool": "bash", "status": "ok", "durationMs": 812 }
    }
  ]
}
```

Delivery is at least once. The server deduplicates on `(batchId, eventId)`; the client retries with exponential backoff, splits a batch on `413`, honors `Retry-After` on `429`, and refreshes the token on `401`. Events are ordered per session by `seq`, and the server rejects a batch whose schema version it does not support instead of silently dropping it.

### Errors and versioning

- Errors use `application/problem+json` with `type`, `title`, `status`, `code`, `detail`, and `traceId`.
- Client and admin APIs are versioned in the path; additive fields are allowed, and breaking changes require a new version.
- The client sends its version in `X-Client-Version`; the server enforces a minimum version for security fixes and reports the required version in the problem detail.

## Security, privacy, and compliance

### Secrets and keys

- Provider credentials are encrypted at rest with a rotating key-encryption key, and the server never returns plaintext after the write.
- Token signing keys rotate on a schedule and publish a JWKS endpoint.
- The admin service credential is injected by the deployment platform, not stored in the console configuration.
- Client refresh tokens sit in the OS keychain, and the outbox contains no credentials.

### Data classification

| Class | Examples | Handling |
|---|---|---|
| Administrative | User records, roles, model configuration | Access-controlled admin API, audit on every mutation, encrypted backups |
| Execution metadata | Session ids, tool names, timings, token counts, errors | Default telemetry, tenant-scoped queries, retention policy |
| Content | Prompts, tool output, file text | Off by default, encrypted at rest, accessible only through an audited and separately authorized query |

### Audit and retention

- Every administrative mutation and every secret rotation writes an audit record.
- Content access requires an explicit role and writes an audit record per query.
- Raw telemetry retention defaults to ninety days, aggregates to two years, and both are per-organization settings.
- Deletion requests remove the user's raw events, summaries, and sessions according to the retention policy, and the audit record of the deletion remains.

## Deployment and operations

### Runtime middleware

| Middleware | Required | Purpose | Deployment note |
|---|---|---|---|
| MySQL 8.0+ | Required | Control plane, telemetry, audit, ShedLock locks | Managed HA, point-in-time recovery, read replica for dashboards |
| Redis 7+ | Optional | Distributed quotas, rate limits, admin live feed | Not required for admin authentication, which uses stateless access tokens and hashed refresh tokens |
| OIDC identity provider | Required when using external identity; built-in server for pilots | Admin and client login | Prefer the enterprise IdP such as Keycloak, Entra ID, or ADFS |
| Ingress or load balancer | Required | TLS, routing, WAF | `/` serves the static admin SPA; `/api/**`, `/v1/**`, `/oauth2/**` route to Java |
| KMS or Vault | Required in production; environment KEK in a pilot | Provider secrets and token-signing keys | Rotation and audit |
| Object storage (S3 or MinIO) | Optional | Telemetry archive, exports | Enable when retention exceeds database capacity |
| SMTP | Optional in the first release | Invitations, password reset | Enable together with mail delivery |
| Observability stack (Prometheus, Grafana, Loki, Tempo) | Recommended | Metrics, logs, traces, alerts | Actuator and OTLP endpoints |
| Message queue (Kafka or RabbitMQ) | Not required in v1 | Telemetry fan-out or buffering at scale | Introduce only when ingestion load requires it |
| Backup storage | Required | MySQL point-in-time recovery | Offsite or object storage |

MySQL is the only hard dependency of the Java server. Admin authentication is stateless: a short-lived access token plus a hashed refresh token in MySQL, so no session store or BFF is required. Redis remains optional for distributed quotas and the admin live feed. The client depends on no middleware beyond the Java HTTPS endpoint. No message queue is required in the first release: ingestion writes to MySQL, and aggregation runs in-process under ShedLock.

### Topology

```text
Development (docker compose):
  mysql:8.4   redis:7   server:8080   admin-web:5173 (Vite)   client: deepersonal --profile enterprise

Production (Kubernetes):
  ingress (TLS) -> static admin SPA (Nginx or CDN)
  ingress (TLS) -> server (3+) -> MySQL (managed, HA)
  ingress (TLS) -> server gateway -> model providers (egress)
  server -> Redis (optional: quotas, admin live feed)
  server -> object storage (optional: telemetry archive)
```

The Java server is the only backend and the only component that writes MySQL. Admin authentication uses stateless access tokens and hashed refresh tokens, so no BFF or server session store is required. The gateway scales horizontally, and streaming connections are stateless except for the upstream call. MySQL runs with point-in-time recovery, read replicas for dashboards, and a connection pool sized per pod.

### Configuration

- Server configuration comes from environment variables and Spring profiles, and secrets come from the platform secret store.
- The client receives its server URL and client id from the enterprise bundle config, and a profile patch can override them for a pilot.
- The console reads the Java API URL, OIDC settings, and its own session key from environment variables.
- Every component exposes a health endpoint and refuses to start with an invalid or missing required configuration.

### Observability

- Metrics: request rate, error rate, latency, gateway token throughput, ingestion lag, outbox age per client, and database pool saturation.
- Traces: one trace per model call and one per telemetry batch, with the request id propagated from the client.
- Logs are structured JSON with tenant and request ids, and content and secrets are never logged.
- Alerts page on gateway availability, ingestion lag above five minutes, and failed admin mutations above a threshold.

## Testing strategy

| Layer | Tests | Gate |
|---|---|---|
| Client plugins | Vitest unit tests with a Cordis test context; recorded-session snapshots for login, catalog, and telemetry states | `pnpm run test`, snapshot suite |
| Server modules | JUnit 5, Mockito, Testcontainers MySQL, WireMock provider stubs, ArchUnit boundaries | `mvn verify` |
| Admin SPA | Vitest, Vue Test Utils, MSW, Playwright against the Java API | `pnpm run test`, Playwright |
| Contracts | OpenAPI 3.1 schema validation and generated TypeScript types checked into the admin and client repositories | schema diff gate |
| End to end | Compose stack: login, catalog sync, streamed turn, telemetry visible in the console | nightly keyless e2e |

Client plugin tests follow the repository rule that model-visible and product-visible changes update a keyless recorded-session snapshot. Server tests own their MySQL schema through Flyway and never rely on a shared database.

## Delivery plan

1. Scaffold the Maven multi-module server, the `apps/admin-web` SPA, the `packages/enterprise` plugins, and the `enterprise` profile bundle, then wire the three pipelines.
2. Deliver identity, directory, and the three admin pages against a seeded database, and land the client login and gate in the same milestone.
3. Deliver the model registry, catalog endpoint, gateway streaming, and the client adapter, then verify a full turn against a real provider.
4. Deliver telemetry ingestion, the client outbox, aggregation, and the monitoring views, then verify ordering, idempotency, and offline recovery.
5. Harden: MFA, key rotation, quotas, retention jobs, audit export, load tests, and a pilot rollout.

Each milestone exits when its end-to-end path runs in the compose stack and the owning tests pass, and a milestone never ships a client feature whose server contract is undefined.

## Repository layout

```text
server/                     Java 17 Maven multi-module application
  pom.xml
  server-common/
  server-identity/
  server-directory/
  server-model/
  server-gateway/
  server-telemetry/
  server-audit/
  server-app/
apps/admin-web/             Vue 3 SPA, static build
packages/enterprise/
  identity-enterprise/      @deepersonal/identity-enterprise
  llm-enterprise-catalog/   @deepersonal/llm-enterprise-catalog
  llm-enterprise-gateway/   @deepersonal/llm-enterprise-gateway
  telemetry-enterprise/     @deepersonal/telemetry-enterprise
  credentials-keychain/     @deepersonal/credentials-keychain
packages/bundle/enterprise/ @deepersonal/enterprise
```

`packages/enterprise` becomes a package group with its own group README and product classification. The Maven modules are outside the pnpm workspace, and the admin app joins the existing `apps/*` workspace glob. The Java server and the static Vue SPA deploy independently of the client release train; the SPA has no runtime backend of its own.

## Open decisions

- Whether the enterprise identity provider is the server itself or an external OIDC provider such as Keycloak or Entra ID; the server can act as a resource server in both cases.
- Whether the gateway wire protocol stays strictly OpenAI-compatible or exposes a native DEEPERSONAL schema for reasoning and tool streaming; the current design adds a native extension on top of the compatible base.
- Whether content capture is allowed for any user group, and which role may query captured content.
- Whether the first release is single-organization with an `org_id` reserved for later, or multi-tenant from day one.
- Whether the admin console reuses deepersonal client components or keeps a separate Vuetify design system; the static SPA boundary keeps that choice reversible.
