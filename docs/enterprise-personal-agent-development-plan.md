# Enterprise Personal Agent: Three-End Development Plan

English | [中文](enterprise-personal-agent-development-plan.zh.md)

This plan turns [the three-tier design](enterprise-personal-agent.md) into an executable development plan for the client, the Java server, and the Vue 3 administration console. It fixes the build tools, core dependencies, project layout, coding conventions, test gates, and milestone split; exact versions are pinned by the Maven BOM and the pnpm lockfile, and the baselines below mark the upgrade boundary.

Vue 3 and Vuetify apply to the administration console only. The DEEPERSONAL client remains the shipped React-based Web and desktop client, and enterprise screens there are DEEPERSONAL client plugins; replacing that UI with Vue would be a product rewrite outside this plan. The server stays Java 17 with Spring Boot, Maven, MyBatis, and MySQL 8.

## Three-end stack

| End | Language and runtime | Build | UI and framework |
|---|---|---|---|
| Client | TypeScript on Node 24 | pnpm, tsdown, Cordis plugins | DEEPERSONAL Web client (React) plus enterprise client plugins |
| Server | Java 17, Spring Boot 4.2 | Maven Wrapper 3.9, multi-module | Spring MVC, SSE, MyBatis, MySQL 8 |
| Admin console | TypeScript on Node 24 | pnpm, Vite 8 | Vue 3.5, Vuetify 4.3, Java API |

The client and the admin console share one pnpm workspace but never share a UI stack: the client composes Cordis plugins into a deepersonal profile, while the admin console composes Vue plugins, Pinia stores, and router modules into a Vite application.

## Client development

### Plugin packages

| Package | Configuration | Tests |
|---|---|---|
| `deepersonal-identity-enterprise` | `serverUrl`, `issuer`, `clientId`, `redirectPort` | Mocked OIDC discovery, login state, refresh failure |
| `deepersonal-llm-enterprise-catalog` | `refreshSeconds`, `etagStore` | Cache hit, `304`, removed model |
| `deepersonal-llm-enterprise-gateway` | `serverUrl`, `requestTimeoutMs` | SSE chunk mapping, cancellation, usage |
| `deepersonal-telemetry-enterprise` | `batchSize`, `flushIntervalMs`, `outboxLimitBytes`, `captureContent` | Redaction, outbox recovery, retry and split |
| `deepersonal-credentials-keychain` | `serviceName` | OS keychain round trip per platform |
| `deepersonal-enterprise` | Profile rows | Profile load, row override, unload |

Each package declares `@deepersonal/cordis` as a peer dependency, registers services with `ctx.effect()`, and exposes validated configuration at mount time. The bundle package carries no behavior of its own; it only composes the rows.

### Dependencies

| Package | Baseline | Purpose |
|---|---|---|
| `@deepersonal/cordis` | Repository workspace | Plugin context, services, effects |
| `openid-client` | 6.9.1 | OIDC discovery, PKCE, token refresh |
| `@napi-rs/keyring` | 2.1.2 | Native OS credential store |
| `eventsource-parser` | 4.1.3 | Server-sent event parsing |
| `uuid` | 14.0.3 | UUIDv7 identifiers for telemetry batches |
| `zod` | 4.6.x | Wire validation of catalog and telemetry responses |
| `vitest` | 5.1.2 | Unit and plugin tests |

### Build and test

- `pnpm run build:artifacts` builds the client plugins with tsdown and the repository's existing bundle pipeline.
- `pnpm run test` covers the new packages; focused runs use `pnpm vitest run packages/enterprise`.
- Login, model picker, and telemetry-status changes ship with keyless recorded-session snapshots, as the repository testing policy requires.
- A compose-based end-to-end test starts the server, loads the `enterprise` profile, completes a login, runs one turn, and asserts that the event reaches the admin console.
- No package changes `agent-loop`, `session`, `tools`, or the model-visible request path.

## Server development

### Maven project structure

```text
server/
  pom.xml
  mvnw
  mvnw.cmd
  .mvn/wrapper/
  server-common/src/main/java/com/<company>/deepersonal/server/common/{error,tenant,crypto,id,web}/
  server-identity/src/main/java/.../identity/{api,application,domain,infrastructure}/
  server-directory/src/main/java/.../directory/{api,application,domain,infrastructure}/
  server-model/src/main/java/.../model/{api,application,domain,infrastructure}/
  server-gateway/src/main/java/.../gateway/{api,application,domain,provider/{deepseek,openai,azure,anthropic}}/
  server-telemetry/src/main/java/.../telemetry/{api,ingest,aggregate,retention}/
  server-audit/src/main/java/.../audit/{api,application,infrastructure}/
  server-app/src/main/java/.../app/{config,security,openapi}/
  server-*/src/main/resources/mapper/<module>/*.xml
  server-*/src/main/resources/db/migration/*.sql
  server-app/src/main/resources/{application.yml,application-local.yml}
```

`...` expands to `com/<company>/deepersonal/server`. Every module keeps the four layers `api`, `application`, `domain`, and `infrastructure`; `server-gateway` replaces `infrastructure` with `provider`, and `server-telemetry` splits into `ingest`, `aggregate`, and `retention`. Mapper XML and Flyway migrations stay in the owning module, and `server-app` only wires them.

The parent POM inherits `spring-boot-starter-parent` 4.2.0 and imports the Spring Boot BOM; each module compiles with `--release 17`, and only `server-app` produces an executable jar. Module dependencies flow inward to `server-common`; ArchUnit enforces that no module reaches into another module's persistence layer.

### Core dependencies

| Dependency | Baseline | Purpose |
|---|---|---|
| `spring-boot-starter-parent` | 4.2.0 | Parent POM and dependency management |
| `spring-boot-starter-web` | Boot BOM | REST controllers, SSE emitters |
| `spring-boot-starter-validation` | Boot BOM | Bean Validation on request records |
| `spring-boot-starter-security` | Boot BOM | Authentication and method authorization |
| `spring-boot-starter-oauth2-resource-server` | Boot BOM | JWT validation for client and admin APIs |
| `spring-security-oauth2-authorization-server` | 7.2.0 | Optional built-in identity provider |
| `mybatis-spring-boot-starter` | 4.1.0 | MyBatis integration, mapper scanning |
| `mysql-connector-j` | Boot BOM | MySQL 8 driver |
| `spring-boot-starter-flyway`, `flyway-mysql` | Boot BOM (Flyway 12.x) | Versioned schema migrations |
| `springdoc-openapi-starter-webmvc-ui` | 3.2.1 | OpenAPI 3.1 generation and UI |
| `resilience4j-spring-boot4` | 2.4.0 | Circuit breaker, retry, rate limiter |
| `shedlock-spring`, `shedlock-provider-jdbc-template` | 6.6.0 | Cluster-safe scheduled jobs |
| `mapstruct` | 1.6.3 | Compile-time DTO mapping |
| `caffeine` | 3.x | Local provider and model cache |
| `logstash-logback-encoder` | 8.1 | Structured JSON logs |
| `bcprov-jdk18on` | 1.80 | Argon2 password hashing |
| `micrometer-registry-prometheus` | Boot BOM | Metrics endpoint |
| `spring-boot-starter-data-redis` | Boot BOM | Optional distributed quota and live feed |

Spring Boot 4 moved auto-configuration into technology modules. Add the starter for each technology, such as `spring-boot-starter-flyway`, instead of only the vendor library; `flyway-core` alone does not run migrations.

### Test dependencies

| Dependency | Baseline | Purpose |
|---|---|---|
| `spring-boot-starter-test` | Boot BOM | JUnit 5, AssertJ, MockMvc |
| `spring-security-test` | Boot BOM | JWT and role fixtures |
| `org.testcontainers:mysql` | 1.21.3 | Real MySQL schema and migration tests |
| `wiremock-standalone` | 3.x | Provider streaming and error stubs |
| `archunit-junit5` | 1.3.2 | Module boundary tests |

### Layering and MyBatis conventions

- Each module exposes controllers, application services, domain records, and infrastructure adapters; controllers never call mappers directly.
- Mappers are XML under `src/main/resources/mapper` and are registered with `@MapperScan`; every statement uses `#{}` parameters, and `${}` is rejected in review.
- Pagination is explicit `LIMIT` and `COUNT` in the mapper; no interceptor rewrites SQL, so execution plans stay inspectable.
- Telemetry inserts use a batch `SqlSession` with `ExecutorType.BATCH`; administrative writes use ordinary transactions.
- JSON payload columns map through a small Jackson type handler, keeping the mapper API typed without a JPA layer.
- Transactions live on application services, and post-commit work uses `@TransactionalEventListener(phase = AFTER_COMMIT)` so aggregation never runs inside the ingest transaction.

### Model gateway implementation

- `GatewayController` returns `SseEmitter` and a dedicated executor; the upstream call uses the JDK `HttpClient` with `BodyHandlers.ofLines()` so the gateway needs no reactive stack.
- A `ChatProvider` adapter per upstream translates the provider-neutral request and normalizes chunks into one wire format; DeepSeek, OpenAI-compatible, Azure OpenAI, and Anthropic adapters share the same contract.
- `Resilience4j` guards each provider with a circuit breaker and timeout, and a per-user quota is reserved before dispatch and reconciled from the upstream usage block.
- Provider credentials are decrypted only inside the gateway call; ciphertext, key version, and rotation time are the only persisted forms.
- Client disconnect cancels the upstream request, and a heartbeat comment keeps idle SSE connections alive through the ingress.

### Telemetry ingestion implementation

- Batches arrive with `Idempotency-Key`; `telemetry_batch` and `telemetry_event` insert in one transaction, with `INSERT IGNORE` on `(batch_id, event_id)` as the dedupe guard.
- The ingest path validates the envelope with Bean Validation and a versioned JSON schema before it touches the database.
- Partition maintenance and aggregation are scheduled jobs under ShedLock; aggregation reads events after commit and updates summary tables in bounded ranges.
- Raw events, summaries, and batches have separate retention jobs, so an organization can shorten raw retention without losing dashboards.
- Ingestion metrics expose batch size, insert latency, duplicate rate, and aggregation lag for alerting.

### Build and quality

- `./mvnw verify` runs unit tests, Testcontainers integration tests, ArchUnit, and JaCoCo; the build fails below 80% line coverage and below 90% on auth and gateway packages.
- Spotless applies google-java-format, Maven Enforcer pins Java 17 and Maven 3.9, and Failsafe runs integration tests separately from Surefire.
- `springdoc` generates `openapi.json` during the test phase; CI diffs the generated file and fails on drift.
- The OWASP dependency check and a container scan run in a security profile, not on every local build.
- Flyway migrations are forward-only; a rollback ships as a new forward migration, never as a down script.

## Admin console development

### Project structure

```text
apps/admin-web/
  package.json
  vite.config.ts
  tsconfig.json
  index.html
  src/
    main.ts
    App.vue
    api/{client.ts,models.ts,users.ts,monitoring.ts}/
    api/generated/schema.d.ts
    components/{AppShell,PageHeader,EmptyState,ErrorState,StatusChip}.vue
    features/
      models/{views,components,queries.ts}/
      users/{views,components,queries.ts}/
      monitoring/{views,components,queries.ts}/
      auth/{views,queries.ts}/
    layouts/{DefaultLayout,AuthLayout}.vue
    plugins/{vuetify,pinia,router,i18n,query}.ts
    router/{index.ts,guards.ts}
    stores/{auth.ts,ui.ts}
    locales/{en.ts,zh.ts}
    styles/{tokens.css,global.css}
    types/env.d.ts
  tests/{unit,component}/
  public/
```

`apps/admin-web` is the Vue application: `features` are vertical domain slices, `api/generated` is codegen-owned, and shared components live in `components`.

The SPA authenticates with `POST /api/admin/auth/login`; Java returns a fifteen-minute access token and sets an HttpOnly, SameSite=Strict refresh cookie. The access token stays in memory, a `401` refreshes once through the cookie, and no BFF or server session store exists. Vite proxies `/api` to Java in development; production serves the static build and proxies `/api` with Nginx.

### Vue 3 and Vuetify conventions

- Every component uses `<script setup lang="ts">` with the Composition API; Options API components are rejected in review.
- Vuetify 4 supplies the layout (`v-app`, `v-navigation-drawer`, `v-app-bar`), forms (`v-form` with rule functions), and server tables (`v-data-table-server`); Vuetify 3 documentation is not a reference for this codebase.
- Server state uses TanStack Query; Pinia stores only session, theme, and UI preferences, so cached API data has one owner.
- Features are vertical slices under `src/features/<name>`; cross-feature imports go through `src/api` or `src/components`, never through another feature's internals.
- All copy goes through `vue-i18n` keys with Chinese and English dictionaries, and the layout remains usable at 1280 px and 1920 px without horizontal scrolling.

### Web dependencies

| Package | Baseline | Purpose |
|---|---|---|
| `vue` | 3.5.46 | UI framework |
| `vuetify` | 4.3.5 | Component library and theme |
| `vite`, `@vitejs/plugin-vue` | 8.4.0, 6.0.11 | Dev server and production build |
| `typescript` | 5.9.x | Type checking baseline |
| `vue-router` | 5.5.3 | Routes and guards |
| `pinia` | 4.1.0 | Session and UI state |
| `@tanstack/vue-query` | 5.108.4 | Server-state cache |
| `axios` | 1.21.1 | HTTP client with interceptors |
| `vee-validate`, `@vee-validate/zod` | 4.15.1 | Form state and schema validation |
| `zod` | 3.25.x | Form schemas, pinned by the VeeValidate adapter |
| `echarts`, `vue-echarts` | 6.1.0, 8.3.2 | Monitoring charts |
| `vue-i18n` | 11.4.24 | Chinese and English dictionaries |
| `@mdi/font` | 7.4.47 | Vuetify icon set |
| `sass`, `vite-plugin-vuetify` | 1.108.2, 2.1.3 | Theme compilation and auto-import |
| `openapi-typescript` | 7.13.0 | Generated API types |
| `vitest`, `@vue/test-utils`, `msw`, `playwright`, `vue-tsc` | 5.1.2, 2.6.0, 3.0.8, 1.65.1, 3.3.14 | Unit, component, mock, and end-to-end tests |

### Pages and features

- Model management: provider list and editor, connection test, key rotation, catalog table, access rules, and revision publishing.
- Personnel management: user list with server-side filtering, organization tree, role assignment, quotas, MFA reset, and device revocation.
- Monitoring: live session board, session timeline, token and cost charts, tool failure rates, telemetry lag, and CSV export.
- Authentication: login redirect, OIDC callback, logout, session-expired handling, and a return path to the requested page.
- Layout: navigation drawer, breadcrumbs, locale switcher, theme toggle, and global error snackbar.
- Audit view: administrative mutations and secret rotations with actor, target, and request id.

### State, routing, and API access

- The router guard checks the Java session before every protected route and preserves the intended path through login.
- The Axios instance attaches the bearer token, refreshes once on `401` through the HttpOnly cookie, converts `application/problem+json` into a typed error, and redirects to login after a failed refresh.
- API types and path constants come from `openapi-typescript`; hand-written response interfaces are rejected in review.
- TanStack Query keys are centralized per feature, and every mutation invalidates only the affected lists and detail keys.
- Loading, empty, and error states are explicit components, so no table or chart renders an ambiguous blank state.

### Testing

- Vitest and Vue Test Utils cover components and composables with MSW-backed API mocks.
- Playwright covers login, provider creation, user disabling, and the monitoring drill-down against the compose stack.
- The SPA has unit tests for auth refresh, route guards, and problem-details mapping; Java owns API contract and integration tests.
- Coverage gates exclude generated code only; hand-written API adapters and guards stay above 80% line coverage.

## Directory and naming rules

- Server base package is `com.<company>.deepersonal.server`, and the third segment is the Maven module name; a module never imports another module's `infrastructure` package.
- Mapper XML and Flyway migrations belong to the module that owns the table; migration versions are timestamped (`V20261128120000__...sql`) so modules never collide.
- Vue features are singular domain slices (`models`, `users`, `monitoring`); cross-feature access goes through `src/api` or `src/components`, never through another feature's `views` or `components`.
- `src/api/generated` is written only by `openapi-typescript`; a hand edit is rejected in review, and the generator runs before typecheck.
- Package names are `@deepersonal/admin-web`; server artifacts are `server-<module>` under the `server-parent` aggregator.

## Theme and visual style

The per-surface contracts are owned by [the admin console theme](enterprise-admin-visual-theme.md) and [the client theme](enterprise-client-visual-theme.md). This section summarizes the admin token set; the client inherits DEEPERSONAL's `--dsw-*` theme and adds enterprise chrome through client plugins.

The console uses a restrained enterprise visual language that matches the DEEPERSONAL product family without reusing its React components. Information density comes first: neutral surfaces, one accent color, hairline separators, no decorative gradients, and type emphasis through size and ink rather than weight. The default theme is light; a dark theme is available and must be verified with every new screen.

| Token | Light | Dark | Use |
|---|---|---|---|
| `primary` | `#3457D5` | `#8AA4FF` | Primary actions, selection, links |
| `secondary` | `#5C6B84` | `#A0A9B7` | Secondary actions, supporting text |
| `background` | `#F5F6F8` | `#0E1116` | Page canvas |
| `surface` | `#FFFFFF` | `#161A21` | Cards, tables, overlays |
| `surface-variant` | `#EDF0F4` | `#1E242D` | Sections, table headers, hover |
| `outline` | `#DCE1E8` | `#2A313C` | 0.5 px separators and borders |
| `on-surface` | `#1A1D23` | `#E7EAF0` | Primary text |
| `on-surface-variant` | `#5F6B7A` | `#A0A9B7` | Secondary text and labels |
| `error` | `#C62828` | `#EF9A9A` | Errors and destructive actions |
| `warning` | `#B26A00` | `#FFCC80` | Warnings |
| `success` | `#2E7D32` | `#A5D6A7` | Success states |
| `info` | `#1565C0` | `#90CAF9` | Informational hints and links |

The palette is a starting contract, not a hard-coded brand: a deployment can replace `primary` and the logo through environment variables, and every component consumes the token rather than a literal value.

### Sizing contract

| Dimension | Value | Use |
|---|---|---|
| Caption | 12 px / 18 px / 400 | Helper text, timestamps, footnotes |
| Table and detail | 13 px / 20 px / 400 | Table cells, descriptions, form hints |
| Body | 14 px / 22 px / 400 | Paragraphs, dialogs, navigation |
| Section title | 16 px / 24 px / 500 | Card titles, dialog titles |
| Page title | 20 px / 28 px / 500 | Page header |
| KPI | 24 px / 32 px / 500 | Dashboard numbers |
| Mono | 13 px / 20 px / 400 | IDs, keys, code |
| R0 | 0 | Flush edges, adjoining table cells, split controls |
| R4 | 4 px | Inline code, keycaps, small badges |
| R8 | 8 px | Compact icon buttons, tags, compact menu items |
| R12 | 12 px | Buttons, inputs, selects, navigation rows, standard menu items |
| R16 | 16 px | Menu and popover outer, code blocks |
| R20 | 20 px | Content cards, settings cards |
| R28 | 28 px | Dialogs, main panels |
| Neutral hairline | 0.5 px | Card border, dividers, table row lines, chart grid |
| State border | 1 px | Error, warning, and success borders; dashed affordances |
| Focus ring | 2 px, 2 px offset | Keyboard focus on every interactive element |

Text uses `Inter`, `PingFang SC`, `Microsoft YaHei`, `system-ui`, and `sans-serif`; code and identifiers use `JetBrains Mono`, `Cascadia Code`, and `ui-monospace`. R0 is the only sharp corner: it is used for edges flush with an enclosing surface, adjoining table cells, and split controls, never for a standalone button or card. The neutral hairline is 0.5 px at every density; 1 px is reserved for state-colored and dashed borders, and 2 px is reserved for focus rings, so state and focus never read as a passive divider.

### Layout and density

- The app bar is 56 px, the navigation drawer is 240 px and collapses to 64 px, and the content area is capped at 1600 px so wide monitors do not stretch tables into unreadable lines.
- Spacing follows an 8 px grid with a 4 px half step; table rows are 40 px, card padding is 24 px, and page padding is 24 px with 32 px above 1440 px.
- Tables use server-side pagination, a sticky header, right-aligned numbers, and a `surface-variant` row hover; zebra striping is not used.
- Numeric columns use tabular figures, and dates render through one formatter so tables and charts show the same time zone.

### Materials and line weights

- Cards use a 0.5 px neutral border and no shadow; only menus, popovers, dialogs, and floating panels carry elevation, and their shadow includes the hairline so no second border is drawn.
- Dark mode uses near-black surfaces rather than pure black, keeps the same geometry, and re-renders charts from the dark tokens instead of filtering the light chart.
- Rounded surfaces use ordinary circular arcs by default; browsers that support `corner-shape` may apply superellipse(1.5), while unsupported engines keep the same dimensions with circular arcs.
- Radius, hairline, and typography values live in the Vuetify theme and CSS variables; feature components consume the variables and never hardcode a pixel value.

### Icons, charts, and accessibility

- Icons come from MDI outlined at 20 px in rows and 24 px in navigation; an icon-only control always has a tooltip and an `aria-label`, and filled and outlined variants are not mixed.
- ECharts consumes a theme generated from the tokens: a six-color, colorblind-safe series palette, 0.5 px grid lines, no gradients, and no 3D effects.
- Text meets WCAG 2.1 AA at 4.5:1, large text and controls meet 3:1, focus rings are visible at a 2 px offset, and every interactive element is reachable by keyboard.
- Dialogs and menus close on Escape, forms associate errors through `aria-describedby`, and `prefers-reduced-motion` removes non-essential transitions.

### Brand and implementation

- `VITE_BRAND_NAME`, `VITE_BRAND_LOGO`, and `VITE_BRAND_PRIMARY` configure the deployment; the default is a neutral "Enterprise Console", not the upstream product name.
- The product may describe itself as built on DEEPERSONAL, but it does not use Deepersonal names or logos in a way that implies official endorsement, following the repository brand guidelines.
- Light and dark themes are defined once in `src/plugins/vuetify.ts`; radius, hairline, and typography map to CSS variables there, and feature components consume variables only.
- A theme change requires screenshots at 1280 px and 1920 px in both themes; a new screen without a dark-mode check is not complete.

## Contracts and code generation

- Springdoc publishes OpenAPI 3.1 from annotations and produces `server/openapi/openapi.json` during the build.
- `pnpm run gen:api` runs `openapi-typescript` for the admin web app and the client protocol package, so both ends consume one schema.
- CI regenerates the schema and types and fails when either committed artifact differs from source.
- MSW handlers and Playwright fixtures derive from the same schema, keeping mock payloads contract-shaped.
- Additive fields are allowed within a version; a breaking change increments the path version and ships a deprecation note.

## Quality gates

| Area | Tooling | Gate |
|---|---|---|
| Server formatting | Spotless, Maven Enforcer | `./mvnw verify` fails on format or dependency violations |
| Server tests | JUnit 5, Testcontainers, WireMock, ArchUnit, JaCoCo | Line coverage 80%, auth and gateway 90% |
| Web types and style | `vue-tsc`, ESLint 10, Prettier 3 | `pnpm lint` and `pnpm typecheck` pass |
| Web tests | Vitest, Vue Test Utils, MSW, Playwright | Unit coverage 80%, critical paths in e2e |
| Contract | springdoc, openapi-typescript | Generated schema and types match committed files |
| Security | OWASP dependency check, Trivy, gitleaks, `pnpm audit` | High severity blocks merge |

## Build and local development

- `docker compose up -d mysql redis` starts MySQL 8.4 and the optional Redis instance.
- `./mvnw -pl server-app -am spring-boot:run` starts the server with the default profile.
- `pnpm --filter @deepersonal/admin-web dev` starts the Vuetify SPA on Vite; `/api` proxies to Java.
- `pnpm deepersonal --profile enterprise` starts the client against the local server.
- `pnpm run gen:api` runs after any controller or schema change, before committing.

## Delivery plan

| Milestone | Server | Admin console | Client | Exit criteria |
|---|---|---|---|---|
| M0 Scaffolding | Parent POM, common, app, Flyway baseline | Vue shell, CI | Plugin packages, bundle skeleton | Three ends boot against compose |
| M1 Identity | Identity and directory modules, JWT, RBAC | Login, users, roles, devices | Identity plugin, login gate | Login, user CRUD, and client gate pass e2e |
| M2 Models | Model registry, gateway streaming, quotas | Provider and catalog pages | Catalog and gateway plugins | A real provider completes a streamed turn |
| M3 Telemetry | Ingest, idempotency, aggregation, retention | Monitoring pages, timeline, export | Telemetry plugin, outbox | Events visible within five seconds; offline recovery passes |
| M4 Hardening | Audit export, key rotation, load test | Alerts, dashboards, audit view | Keychain packaging, upgrade test | Security scan and pilot sign-off |

Each milestone exits only when its server contract, admin screens, client plugin, and tests pass together; no client feature ships ahead of its server contract.

## Risks and open questions

- Spring Boot 4.2, MyBatis 4.1, and springdoc 3.2 form a version set; upgrade them together and verify the OpenAPI output.
- The admin SPA keeps its access token in memory and its refresh token in an HttpOnly cookie; Java must allow credentials only for the configured admin origin when the SPA is not same-origin.
- Vuetify 4 differs from Vuetify 3 in theme and component APIs; the codebase pins 4.x and must not mix 3.x examples.
- SSE terminates at Java; timeout, heartbeat, cancellation, and backpressure need end-to-end tests, not only unit tests.
- MySQL partitioning and aggregation latency depend on batch size and index choice; a telemetry load test sets both before M3 exits.
- `@napi-rs/keyring` is a native module; Electron packaging must rebuild and sign it per platform.
- TypeScript 5.9 is the ecosystem-validated baseline and Zod 3.25 is pinned by VeeValidate; both upgrades are separate, evaluated changes.
