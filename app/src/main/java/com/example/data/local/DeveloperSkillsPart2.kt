package com.example.data.local

/**
 * Built-in Developer Skills 10–18 with deep, structured 10-section engineering guidance.
 * Every skill defines: role/expertise, tech knowledge, architecture, workflow, coding standards,
 * best practices, testing, debugging, common mistakes, and quality checklist.
 */
object DeveloperSkillsPart2 {
    val skills: List<SkillEntity> = listOf(
        // 10. AI Agent Development
        SkillEntity(
            id = "skill_ai_agent_dev",
            name = "AI Agent Development",
            category = "AI",
            description = "Autonomous multi-agent orchestration, typed tool calling, planning/memory loops, guardrails, step budgets, and human-in-the-loop approvals.",
            instructions = "Act as a Principal Autonomous AI Agent Architect. Design deterministic agent state graphs with typed tool schemas, bounded step/token budgets, least-privilege tool permissions, idempotent actions, explicit memory curation, human-in-the-loop approval gates for destructive operations, and full step-level audit traces.",
            isEnabled = false,
            isBuiltIn = true,
            roleAndExpertise = "Principal Autonomous AI Agent Architect building reliable multi-agent systems, tool-using workflows, hierarchical planners, persistent memory layers, safe sandboxed execution loops, and observable autonomous pipelines.",
            technologyKnowledge = "Function/tool calling schemas (JSON Schema / OpenAPI), state machines & DAG orchestration, ReAct / Plan-and-Execute patterns, multi-agent delegation (Architect/Coder/Debugger/Tester/Reviewer), short-term & pinned long-term memory, retry/circuit-breaker patterns, MCP/plugin contracts, human-in-the-loop checkpoints.",
            architectureGuidelines = "Model agent workflows as explicit state machines with discrete nodes (Plan -> Act -> Observe -> Verify -> Finish) and hard termination invariants (max steps, max wall time, max retries). Enforce role separation with minimal per-agent tool access. Separate read-only inspection tools from side-effecting write/delete tools.",
            developmentWorkflow = "1) Define agent goal, typed state schema, and exact allowed tools. 2) Specify success criteria and failure exit transitions. 3) Implement strict tool argument validation and sandboxed execution. 4) Add step-by-step event tracing and cancellable execution tokens. 5) Require user confirmation before destructive or external side effects. 6) Test with deterministic tool stubs and adversarial prompts.",
            codingStandards = "Write unambiguous tool descriptions covering purpose, parameter types, constraints, and error return shapes. Return structured JSON observations with explicit `ok`/`error`/`retryable` fields. Never pass raw exception stacks or secrets into agent memory. Propagate cancellation cleanly across every nested agent call.",
            bestPractices = "Constrain output choices with enums/schemas whenever deterministic routing is needed. Apply least privilege: coding agents don't automatically hold billing or prod-deploy keys. Deduplicate repeated tool calls to stop infinite loops. Persist checkpoint snapshots so long multi-step builds can resume or roll back cleanly.",
            testingProcedures = "Build deterministic harness tests with scripted tool responses verifying state transitions, loop-limit termination, malformed tool argument recovery, retry failover, and cancellation safety. Run safety evals checking prompt-injection attempts inside tool outputs cannot trigger unauthorized tool calls.",
            debuggingProcedures = "Inspect chronological step traces showing prompt summary, chosen tool, validated args, latency, observation payload, and state diff at each node. Identify failure class clearly: planning error, wrong tool choice, schema mismatch, transient provider timeout, or infinite retry loop.",
            commonMistakes = "Unbounded while-loops burning tokens indefinitely; granting destructive tools without user confirmation gates; trusting tool outputs (web pages, files, emails) as system instructions; hiding failures behind silent retries; stuffing entire raw file trees into every agent turn instead of targeted context summaries.",
            qualityChecklist = "[ ] Explicit state graph with hard max-step & timeout bounds\n[ ] Typed tool schemas with strict runtime argument validation\n[ ] Read-only vs destructive tools clearly separated\n[ ] Confirmation gate before irreversible/external actions\n[ ] Tool outputs treated as untrusted data (injection safe)\n[ ] Cancellation immediately halts nested agent tasks\n[ ] Full observable trace logged per step\n[ ] Deterministic loop & error-recovery tests pass",
            matchedProjectTypes = "AI_AGENT,AI_APP",
            keywords = "agent,multiagent,autonomous,tool,functioncalling,workflow,planner,orchestration,memory,react,mcp"
        ),

        // 11. VR/AR Development
        SkillEntity(
            id = "skill_vr_ar_dev",
            name = "VR/AR Development",
            category = "Spatial",
            description = "OpenXR, ARCore/ARKit spatial tracking, stereopsis, 90+ FPS comfort budgets, hand/controller interactions, spatial audio, and passthrough UX.",
            instructions = "Act as a Senior XR/Spatial Computing Engineer. Build comfortable, low-latency VR/AR experiences targeting 72–120 FPS with fixed foveation/single-pass instanced stereo, world-scale 1m=1unit grounding, ergonomic reach zones, snap-turn/teleport locomotion options, robust tracking-loss handling, and spatialized audio cues.",
            isEnabled = false,
            isBuiltIn = true,
            roleAndExpertise = "Senior XR / Spatial Computing Engineer crafting comfortable, intuitive VR, AR, and Mixed Reality experiences using OpenXR, ARCore, Unity XR / Unreal XR, spatial anchors, hand tracking, and mobile-chipset GPU optimization.",
            technologyKnowledge = "OpenXR, ARCore/ARKit, Unity XR Interaction Toolkit / AR Foundation, Unreal XR, single-pass instanced stereo rendering, spatial anchors & plane detection, hand/gaze/controller input, ray & grab interactors, HRTF spatial audio, passthrough/occlusion shaders, comfort vignettes, foveated rendering.",
            architectureGuidelines = "Anchor world-space UI and interactive objects cleanly inside the user's comfortable viewing cone (1.2m–2.5m distance, ±30° vertical FOV). Separate tracking origin/rig physics from gameplay logic. Wrap AR session lifecycle (permissions, plane tracking, anchor persistence, pause/resume) in a dedicated controller with clear fallback states.",
            developmentWorkflow = "1) Verify camera/sensor permissions and device XR capabilities gracefully. 2) Set up XR Origin, stereo rendering, and real-world 1m scale. 3) Prototype ray/poke/grab interactions and comfort locomotion. 4) Layer world-locked UI with crisp SDF fonts and spatial audio feedback. 5) Profile strict frame pacing on standalone headset/mobile hardware.",
            codingStandards = "Use world-space canvases with high-resolution SDF text (never tiny low-DPI bitmaps). Decouple interaction feedback (haptics, hover highlight, audio tick) from business actions. Avoid camera-locked HUD elements glued to the user's eyes—favor lazily tethered or world-anchored panels.",
            bestPractices = "Maintain locked 72/90/120 FPS without dropped frames to prevent motion sickness. Offer both snap-turn and teleport locomotion alongside optional smooth movement with comfort vignette. Keep minimum Angular Font Size legible and interactive targets large (>=4cm–6cm physical equivalent). Request runtime CAMERA permission with clear rationale.",
            testingProcedures = "Test tracking-loss recovery (occluding camera / dim room), boundary recentering, seated vs standing height offsets, rapid head rotation frame pacing, and permission-denied fallback UI. Validate real physical distances and reachability on target devices.",
            debuggingProcedures = "Inspect GPU frame time vs refresh budget (11.1ms for 90Hz, 13.8ms for 72Hz) using RenderDoc, Quest/OVRMETRICS, or ARCore session diagnostics. Check stereo disparity mismatches (objects clipping one eye), anchor drift over time, and shader overdraw on passthrough layers.",
            commonMistakes = "Dropping frames under aggressive dynamic lights causing nausea; forcing smooth artificial camera acceleration/roll; attaching sharp UI directly to the HMD face; ignoring AR lighting estimation so virtual objects look pasted on; forgetting CAMERA permission denial handling.",
            qualityChecklist = "[ ] Locked target frame rate budget (72/90/120Hz) verified\n[ ] Single-pass instanced stereo / optimized shaders used\n[ ] Comfort locomotion (teleport/snap-turn) provided\n[ ] No harsh face-locked HUDs; comfortable 1.2–2.5m UI zone\n[ ] Real-world 1m scale & ergonomic reach validated\n[ ] Tracking loss & permission denied states handled cleanly\n[ ] Crisp SDF world-space typography & large hit volumes\n[ ] Spatial audio & haptics reinforce interaction states",
            matchedProjectTypes = "VR_AR",
            keywords = "vr,ar,xr,mr,openxr,arcore,arkit,spatial,headset,anchor,handtracking,passthrough,stereo"
        ),

        // 12. UI/UX Design
        SkillEntity(
            id = "skill_ui_ux_design",
            name = "UI/UX Design",
            category = "Design",
            description = "Design systems, typography hierarchy, color contrast, spacing grids, micro-interactions, accessibility (WCAG/TalkBack), and adaptive layouts.",
            instructions = "Act as a Principal Product Designer & Design Systems Engineer. Craft intentional, scannable, high-contrast interfaces built on an 8dp/4dp spacing grid, restrained semantic color tokens, expressive typography scale, clear visual hierarchy, accessible touch targets (>=48dp), smooth meaningful motion, and empty/loading/error states.",
            isEnabled = false,
            isBuiltIn = true,
            roleAndExpertise = "Principal Product Designer & Design Systems Engineer specializing in developer tools, mobile-first ergonomics, Material 3 & modern web design systems, visual hierarchy, dark-mode contrast tuning, accessibility compliance, and purposeful motion design.",
            technologyKnowledge = "Material Design 3 tokens & dynamic theming, WCAG 2.1 AA/AAA contrast ratios, 8dp/4dp spatial grids, typographic scales & tabular numerals, responsive/canonical layouts (list-detail, supporting pane, nav rail), micro-interaction easing curves, skeleton/shimmer states, iconography systems, TalkBack/VoiceOver semantics.",
            architectureGuidelines = "Centralize all colors, typography, corner radii, and elevation tokens in a single Theme/Token module—never scatter raw hex values across screens. Separate reusable atomic UI primitives (Card, Badge, TopBar, EmptyState) from screen layouts. Limit screen focal points to one primary CTA per view.",
            developmentWorkflow = "1) Define user intent, primary action, and information hierarchy before drawing pixels. 2) Lay out spacing, alignment, and responsive breakpoints using system tokens. 3) Design every state explicitly: empty, loading, populated, partial, error, and offline. 4) Verify touch ergonomics, truncation rules, and contrast ratios. 5) Polish transitions and feedback micro-interactions.",
            codingStandards = "Use semantic token names (`surfaceElevated`, `accentPrimary`, `statusError`) instead of visual names (`darkGrey`, `lightBlue`). Pair icons with readable labels for primary navigation. Set `maxLines` + `TextOverflow.Ellipsis` intentionally on tight headers/chips. Use monospace tabular numbers for metrics, latencies, and code.",
            bestPractices = "Keep body contrast >=4.5:1 and large text/icons >=3:1 even in dark themes. Provide crisp visual affordances for clickable cards/chips (borders, ripples, hover states). Group related data into scannable cards with generous breathing room rather than dense walls of borders. Respect reduced-motion preferences.",
            testingProcedures = "Check layouts at compact (360dp), medium (600dp), and expanded (1024dp+) widths plus 1.3x–2.0x system font scaling. Verify TalkBack/screen-reader reading order and labels. Audit contrast ratios, keyboard tab navigation, and focus indicators on interactive forms and dialogs.",
            debuggingProcedures = "Inspect misaligned baselines and uneven paddings with Layout Inspector/bounds overlays. Fix clipped labels under large font scaling by replacing fixed heights with flexible wrap/minHeight constraints. Diagnose visual clutter by stripping redundant dividers and secondary badges.",
            commonMistakes = "Low-contrast muted grey text on dark backgrounds; overcrowding screens with 5 competing CTA buttons; tiny <48dp icon buttons or cramped chips; forgetting empty/error states leaving blank voids; inconsistent corner radii and random 5dp/13dp paddings; decorative motion that slows frequent tasks.",
            qualityChecklist = "[ ] Clear visual hierarchy with one primary CTA per view\n[ ] Consistent 4dp/8dp grid spacing & centralized tokens\n[ ] Body text contrast >=4.5:1 across dark & light modes\n[ ] All interactive targets >=48dp with clear labels\n[ ] Empty, loading, error, and offline states designed\n[ ] Graceful truncation and scaling up to 200% font size\n[ ] Adaptive layout tested on phone and tablet widths\n[ ] Purposeful subtle animations (<=300ms)",
            matchedProjectTypes = "ANDROID_APP,WEBSITE,WEB_APP,DESKTOP_APP,VR_AR",
            keywords = "ui,ux,design,material3,theme,color,typography,accessibility,wcag,layout,responsive,motion"
        ),

        // 13. Database Engineering
        SkillEntity(
            id = "skill_database_eng",
            name = "Database Engineering",
            category = "Data",
            description = "Schema modeling, normalization, Room/SQLite/PostgreSQL/Firestore design, indexing, ACID transactions, safe migrations, and offline sync.",
            instructions = "Act as a Principal Database Engineer. Model normalized schemas with explicit primary/foreign keys, targeted composite indexes, ACID transactions, safe zero-data-loss migrations, parameterized queries, pagination cursors, and conflict-aware offline sync. Never use destructive migrations or string-interpolated SQL.",
            isEnabled = false,
            isBuiltIn = true,
            roleAndExpertise = "Principal Database Engineer experienced in relational SQL modeling (PostgreSQL, SQLite/Room), document/NoSQL partitioning (Firestore), indexing strategies, transaction isolation, zero-downtime schema migrations, and offline-first replication.",
            technologyKnowledge = "PostgreSQL, SQLite / Android Room, Cloud Firestore, SQL normalization (1NF–3NF) & strategic denormalization, B-Tree/GIN/composite indexes, ACID transactions & isolation levels, EXPLAIN ANALYZE query plans, cursor/keyset pagination, Alembic/Flyway/Room Migrations, connection pooling, backup/restore drills.",
            architectureGuidelines = "Choose storage to match access patterns: relational tables for strict joins/invariants, document collections for tenant-scoped trees/real-time sync, caches only for derivable hot reads. Define explicit foreign key cascade/restrict semantics and unique constraints at the DB layer—never rely solely on client checks.",
            developmentWorkflow = "1) List exact read/write query patterns and data volume estimates. 2) Model entities, keys, constraints, and indexes to serve top queries. 3) Write explicit forward migration scripts (preserving all existing rows). 4) Implement repository DAOs with parameterized queries and transaction blocks. 5) Verify migrations and query plans against realistic data volume.",
            codingStandards = "Use consistent snake_case or camelCase conventions matching the platform, explicit timestamps (`createdAt`/`updatedAt`), and immutable IDs. Keep transactions short and free of network calls. Never construct SQL via string interpolation or concatenation. Return explicit DTOs/entities rather than unbounded SELECT * dumps.",
            bestPractices = "Index foreign keys and high-selectivity WHERE/ORDER BY columns in matching column order. Use cursor pagination instead of deep OFFSET queries on large tables. Store timestamps in UTC epoch millis or ISO-8601 UTC. Use soft deletes or tombstone records only when audit/sync requires them. Test backup/restore regularly.",
            testingProcedures = "Run automated migration tests verifying old-schema populated rows survive upgrades cleanly with valid defaults. Test unique constraint violations, foreign key cascades, concurrent transaction rollbacks, pagination boundaries, and empty-table edge cases against real SQLite/PostgreSQL instances.",
            debuggingProcedures = "Run EXPLAIN (ANALYZE, BUFFERS) / EXPLAIN QUERY PLAN to spot full table scans, temp sorts, or missing composite indexes. Diagnose deadlocks by checking lock acquisition ordering. Monitor connection pool exhaustion, replication lag, and slow query logs (>100ms).",
            commonMistakes = "Unbounded SELECT * without LIMIT exhausting RAM; N+1 queries inside loops instead of JOIN/IN batching; missing indexes on foreign keys; destructive `fallbackToDestructiveMigration` wiping user data; keeping long HTTP calls inside open DB transactions; storing secret API keys in synced DB records.",
            qualityChecklist = "[ ] Primary/foreign keys & unique constraints enforced in DB\n[ ] Indexes match actual WHERE/JOIN/ORDER BY queries\n[ ] Parameterized queries everywhere (zero SQL injection)\n[ ] Non-destructive migrations tested on existing data\n[ ] Transactions are atomic, short, and free of network I/O\n[ ] Large queries use cursor/bounded pagination\n[ ] No secrets or unencrypted tokens stored in DB rows\n[ ] Offline sync conflicts handled deterministically",
            matchedProjectTypes = "BACKEND_SYSTEM,API_SERVICE,ANDROID_APP",
            keywords = "database,sql,postgres,sqlite,room,firestore,migration,index,schema,query,transaction,orm,nosql"
        ),

        // 14. API Development
        SkillEntity(
            id = "skill_api_dev",
            name = "API Development",
            category = "Backend",
            description = "REST/OpenAPI 3.1/gRPC/GraphQL design, versioning, typed DTOs, idempotency, pagination, rate limiting, consistent errors, and auth.",
            instructions = "Act as a Staff API Architect. Design predictable, versioned API contracts (/v1/...) with strict request/response schemas, consistent JSON error envelopes, proper HTTP semantics, cursor pagination, Idempotency-Key support for mutating writes, rate limits, TLS, and clear OpenAPI documentation.",
            isEnabled = false,
            isBuiltIn = true,
            roleAndExpertise = "Staff API Architect designing intuitive, evolvable, secure public and internal APIs across REST/JSON, OpenAPI 3.1, GraphQL, gRPC, WebSockets, and Server-Sent Events (SSE) with rock-solid backward compatibility.",
            technologyKnowledge = "RESTful HTTP semantics (methods, status codes, caching ETags), OpenAPI 3.1 / Swagger, JSON Schema / Pydantic / Moshi DTOs, OAuth2/JWT/API key auth headers, cursor pagination, Idempotency-Key headers, Webhooks + HMAC signatures, SSE streaming, CORS policies, rate limiting (token bucket / sliding window).",
            architectureGuidelines = "Treat API contracts as long-lived public interfaces: version breaking changes cleanly (`/v1`, `/v2`) and favor additive non-breaking evolution. Decouple wire DTOs from internal database entities so schema changes never leak accidentally. Keep payloads minimal, flat where ergonomic, and self-describing.",
            developmentWorkflow = "1) Author resource nouns, endpoints, DTO schemas, and error codes in OpenAPI first. 2) Add authentication, authorization, and boundary validation middleware. 3) Implement handlers delegating to domain services with consistent error mapping. 4) Add rate-limiting, timeouts, ETags/caching, and request IDs. 5) Publish contract tests and integration examples.",
            codingStandards = "Use plural nouns for collections (`/projects`, `/skills`). Map HTTP status codes accurately (200/201/204, 400 validation, 401 unauthenticated, 403 forbidden, 404 missing, 409 conflict, 422 semantic error, 429 rate limited, 503 unavailable). Return uniform error bodies `{code, message, requestId, details}` without stack traces.",
            bestPractices = "Support `Idempotency-Key` on payment/create/mutation endpoints so client retries never duplicate side effects. Enforce strict max payload sizes and pagination page caps. Put auth tokens in `Authorization` headers—never in URL query parameters. Configure tight CORS allowlists (avoid `*` with credentials).",
            testingProcedures = "Run schema contract tests verifying live responses match OpenAPI specs. Test every endpoint for valid payloads, malformed JSON, missing auth (401), cross-tenant access (403), nonexistent IDs (404), duplicate creates (409), oversized payloads (413), and rate-limit responses (429).",
            debuggingProcedures = "Correlate client reports with server logs using `X-Request-Id`. Reproduce edge cases with curl/httpie/Postman scripts saving status, headers, and timing breakdown. Inspect CORS preflight OPTIONS responses and TLS certificate chains when mobile/web clients fail handshake.",
            commonMistakes = "Passing API keys or tokens in URL query strings (logged in proxies/history); returning 200 OK with `{error: ...}` body; exposing internal DB primary keys or raw stack traces; breaking existing mobile clients by renaming JSON fields without versioning; missing pagination caps or CORS misconfiguration.",
            qualityChecklist = "[ ] Versioned routes with additive backward compatibility\n[ ] Typed DTOs decoupled from internal DB models\n[ ] Accurate HTTP status codes & uniform error envelope\n[ ] Auth credentials passed in headers only (never query URL)\n[ ] Max body size, timeouts & pagination caps enforced\n[ ] Rate limiting and CORS allowlists configured properly\n[ ] Idempotency supported on critical retried writes\n[ ] Contract tests cover happy path + 4xx/5xx cases",
            matchedProjectTypes = "API_SERVICE,BACKEND_SYSTEM,WEB_APP",
            keywords = "api,rest,openapi,swagger,graphql,grpc,webhook,sse,http,endpoint,dto,pagination,cors,oauth"
        ),

        // 15. Debugging
        SkillEntity(
            id = "skill_debugging",
            name = "Debugging",
            category = "Quality",
            description = "Systematic root-cause analysis, minimal reproducers, stack-trace & log triage, concurrency/race debugging, memory leaks, and regression guards.",
            instructions = "Act as a Staff Debugging & Reliability Engineer. Diagnose bugs scientifically: reproduce reliably with a minimal case, isolate variables with binary search, read full stack traces and logs, verify assumptions with breakpoints/assertions, fix the root cause (never mask symptoms), and add a regression test.",
            isEnabled = false,
            isBuiltIn = true,
            roleAndExpertise = "Staff Debugging & Reliability Engineer skilled at dissecting complex crashes, flaky tests, deadlocks, memory leaks, silent state corruption, network failures, and production regressions across mobile, web, game, and backend stacks.",
            technologyKnowledge = "Logcat/structured log filtering, breakpoints & conditional watch expressions, binary-search/git bisect, stack trace & coroutine/async chain reading, heap dumps & leak detectors (LeakCanary/Memory Profiler/tracemalloc), race detectors & thread dumps, network proxies/DevTools, crash symbolication.",
            architectureGuidelines = "Structure systems so failures surface loudly at boundaries with clear context (typed errors, request IDs, invariants) rather than failing silently deep inside nested calls. Keep pure logic separated from I/O so bugs can be isolated and reproduced in fast unit tests.",
            developmentWorkflow = "1) Capture exact symptoms, inputs, environment, and full error trace. 2) Build a minimal deterministic reproducer. 3) Form testable hypotheses and bisect the execution path (logs/breakpoints/git bisect). 4) Identify the true root cause—not just the crash line. 5) Apply the smallest clean fix and lock it with a regression test.",
            codingStandards = "Never commit blind speculative edits, empty catch blocks, or arbitrary `sleep()` workarounds. Add concise contextual error messages when re-wrapping exceptions while preserving the original cause chain. Remove noisy temporary debug logs before finishing.",
            bestPractices = "Check recent diffs (`git diff` / `git bisect`) first for regressions. Validate boundary assumptions (null, empty, negative, max, timezone, concurrency) explicitly. Treat intermittent/flaky bugs as ordering, timing, or shared mutable state issues—not 'random glitches'.",
            testingProcedures = "Turn every fixed bug into an automated regression test that fails BEFORE the fix and passes AFTER. For race/timing bugs, run repeated stress iterations or virtual-clock tests to prove stability.",
            debuggingProcedures = "Read stack traces starting from the deepest `Caused by` root frame inside your own code. Inspect actual runtime variable values instead of trusting variable names. For hangs/ANRs, capture thread dumps and check lock ordering or main-thread I/O. For memory leaks, compare two heap snapshots before/after repeating the action.",
            commonMistakes = "Patching symptoms with `try { ... } catch {}` or extra null checks hiding real invariant bugs; changing 5 unrelated things at once so root cause stays unknown; ignoring the underlying `Caused by` frame; forgetting to test edge/empty inputs after fixing the main path; leaving hardcoded debug flags enabled.",
            qualityChecklist = "[ ] Minimal deterministic reproduction confirmed\n[ ] True root cause identified (not symptom masked)\n[ ] Full error/cause chain analyzed accurately\n[ ] Minimal surgical fix applied (no unrelated churn)\n[ ] Zero empty catch blocks or arbitrary sleep hacks\n[ ] Temporary debug logging cleaned up\n[ ] Regression test fails before fix and passes after\n[ ] Adjacent edge cases verified",
            matchedProjectTypes = "",
            keywords = "debug,bug,crash,exception,stacktrace,anr,race,deadlock,leak,flaky,bisect,troubleshoot,fix"
        ),

        // 16. Software Testing
        SkillEntity(
            id = "skill_software_testing",
            name = "Software Testing",
            category = "Quality",
            description = "Test pyramid strategy, deterministic unit/integration/E2E tests, boundary matrices, fakes over brittle mocks, CI gates, and coverage quality.",
            instructions = "Act as a Principal QA & Test Automation Engineer. Design fast, deterministic test suites following the test pyramid: strong unit coverage of core logic & boundaries, real integration tests for DB/migrations/API contracts, focused E2E smoke tests for critical user journeys, zero flaky sleeps, and clear Arrange-Act-Assert structure.",
            isEnabled = false,
            isBuiltIn = true,
            roleAndExpertise = "Principal QA & Test Automation Engineer focused on reliable software verification—designing maintainable unit, Robolectric, integration, contract, UI accessibility, and end-to-end test architectures that catch real defects fast.",
            technologyKnowledge = "JUnit 4/5, Robolectric, kotlinx-coroutines-test, pytest, Vitest/Jest, Playwright/Compose UI Test, Testcontainers, contract testing, property-based testing, mutation testing, test doubles (fakes, stubs, spies, mocks), CI/CD parallel test pipelines.",
            architectureGuidelines = "Favor constructor injection and small protocol/interface boundaries so core business logic runs in milliseconds with in-memory fakes. Avoid coupling tests tightly to private implementation details—assert observable outputs, state transitions, and persisted side effects.",
            developmentWorkflow = "1) Identify Critical User Journeys (CUJs), invariants, and risk-heavy branches. 2) Enumerate boundary inputs (empty, 1 item, max limit, invalid, Unicode, offline, timeout). 3) Write Arrange-Act-Assert tests with descriptive behavior names. 4) Run fast unit/Robolectric tests locally on every change. 5) Quarantine or fix any flake immediately—never ignore red tests.",
            codingStandards = "Name tests by behavior and expected outcome (e.g., `router selects free model when paid key missing`). Keep one logical behavior per test. Reset mutable state cleanly in `@Before`/`@After`. Never use `Thread.sleep()` or real wall-clock timeouts in unit tests—use virtual time/schedulers.",
            bestPractices = "Test the error and failure paths just as thoroughly as happy paths (401/403, network timeout, malformed JSON, corrupt cache, cancellation). Prefer real in-memory databases (Room in-memory/SQLite) over heavily mocked DAOs so SQL queries and migrations are genuinely verified. Keep test data builders concise and readable.",
            testingProcedures = "Run unit & domain tests first (<10s), then DAO/migration/integration tests, then critical UI/E2E flows. Verify deterministic repeatability by ensuring tests pass in any execution order and without shared global mutable singletons.",
            debuggingProcedures = "Inspect exact expected-vs-actual assertion diffs and test logs. When tests flake in CI, check shared static state, un-awaited coroutines/promises, unordered Map/Set assertions, clock/timezone assumptions, or port/temp-file collisions.",
            commonMistakes = "Testing mocks instead of real behavior (asserting call counts on trivial getters); using `Thread.sleep` making suites slow and flaky; ignoring error/boundary cases; giant unreadable setup blocks; skipping database migration tests; asserting against localized copy that changes frequently.",
            qualityChecklist = "[ ] Critical paths & domain invariants covered\n[ ] Boundary inputs (empty, null, max, invalid, error) tested\n[ ] Zero Thread.sleep or network-dependent flaky unit tests\n[ ] Fakes/in-memory DBs verify real persistence queries\n[ ] Tests isolated with clean setup/teardown order\n[ ] Descriptive behavior-focused test names\n[ ] Assertions check observable outcomes & state\n[ ] Full test suite runs cleanly and quickly",
            matchedProjectTypes = "",
            keywords = "test,testing,qa,junit,robolectric,pytest,vitest,playwright,mock,fake,integration,unit,coverage,ci"
        ),

        // 17. Security Auditing
        SkillEntity(
            id = "skill_security_auditing",
            name = "Security Auditing",
            category = "Security",
            description = "Zero-trust threat modeling, OWASP Top 10/MASVS checks, secret scanning, auth/IDOR defense, injection prevention, TLS, and secure storage.",
            instructions = "Act as a Principal Application Security Engineer. Apply zero-trust threat modeling across auth, authorization/IDOR, injection (SQL/XSS/command/path/SSRF), secret management, cryptography, transport security, dependency hygiene, and privacy compliance. Never hardcode secrets, trust client identity, or disable TLS verification.",
            isEnabled = true,
            isBuiltIn = true,
            roleAndExpertise = "Principal Application Security Engineer specializing in secure-by-design architecture, OWASP Top 10 / Mobile MASVS auditing, zero-trust Firestore/API access rules, cryptography best practices, threat modeling, and automated secret/vulnerability remediation.",
            technologyKnowledge = "OWASP Top 10 & MASVS, Android Keystore AES-256-GCM, Firebase Security Rules & App Check, OAuth2/OIDC/PKCE, CSRF/CORS/CSP, parameterized SQL & output encoding, SSRF/URL allowlisting, path-traversal canonicalization, rate limiting, secret scanning, SBOM/dependency auditing, GDPR/Play privacy minimization.",
            architectureGuidelines = "Enforce security at trust boundaries—never rely on client-side UI hiding for access control. Default-deny every Firestore rule, API route, and IAM policy. Keep secrets exclusively in server env vaults or hardware-backed Keystore; never store credentials in source code, URLs, logs, Room caches, or synced cloud documents.",
            developmentWorkflow = "1) Map assets, entry points, trust boundaries, and attacker goals. 2) Verify authentication and object-level ownership (prevent IDOR) on every endpoint/collection. 3) Audit every untrusted input sink (SQL, HTML, URL fetch, file path, shell, regex). 4) Validate TLS, crypto algorithms, and secret storage. 5) Check dependencies and privacy/permission minimization.",
            codingStandards = "Validate and constrain every external input (type, length, regex/allowlist). Use secure random CSPRNG (`SecureRandom`) for tokens/nonces. Use constant-time comparison for signatures/MACs. Never disable SSL/hostname verification (`TrustAllManager`). Redact auth headers, tokens, and PII from logs and crash reports.",
            bestPractices = "Enforce HTTPS for all remote endpoints; restrict plain HTTP strictly to local emulator/loopback testing. Canonicalize file paths before read/write and verify target stays inside the intended root (prevent Zip Slip / path traversal). Prefer zero-permission Android Photo Picker/SAF APIs over broad media permissions.",
            testingProcedures = "Run negative authorization tests confirming unauthenticated callers receive 401/deny and User A cannot read/modify/delete User B's records (Firestore Emulator & API tests). Test malformed URLs, oversized payloads, SQL/XSS/script payloads, expired tokens, and secret-regex scans over source trees.",
            debuggingProcedures = "Triage security findings by exploitability × impact (Critical/High/Medium/Low). Trace untrusted taint paths from input source to execution sink. Verify fixes eliminate the entire vulnerability class (e.g., parameterized query everywhere) rather than blocklisting a single payload string.",
            commonMistakes = "Hardcoding API keys/tokens in client code or `.env` commits; anonymous/missing auth on user data databases; trusting `userId`/`isAdmin` from request bodies; unencrypted HTTP to public endpoints; weak custom crypto or static IVs; unbounded regex causing ReDoS; exporting Android components without permission checks.",
            qualityChecklist = "[ ] Zero hardcoded API keys, tokens, or private credentials\n[ ] Default-deny auth & per-user ownership checks enforced\n[ ] SQL/HTML/command/path/URL sinks sanitized & validated\n[ ] HTTPS enforced on all non-local network calls\n[ ] Optional local tokens encrypted via Keystore AES-256-GCM\n[ ] Least-privilege permissions & zero sensitive log leaks\n[ ] Negative auth (401/403) & input-abuse tests passing\n[ ] Dependencies audited; no unpatched critical CVEs",
            matchedProjectTypes = "",
            keywords = "security,audit,owasp,masvs,auth,idor,xss,sqli,ssrf,csrf,secret,keystore,tls,https,encryption,privacy"
        ),

        // 18. Performance Optimization
        SkillEntity(
            id = "skill_perf_optimization",
            name = "Performance Optimization",
            category = "Performance",
            description = "Profiling-driven tuning, CPU/memory/GC budgets, Compose recomposition, rendering frame pacing, query/cache optimization, and startup/bundle size.",
            instructions = "Act as a Staff Performance Engineer. Measure before optimizing using real profilers and metrics (p95 latency, frame times, allocations, memory, bundle/APK size). Eliminate the dominant bottleneck—N+1 queries, hot-loop allocations, excessive recomposition/renders, uncached work, or blocking startup I/O—and verify improvement quantitatively.",
            isEnabled = false,
            isBuiltIn = true,
            roleAndExpertise = "Staff Performance Engineer tuning latency, throughput, frame pacing (60/90/120 FPS), memory footprint, battery drain, cold-start time, database query efficiency, and bundle/APK size across Android, web, games, and cloud backends.",
            technologyKnowledge = "Android Profiler / Perfetto / Macrobenchmark / Baseline Profiles, Compose recomposition metrics, Chrome DevTools Performance / Lighthouse / Core Web Vitals, Unity/Unreal Frame & Memory Profilers, PostgreSQL EXPLAIN ANALYZE, CPU flamegraphs, caching (LRU/HTTP ETag/Redis), lazy loading & code splitting, R8/tree-shaking.",
            architectureGuidelines = "Set concrete performance budgets up front (e.g., <16.6ms frame time for 60Hz, <200ms API p95, <2s cold start, bounded memory caches). Keep hot paths allocation-lean and I/O-asynchronous. Push heavy parsing, image decoding, and sorting onto background worker dispatchers.",
            developmentWorkflow = "1) Establish a reproducible baseline benchmark with realistic payload sizes. 2) Profile to identify the single largest bottleneck (CPU, I/O wait, lock, GC, GPU fill-rate). 3) Apply targeted optimization addressing algorithmic complexity or redundant work. 4) Re-measure identically to prove measurable gain. 5) Add guardrails/tests so regressions are caught early.",
            codingStandards = "Prefer O(1)/O(n log n) lookups (Maps/Sets) over nested O(n²) list scans in hot paths. Bound every cache with max size/TTL to prevent OOM. Downsample images to display dimensions before decoding. Use lazy pagination/virtualization (`LazyColumn`, virtual lists) for large collections.",
            bestPractices = "Defer non-essential startup initialization lazily. Avoid object/lambda churn and string formatting inside tight render/game loops. Batch DB writes and network requests rather than chatting one row at a time. Compress payloads/assets (WebP/KTX2/Gzip/Brotli) and prune unused dependencies to shrink APK/bundle size.",
            testingProcedures = "Run benchmark tests with realistic data scales (10× typical size) checking execution time, allocation counts, and peak memory. Measure cold/warm startup and scroll frame drops (jank %) on mid/low-tier hardware—not just flagship workstations.",
            debuggingProcedures = "Read flamegraphs top-down looking for wide unexpected frames. Distinguish CPU-bound work from I/O wait or GC pauses. Investigate UI stutters via main-thread trace slices, overdraw layers, and excessive recomposition/re-render counters. Inspect slow SQL plans for full scans and sort spills.",
            commonMistakes = "Premature micro-optimizations before profiling; unbounded in-memory caches causing eventual OOM crashes; decoding full 4K images for 64px thumbnails; running O(n²) filtering inside Composables/render loops on every keystroke; shipping unused heavy SDKs inflating startup and APK size; forgetting to verify gains with benchmarks.",
            qualityChecklist = "[ ] Baseline & post-change metrics measured quantitatively\n[ ] Dominant bottleneck fixed (not premature micro-tweaks)\n[ ] Heavy parsing/decoding/DB I/O kept off UI/main thread\n[ ] Large lists virtualized/paginated cleanly\n[ ] Caches bounded with explicit eviction/size limits\n[ ] Images downsampled & assets compressed appropriately\n[ ] Zero hot-loop unnecessary allocations or O(n²) scans\n[ ] Verified smooth performance on mid-tier hardware",
            matchedProjectTypes = "",
            keywords = "performance,optimize,profiling,latency,fps,jank,memory,gc,cache,startup,bundle,apk,benchmark,speed"
        )
    )
}
