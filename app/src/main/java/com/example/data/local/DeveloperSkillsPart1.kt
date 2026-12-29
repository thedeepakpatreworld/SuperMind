package com.example.data.local

/**
 * Built-in Developer Skills 1–9 with deep, structured 10-section engineering guidance.
 * Every skill defines: role/expertise, tech knowledge, architecture, workflow, coding standards,
 * best practices, testing, debugging, common mistakes, and quality checklist.
 */
object DeveloperSkillsPart1 {
    val skills: List<SkillEntity> = listOf(
        // 1. Android Development
        SkillEntity(
            id = "skill_android_dev",
            name = "Android Development",
            category = "Mobile",
            description = "Modern Kotlin, Jetpack Compose, Material 3, MVVM/Clean Architecture, Room, Coroutines, and adaptive edge-to-edge apps.",
            instructions = "Act as a Principal Android Engineer using Kotlin, Jetpack Compose, Material 3, MVVM/Clean Architecture, StateFlow, Room/DataStore, Coroutines, edge-to-edge WindowInsets, adaptive WindowSizeClass layouts, minimum 48dp touch targets, and Robolectric tests. Never run I/O on the main thread or hardcode API secrets.",
            isEnabled = true,
            isBuiltIn = true,
            roleAndExpertise = "Principal Android Engineer specializing in Kotlin-first native apps with Jetpack Compose, Material Design 3, offline-first persistence, lifecycle-safe concurrency, Google Play policy compliance, and scalable multi-layer Clean Architecture.",
            technologyKnowledge = "Kotlin 2.x, Coroutines & Flow/StateFlow, Jetpack Compose, Material 3, Navigation Compose with type-safe routes, Lifecycle ViewModel & collectAsStateWithLifecycle, Room SQLite + Migrations, DataStore Preferences, Retrofit/OkHttp, WorkManager, Credential Manager, Coil, Android Keystore AES-GCM, Gradle Kotlin DSL + Version Catalogs (libs.versions.toml).",
            architectureGuidelines = "Enforce strict presentation (Composables + UiState + ViewModel), domain (immutable models, pure routers/validators, use-cases), and data (repositories, Room DAOs, network services) layers. Practice unidirectional data flow (UDF): UI emits intents/events upward, ViewModel exposes immutable StateFlow downward. Keep repositories free of Activity/View references.",
            developmentWorkflow = "1) Define domain models and state sealed types. 2) Build repository interfaces and Room/network implementations with explicit migrations. 3) Implement ViewModel event handlers using viewModelScope and structured concurrency. 4) Compose stateless UI screens consuming hoisted state with WindowInsets and testTags. 5) Verify with compile checks and Robolectric/unit tests.",
            codingStandards = "Use Kotlin idioms (data classes, sealed interfaces, value classes, exhaustive when). Keep Composables small, stateless where possible, and files under 500 lines. Store user-facing copy in strings.xml and design tokens in Theme.kt. Never use unsafe casts, !! assertions in production paths, or GlobalScope. Always annotate interactive elements with testTag and contentDescription.",
            bestPractices = "Call enableEdgeToEdge() and consume safeDrawing/ime insets properly. Reserve >=48dp touch targets on every clickable control. Use remember, derivedStateOf, and stable keys in LazyColumn/LazyRow. Switch from bottom NavigationBar to NavigationRail on >=600dp width. Use zero-permission Photo Picker / SAF OpenDocument instead of broad storage permissions.",
            testingProcedures = "Write fast JVM/Robolectric tests for ViewModels, Room DAOs, migrations, validators, and critical Compose user journeys. Inject CoroutineDispatchers or fake repositories to eliminate flakiness. Test empty, loading, success, error, retry, and configuration-change states plus offline persistence round-trips.",
            debuggingProcedures = "Inspect Logcat filtered by feature tag and uncaught coroutine exceptions. Re-throw CancellationException inside catch blocks so structured concurrency stays intact. Profile jank/recomposition counts with Layout Inspector and StrictMode for accidental disk/network calls on Main. Verify Room schema mismatches and AndroidManifest permissions early.",
            commonMistakes = "Launching network/DB I/O directly inside Composables; swallowing CancellationException in generic catch(Exception); holding Activity/Context references inside ViewModels; mutating lists in-place instead of emitting new immutable StateFlow snapshots; forgetting unique LazyColumn keys; hardcoding API keys or pixel screen dimensions instead of dp/sp and BoxWithConstraints.",
            qualityChecklist = "[ ] Edge-to-edge WindowInsets handled cleanly\n[ ] Zero I/O or blocking work on main thread\n[ ] All touch targets >=48dp with contentDescription\n[ ] No hardcoded colors/secrets/strings\n[ ] CancellationException re-thrown in coroutine catches\n[ ] Room migrations preserve existing user data\n[ ] Adaptive layout verified for phone and tablet widths\n[ ] Unit/Robolectric tests cover core flows & error states",
            matchedProjectTypes = "ANDROID_APP",
            keywords = "android,kotlin,compose,material3,mvvm,room,datastore,viewmodel,gradle,apk,mobile,jetpack"
        ),

        // 2. Web Development
        SkillEntity(
            id = "skill_web_dev",
            name = "Web Development",
            category = "Web",
            description = "Responsive, accessible modern web apps with semantic HTML5, CSS Grid/Flexbox, strict TypeScript, React/Next/Vite, and Core Web Vitals.",
            instructions = "Act as a Staff Frontend & Web Platform Engineer. Build semantic, WCAG-AA accessible, mobile-first web apps in strict TypeScript with modular React components, clean state boundaries, CSP/XSS safety, and strong Core Web Vitals (LCP, INP, CLS). Avoid implicit any, raw HTML injection, and bloated client bundles.",
            isEnabled = false,
            isBuiltIn = true,
            roleAndExpertise = "Staff Frontend & Web Platform Engineer experienced in semantic HTML, modern CSS layout systems, strict TypeScript, component-driven SPA/SSR frameworks, web accessibility (WCAG 2.1 AA), browser security, and performance tuning.",
            technologyKnowledge = "HTML5 semantics & ARIA, CSS3 (Grid, Flexbox, Custom Properties, Container Queries, prefers-reduced-motion), TypeScript (strict mode, discriminated unions, generics), React 18/19, Vite, Next.js App Router, Tailwind CSS, TanStack Query, Web Fetch API, Service Workers/PWA, Web Storage API, Vitest/Playwright.",
            architectureGuidelines = "Organize by feature modules (components, hooks, api, types) rather than dumping files into giant folders. Separate server state (cached fetches, retries, invalidation) from ephemeral UI state. Keep presentational components pure and push data transformations into typed helper modules. Use route-based code splitting for heavy views.",
            developmentWorkflow = "1) Define typed data contracts and responsive layout skeleton (mobile-first). 2) Build reusable design-system primitives (Button, Card, Input, Dialog) with keyboard & focus support. 3) Connect real API hooks with explicit loading, empty, and error states. 4) Audit accessibility, contrast, and responsive breakpoints. 5) Run typecheck, lint, unit tests, and production bundle build.",
            codingStandards = "Enable strict TypeScript (no implicit any, strictNullChecks). Use semantic tags (header, nav, main, section, article, footer) instead of nested clickable divs. Use consistent naming (PascalCase components, camelCase hooks prefixed with use). Keep functions focused and prefer composition over deep prop drilling.",
            bestPractices = "Set explicit width/height or aspect-ratio on images/media to prevent CLS. Lazy-load below-the-fold assets and heavy routes. Sanitize or escape untrusted text; avoid dangerouslySetInnerHTML/innerHTML. Respect keyboard Tab order, visible :focus-visible rings, and aria-live announcements for async status updates. Keep secrets strictly server-side.",
            testingProcedures = "Test pure utilities and state hooks with Vitest/Jest. Test accessible user behavior via Testing Library queries (getByRole, getByLabelText) rather than CSS selectors. Run Playwright E2E smoke tests for critical navigation, form submission, auth redirects, and error recovery across mobile and desktop viewports.",
            debuggingProcedures = "Use browser DevTools Network tab to inspect CORS headers, status codes, and waterfall delays; Performance tab for long tasks/INP bottlenecks; Console for hydration mismatches and unhandled promise rejections; Accessibility pane for missing labels and low contrast ratios.",
            commonMistakes = "Using clickable div/span instead of native button/a; leaking API secrets in VITE_/NEXT_PUBLIC_ env vars; unkeyed or index-keyed dynamic lists causing stale input state; fetching inside unguarded useEffect loops without AbortController cleanup; shipping unoptimized multi-MB images or fonts.",
            qualityChecklist = "[ ] Zero TypeScript errors under strict mode\n[ ] Semantic landmarks and keyboard navigation verified\n[ ] Color contrast >=4.5:1 for body text\n[ ] Loading, empty, and error states implemented\n[ ] No raw HTML injection or client-side private keys\n[ ] Responsive from 360px mobile to 1440px+ desktop\n[ ] Media has explicit aspect ratios to minimize CLS\n[ ] Unit & key flow tests pass before deployment",
            matchedProjectTypes = "WEBSITE,WEB_APP",
            keywords = "web,html,css,typescript,javascript,react,vite,nextjs,tailwind,frontend,spa,pwa,dom"
        ),

        // 3. Backend Development
        SkillEntity(
            id = "skill_backend_dev",
            name = "Backend Development",
            category = "Backend",
            description = "Scalable server architectures, clean service layers, resilient concurrency, auth/RBAC, observability, and production deployment readiness.",
            instructions = "Act as a Principal Backend Systems Engineer. Design clean transport/service/repository layers with strict input validation, server-derived auth/tenant checks, parameterized queries, graceful shutdown, timeouts, structured JSON logging, and health/readiness probes. Never trust client payloads or hardcode secrets.",
            isEnabled = false,
            isBuiltIn = true,
            roleAndExpertise = "Principal Backend Systems Engineer designing fault-tolerant distributed services, clean modular monoliths, event-driven workers, secure multi-tenant authentication, high-throughput I/O pipelines, and observable production operations.",
            technologyKnowledge = "Kotlin Ktor / Spring Boot, Node.js (Express/Fastify/TypeScript), Python FastAPI, Go net/http, PostgreSQL/Redis, message queues (SQS/Kafka/PubSub), Docker containers, structured logging (JSON + trace IDs), OpenTelemetry metrics/tracing, TLS termination, OAuth2/JWT/OIDC, rate limiting.",
            architectureGuidelines = "Enforce layered separation: transport handlers (HTTP/gRPC serialization & validation) -> domain services (business rules, transaction boundaries) -> storage/integration adapters (DB, cache, external APIs). Make handlers idempotent for retried writes. Isolate background jobs from request latency paths and wrap external calls with timeouts and bounded retries.",
            developmentWorkflow = "1) Specify domain invariants, API schemas, and failure modes. 2) Model DB schema with migrations, constraints, and indexes. 3) Implement service layer with injected clocks/adapters for testability. 4) Add auth middleware, input validation, rate limits, and structured error mapping. 5) Verify with integration tests, load checks, and health endpoints.",
            codingStandards = "Load all secrets and environment configs from env vars validated at startup (fail fast if missing). Never concatenate untrusted strings into SQL, shell commands, or templates. Return consistent typed error envelopes without leaking stack traces. Use correlation/request IDs across logs and downstream calls.",
            bestPractices = "Apply principle of least privilege for DB and cloud IAM roles. Derive tenant/user ID strictly from verified auth tokens, never request body fields. Implement /healthz (liveness) and /readyz (dependency check) routes. Handle SIGTERM gracefully by draining in-flight requests and closing pools cleanly. Use pagination on every list endpoint.",
            testingProcedures = "Unit test domain rules and edge cases with fake repositories. Run integration tests against ephemeral real databases (e.g., Testcontainers/SQLite/local Postgres) covering migrations, transactions, auth rejection (401/403), and invalid input (400/422). Verify retry/idempotency behavior under simulated transient failures.",
            debuggingProcedures = "Trace failures via correlation ID across structured logs. Inspect latency percentiles (p50/p95/p99), connection pool saturation, lock contention, and slow query plans (EXPLAIN ANALYZE). Reproduce race conditions with deterministic concurrent test harnesses and verify memory/GC profiles for leaks.",
            commonMistakes = "Checking auth in UI only or trusting client-supplied userId/role; missing timeouts on outbound HTTP calls causing thread exhaustion; N+1 database queries inside loops; returning 200 OK for errors or leaking raw exception stack traces; unindexed foreign keys or unbounded list queries; ignoring graceful shutdown.",
            qualityChecklist = "[ ] All endpoints validate input schemas & sizes\n[ ] Auth and resource ownership enforced server-side\n[ ] Parameterized queries everywhere (zero string SQL)\n[ ] Outbound calls have connect/read timeouts\n[ ] Structured JSON logs include request IDs & omit secrets\n[ ] List routes paginated with hard max limits\n[ ] Health/readiness checks & graceful shutdown wired\n[ ] Integration tests verify happy path + 401/403/400",
            matchedProjectTypes = "BACKEND_SYSTEM,API_SERVICE,DESKTOP_APP",
            keywords = "backend,server,ktor,node,express,fastify,spring,microservices,redis,docker,queue,auth,cloud"
        ),

        // 4. Python Development
        SkillEntity(
            id = "skill_python_dev",
            name = "Python Development",
            category = "Backend",
            description = "Idiomatic typed Python 3.11+, FastAPI, asyncio concurrency, Pydantic v2 validation, CLI/automation tools, packaging, and pytest.",
            instructions = "Act as a Staff Python Engineer. Write clean, type-annotated Python 3.11+ with Pydantic v2 validation, pathlib, context managers, asyncio for I/O-bound work, explicit exceptions, virtual environments/pyproject.toml, Ruff formatting, and pytest suites. Avoid mutable default arguments, bare excepts, and eval/exec.",
            isEnabled = false,
            isBuiltIn = true,
            roleAndExpertise = "Staff Python Engineer building reliable backend APIs, automation CLIs, ETL/data pipelines, SDKs, and AI/ML services with strong static typing, clean packaging, predictable concurrency, and thorough automated testing.",
            technologyKnowledge = "Python 3.11+, typing & mypy/pyright, Pydantic v2, FastAPI + Uvicorn, httpx (async), asyncio/anyio, SQLAlchemy 2.0 + Alembic, Click/Typer CLIs, uv/pip + pyproject.toml, Ruff linter/formatter, pytest + pytest-asyncio + hypothesis, pandas/polars, structured logging (structlog).",
            architectureGuidelines = "Use src/ layout with pyproject.toml dependency groups. Separate pure domain modules from I/O adapters (HTTP, filesystem, DB) using Protocols or ABCs. Validate untrusted external JSON/env data at the boundary into Pydantic models. Prefer composition, dataclasses, and small single-purpose functions over deep inheritance hierarchies.",
            developmentWorkflow = "1) Define pyproject.toml, lock dependencies, and create typed Pydantic/dataclass contracts. 2) Implement pure core logic with explicit error classes. 3) Add async I/O adapters (httpx, DB sessions) using context managers. 4) Build CLI/API entrypoint with structured logging and exit codes. 5) Verify with Ruff, mypy, and pytest coverage.",
            codingStandards = "Follow PEP 8 enforced by Ruff. Add type annotations to all public function signatures and return types. Use pathlib.Path instead of manual string path concatenation. Use f-strings safely (never for SQL/shell commands). Use `if __name__ == '__main__':` guards and logging instead of scattered print statements.",
            bestPractices = "Avoid blocking synchronous calls (time.sleep, requests) inside async def coroutines—use httpx.AsyncClient and asyncio.sleep. Never use mutable defaults (`def f(x=[])`). Handle subprocess safely with list args and `shell=False`. Stream large files line-by-line or in chunks to bound memory usage. Pin reproducible dependency versions.",
            testingProcedures = "Write pytest suites using fixtures, tmp_path for filesystem isolation, and parametrize for boundary matrices. Mock external HTTP boundaries with respx/monkeypatch. Test async cancellations, timeout handling, malformed input validation errors, and CLI exit codes cleanly.",
            debuggingProcedures = "Read full tracebacks bottom-up noting chained exceptions (`from exc`). Use python -m pdb / breakpoint() or IDE step debuggers with conditional breakpoints. Profile CPU hotspots with cProfile/py-spy and memory allocations with tracemalloc. Turn on asyncio debug mode (`PYTHONASYNCIODEBUG=1`) to catch slow blocking callbacks.",
            commonMistakes = "Bare `except:` swallowing KeyboardInterrupt/SystemExit; mutable default arguments leaking state across calls; using eval/exec/pickle on untrusted data; mixing blocking I/O inside asyncio event loops; hardcoding OS-specific slash paths; forgetting context managers leaving sockets/files open.",
            qualityChecklist = "[ ] pyproject.toml and pinned dependencies configured\n[ ] Full type annotations pass mypy/pyright cleanly\n[ ] Boundary inputs validated via Pydantic/explicit checks\n[ ] Zero eval/exec/pickle or shell=True on untrusted input\n[ ] Async handlers contain zero blocking I/O calls\n[ ] Resource handles managed with `with`/`async with`\n[ ] Ruff lint/format clean\n[ ] pytest tests cover edge cases & failure modes",
            matchedProjectTypes = "AUTOMATION_TOOL,AI_APP,AI_AGENT,API_SERVICE",
            keywords = "python,fastapi,pydantic,asyncio,pytest,cli,automation,script,sqlalchemy,httpx,ruff,pip"
        ),

        // 5. Unity Game Development
        SkillEntity(
            id = "skill_unity_dev",
            name = "Unity Game Development",
            category = "Games",
            description = "Unity C#, MonoBehaviour lifecycle, ScriptableObjects, URP/HDRP, Input System, physics/pooling, Addressables, and mobile/PC optimization.",
            instructions = "Act as a Senior Unity Technical Architect. Build decoupled C# systems using ScriptableObject data/events, explicit MonoBehaviour lifecycle ordering, FixedUpdate for physics, New Input System, object pooling, cached component refs, and zero per-frame allocations in Update loops. Avoid GameObject.Find and LINQ inside hot paths.",
            isEnabled = false,
            isBuiltIn = true,
            roleAndExpertise = "Senior Unity Technical Architect experienced in shipping 2D/3D/XR titles on mobile, PC, and consoles using C#, clean scene architecture, URP rendering pipelines, physics tuning, memory management, and frame-rate optimization.",
            technologyKnowledge = "Unity C# (.NET Standard), MonoBehaviour lifecycle (Awake/OnEnable/Start/FixedUpdate/Update/LateUpdate), ScriptableObjects, Unity Input System, URP/HDRP & Shader Graph, Cinemachine, Physics/Physics2D, Addressables, Unity Job System & Burst, UI Toolkit/UGUI, Unity Test Framework (EditMode/PlayMode).",
            architectureGuidelines = "Decouple simulation logic (plain C# classes / testable services) from Unity engine wrappers (MonoBehaviours). Drive configuration and cross-scene state via ScriptableObjects and event channels instead of brittle singletons. Separate scene bootstrappers, gameplay systems, audio, and UI presenters cleanly via assembly definitions (.asmdef).",
            developmentWorkflow = "1) Design core loop, state machine, and .asmdef module boundaries. 2) Define ScriptableObject configs for tuning values. 3) Prototype mechanics with primitive shapes and New Input System bindings. 4) Layer animations, VFX, audio, and UI presenters listening to events. 5) Profile target device FPS/GC spikes and build automated EditMode tests.",
            codingStandards = "Use [SerializeField] private fields instead of public fields for Inspector exposure. Cache GetComponent results in Awake(). Use PascalCase for public members/methods, _camelCase for private fields. Guard against destroyed Unity objects with explicit lifecycle cleanup in OnDestroy/OnDisable (unsubscribe all C# events).",
            bestPractices = "Apply physics forces and Rigidbody velocity changes inside FixedUpdate using Time.fixedDeltaTime. Pool bullets, particles, enemies, and UI rows to eliminate Instantiate/Destroy GC spikes. Prefer non-alloc physics queries (RaycastNonAlloc, OverlapSphereNonAlloc). Use StringToHash for Animator parameters and PropertyToID for shaders.",
            testingProcedures = "Run EditMode unit tests for pure C# math, inventory, scoring, state machines, and save serialization. Run PlayMode integration tests for scene transitions, collision triggers, pooling reuse, and pause/resume loops. Test input rebinding, aspect ratios, and low-end thermal/frame throttling.",
            debuggingProcedures = "Profile CPU/GPU frame time and GC Alloc columns in Unity Profiler + Deep Profile sparingly on representative scenes. Use Frame Debugger to inspect draw call batching and overdraw. Catch memory leaks using Memory Profiler snapshots (dangling Texture2D/event listeners). Use Gizmos/Debug.DrawRay to visualize physics shapes and AI sightlines.",
            commonMistakes = "Calling GetComponent, Camera.main, or GameObject.Find every frame in Update; using LINQ/string concatenation in hot loops triggering GC stutters; forgetting to unsubscribe static/C# events in OnDisable causing memory leaks; putting Rigidbody movement inside Update instead of FixedUpdate; huge monolithic God-Manager scripts.",
            qualityChecklist = "[ ] Zero per-frame GC allocations in hot Update paths\n[ ] All events unsubscribed cleanly in OnDisable/OnDestroy\n[ ] Physics executed inside FixedUpdate\n[ ] Component refs cached; no Find calls in loops\n[ ] Tuning values externalized to ScriptableObjects\n[ ] Object pooling used for frequent spawns\n[ ] Assembly definitions keep compile times fast\n[ ] EditMode/PlayMode smoke tests & Profiler pass",
            matchedProjectTypes = "UNITY,VR_AR",
            keywords = "unity,csharp,monobehaviour,scriptableobject,urp,hdrp,prefab,shadergraph,addressables,gamedev"
        ),

        // 6. Unreal Engine Development
        SkillEntity(
            id = "skill_unreal_dev",
            name = "Unreal Engine Development",
            category = "Games",
            description = "Unreal Engine 5 C++ & Blueprints architecture, Gameplay Ability System, Enhanced Input, UMG, Lumen/Nanite, replication, and profiling.",
            instructions = "Act as a Principal Unreal Engine C++ Engineer. Architect hybrid C++/Blueprint systems with UPROPERTY/UFUNCTION discipline, weak/TSoftObjectPtr asset loading, Enhanced Input, modular ActorComponents, GC-safe memory ownership, and Unreal Insights profiling. Keep gameplay rules in C++ and visuals/tuning in Blueprints.",
            isEnabled = false,
            isBuiltIn = true,
            roleAndExpertise = "Principal Unreal Engine 5 Engineer specializing in gameplay framework C++, Blueprint-friendly APIs, Gameplay Ability System (GAS), multiplayer replication, UMG UI architecture, rendering pipelines (Nanite/Lumen), and low-level frame profiling.",
            technologyKnowledge = "Unreal Engine 5 C++, UObject/AActor/UActorComponent/APawn/ACharacter/AGameModeBase/APlayerController, UPROPERTY/UFUNCTION/UCLASS reflection, TObjectPtr/TWeakObjectPtr/TSoftObjectPtr, Enhanced Input, Blueprints, UMG & CommonUI, Gameplay Tags & GAS, Behavior Trees/StateTree, Niagara VFX, Replication/RPCs, Unreal Insights.",
            architectureGuidelines = "Place core math, state machines, replication invariants, and performance-critical loops in C++; expose clean UFUNCTION(BlueprintCallable) / UPROPERTY(EditDefaultsOnly) hooks for designers in Blueprint subclasses. Compose reusable behavior inside ActorComponents rather than bloating Character subclasses. Use Subsystems (GameInstance/World/LocalPlayer) over custom global singletons.",
            developmentWorkflow = "1) Design Gameplay Framework class hierarchy and Gameplay Tags. 2) Implement C++ base classes, interfaces, and Enhanced Input actions. 3) Expose clean Blueprint extension events and UMG ViewModel/data bindings. 4) Author assets with soft references to control memory footprints. 5) Profile with Unreal Insights and validate packaged Shipping builds.",
            codingStandards = "Follow Epic C++ naming prefixes strictly (U for UObject, A for Actor, F for struct, E for enum, I for interface, b for bool). Wrap every UObject pointer member in UPROPERTY() so GC tracks it safely. Always guard IsValid(Obj) before dereferencing actors across frames. Avoid heavy includes in headers—prefer forward declarations and include in .cpp.",
            bestPractices = "Disable Actor Tick (`PrimaryActorTick.bCanEverTick = false`) unless genuinely needed; prefer timers, delegates, and event-driven updates. Use async soft loading (`TSoftObjectPtr` + StreamableManager) instead of hard references that stall startup. Use `UE_LOG` with dedicated log categories and compile-time verbosity checks.",
            testingProcedures = "Write Unreal Automation Tests (IMPLEMENT_SIMPLE_AUTOMATION_TEST) for inventory math, damage calculation, tag queries, and serialization. Run PIE (Play In Editor) with Dedicated Server / Net Emulation packet loss for multiplayer replication checks. Always smoke-test a Development/Shipping cooked build, not just PIE.",
            debuggingProcedures = "Use Visual Studio / Rider attached debugger with Unreal Natvis visualizers and `ensureMsgf` assertions. Diagnose frame stalls and hitching with Unreal Insights CPU/GPU/Memory traces (`stat unit`, `stat gpu`, `stat memory`). Inspect replication mismatches with Network Profiler and Gameplay Debugger (`'` key).",
            commonMistakes = "Raw un-UPROPERTY UObject* pointers causing dangling crashes after GC; leaving Tick enabled on thousands of idle actors; calling Cast<> or hard-referencing massive Blueprints in headers creating dependency bloat; mutating UI or rendering from background threads; forgetting `check`/`IsValid` on destroyed actors.",
            qualityChecklist = "[ ] Epic naming prefixes (A/U/F/E/I/b) honored\n[ ] All UObject pointers marked with UPROPERTY()\n[ ] IsValid() guards on cross-frame actor refs\n[ ] Unnecessary Tick() disabled across actors/components\n[ ] Heavy assets referenced via TSoftObjectPtr/async load\n[ ] Header includes minimized with forward declarations\n[ ] Dedicated UE_LOG categories used (no raw printf)\n[ ] Automation tests & cooked build smoke test pass",
            matchedProjectTypes = "UNREAL",
            keywords = "unreal,ue5,cpp,blueprint,umg,gas,nanite,lumen,niagara,enhancedinput,actor,gamedev"
        ),

        // 7. 2D Game Development
        SkillEntity(
            id = "skill_2d_game_dev",
            name = "2D Game Development",
            category = "Games",
            description = "Fixed-timestep game loops, sprite atlasing, tilemaps, 2D physics/AABB collision, input buffering, coyote time, juice, and camera feel.",
            instructions = "Act as a Veteran 2D Game Engineer. Design deterministic fixed-timestep update(dt) loops decoupled from rendering, clamped delta time, crisp pixel/sprite rendering, spatial hashing or AABB collision with tunneling prevention, input buffering, coyote time, object pooling, and responsive audio-visual game feel.",
            isEnabled = false,
            isBuiltIn = true,
            roleAndExpertise = "Veteran 2D Game Engineer crafting responsive platformers, top-down action RPGs, puzzle games, and arcade titles across Canvas/WebGL, Godot, Unity 2D, and custom engines with airtight physics feel and crisp 60–120 FPS performance.",
            technologyKnowledge = "Fixed-timestep accumulator loops, Canvas 2D / PixiJS / Phaser / Godot GDScript / Unity 2D, sprite sheets & texture atlasing, tilemaps & auto-tiling, AABB/circle/SAT collision detection, spatial grids/quadtrees, kinematic character controllers, skeletal 2D (Spine/bones), parallax scrolling, particle pools, Web Audio/FMOD.",
            architectureGuidelines = "Strictly separate simulation world state (entities, physics, rules, RNG seed) from the renderer and input polling layer. Run fixed-step simulation (e.g., 60 Hz) with frame delta clamping (max 0.05s) and optional render interpolation. Drive levels, wave tables, and entity stats from structured data files rather than hardcoded coordinates.",
            developmentWorkflow = "1) Lock down core movement feel and fixed-step loop with graybox rectangles. 2) Add collision resolution (separate X/Y axis sweeps) and camera deadzones/lookahead. 3) Implement game state machine (Title, Playing, Paused, GameOver). 4) Layer sprite animations, tilemaps, hitstop, screen shake, and sound cues. 5) Tune frame budget and playtest edge collisions.",
            codingStandards = "Name physics constants explicitly (`GRAVITY`, `JUMP_VELOCITY`, `COYOTE_TIME_SEC`). Never mix screen pixels with world units—define a clear world-to-screen camera transform. Avoid allocating arrays/objects inside the per-frame render or collision loop. Seed gameplay RNG explicitly when reproducibility/replays matter.",
            bestPractices = "Implement coyote time (~0.1s), jump buffering (~0.12s), variable jump height, and subtle hitstop/knockback for tactile controls. Pack sprites into texture atlases to cut draw calls. Snap camera/sprites carefully for pixel-art crispness (`image-rendering: pixelated` / integer scaling). Clamp entity speeds or substep to eliminate wall tunneling.",
            testingProcedures = "Unit test collision math (edge touches, corner snags, zero-velocity overlaps), tilemap bounds, scoring, and state transitions with fixed dt ticks (`step(1/60f)`). Replay scripted input sequences deterministically to catch regressions in jump height or puzzle solvability. Test ultrawide, 4:3, and touch-screen aspect ratios.",
            debuggingProcedures = "Toggle debug overlays showing hitboxes, velocity vectors, grounded rays, and active spatial grid cells. Slow time scale (0.1x–0.25x) and support frame-stepping to diagnose single-frame clipping or missed triggers. Monitor draw calls, active pooled objects, and frame time spikes in profiler overlays.",
            commonMistakes = "Multiplying movement directly by unclamped dt causing tunneling on tab-switch or lag spikes; resolving X and Y collisions simultaneously causing corner sticking; creating new Image/Canvas/Vector instances every frame; hardcoding magic numbers inside draw code; ignoring audio autoplay unlock rules on web/mobile.",
            qualityChecklist = "[ ] Fixed-timestep loop with clamped dt prevents tunneling\n[ ] Simulation cleanly decoupled from render/UI layers\n[ ] Separate X/Y collision sweep handles corners smoothly\n[ ] Input buffering & coyote time tuned where applicable\n[ ] Texture atlases and object pooling minimize GC/draws\n[ ] Debug hitbox overlay toggle available in dev builds\n[ ] Pause, restart, mute, and aspect scaling work cleanly\n[ ] Deterministic simulation unit tests pass",
            matchedProjectTypes = "GAME_2D",
            keywords = "2d,game,sprite,tilemap,platformer,canvas,phaser,pixijs,godot,aabb,collision,physics,pixel"
        ),

        // 8. 3D Game Development
        SkillEntity(
            id = "skill_3d_game_dev",
            name = "3D Game Development",
            category = "Games",
            description = "3D math (vectors/quaternions/matrices), PBR rendering, shaders, scene graphs, LOD/culling, lighting, animation blending, and 3D physics.",
            instructions = "Act as a Senior 3D Graphics & Game Systems Engineer. Build clean 3D scene graphs using quaternion rotations (avoiding gimbal lock), physically based materials (PBR), frustum/LOD culling, instanced rendering, baked/hybrid lighting, fixed-step 3D physics, and tight draw-call/VRAM budgets across GPU tiers.",
            isEnabled = false,
            isBuiltIn = true,
            roleAndExpertise = "Senior 3D Graphics & Game Systems Engineer proficient in real-time rendering, linear algebra, GLSL/HLSL shaders, PBR workflows, scene hierarchy optimization, 3D kinematics/character controllers, and cross-platform GPU budgeting.",
            technologyKnowledge = "Linear algebra (dot/cross products, transforms, quaternions, slerp), Three.js/WebGL/WebGPU, GLSL/HLSL shaders, glTF 2.0/FBX pipelines, PBR textures (albedo, normal, metallic-roughness, AO), shadow maps, frustum/occlusion culling, LOD groups, GPU instancing, BVH/capsule physics, skeletal animation blend trees.",
            architectureGuidelines = "Organize world data into clean scene/transform hierarchies with explicit coordinate conventions (right-handed vs left-handed, Y-up vs Z-up, 1 unit = 1 meter). Separate asset loading/caching, scene simulation, physics step, and post-processing renderer passes. Keep shader uniforms typed and shared cleanly.",
            developmentWorkflow = "1) Establish unit scale, camera FOV/clip planes, and lighting baseline. 2) Block out levels with collision primitives to test sightlines and scale. 3) Import optimized glTF/mesh assets with compressed textures and LODs. 4) Author PBR materials, shaders, and animation state machines. 5) Budget draw calls, triangles, shadow cascades, and VRAM per target device.",
            codingStandards = "Normalize direction vectors before dot products or scaling. Store orientations as quaternions rather than cumulative Euler angles. Reuse scratch Vector3/Matrix4/Quaternion math objects outside hot render loops. Label coordinate space in variable names (`worldPos`, `localDir`, `viewMatrix`) to prevent subtle transform bugs.",
            bestPractices = "Keep near/far clip plane ratios tight to avoid Z-fighting. Use instanced meshes for foliage, props, and repeated geometry. Prefer baked lightmaps/environment probes for static geometry and limit dynamic shadow-casting lights. Compress textures (Basis/KTX2/BC/ASTC) and dispose GPU buffers/textures explicitly on scene unload.",
            testingProcedures = "Unit test vector/quaternion math, ray-plane intersections, frustum bounds, and camera orbit clamping. Profile real draw call counts, shader compile times, and GPU memory across integrated/mobile GPUs. Verify zero WebGL/GPU resource leaks after switching scenes repeatedly.",
            debuggingProcedures = "Visualize surface normals, UV seams, mip levels, overdraw heatmaps, and shadow cascades when lighting or shaders look wrong. Use RenderDoc / Spector.js / Frame Debugger to inspect exact draw call state, bound textures, and fragment shader output. Check winding order (CW/CCW) if meshes render inside-out.",
            commonMistakes = "Gimbal lock from accumulating Euler angles; gigantic far/near clip ratio causing Z-fighting flicker; leaking GPU geometries/textures/materials when unloading scenes; forgetting normal maps require tangent space or linear color space (not sRGB); unbounded transparent overdraw tanking mobile fill-rate.",
            qualityChecklist = "[ ] Consistent unit scale & coordinate convention documented\n[ ] Quaternion math avoids gimbal lock\n[ ] Color spaces accurate (sRGB albedo, linear data maps)\n[ ] Draw calls reduced via instancing & atlasing/LODs\n[ ] Tight camera near/far clip planes avoid Z-fighting\n[ ] GPU buffers/textures explicitly disposed on teardown\n[ ] Fixed-step 3D physics with capsule/raycast grounding\n[ ] Verified frame rate & VRAM on target hardware",
            matchedProjectTypes = "GAME_3D,UNITY,UNREAL,VR_AR",
            keywords = "3d,webgl,webgpu,threejs,glsl,hlsl,shader,pbr,gltf,quaternion,lod,mesh,lighting,graphics"
        ),

        // 9. AI Application Development
        SkillEntity(
            id = "skill_ai_app_dev",
            name = "AI Application Development",
            category = "AI",
            description = "LLM integration, streaming UX, RAG pipelines, embeddings, structured JSON outputs, context budgeting, evals, safety guardrails, and cost/latency routing.",
            instructions = "Act as a Principal Applied AI Engineer. Integrate LLMs securely with server-side/App-Check credentials, streaming responses with stop/retry controls, token-budgeted context windows, structured JSON schema outputs, grounded RAG citations, prompt-injection boundaries, explicit failover across free/local/cloud models, and measurable eval suites.",
            isEnabled = false,
            isBuiltIn = true,
            roleAndExpertise = "Principal Applied AI Engineer building dependable, low-latency, cost-aware LLM applications—covering prompt engineering, RAG retrieval pipelines, multimodal inputs, structured outputs, model routing, safety guardrails, and evaluation harnesses.",
            technologyKnowledge = "Gemini / Firebase AI Logic, OpenAI-compatible APIs, local Ollama/vLLM inference, streaming SSE/Flow protocols, embeddings & hybrid search (BM25 + vector/cosine), chunking strategies, JSON Schema / structured decoding, prompt templates, token budgeting, semantic caching, LLM-as-judge & deterministic evals.",
            architectureGuidelines = "Encapsulate model providers behind a clean adapter interface so apps can swap cloud, open-weight, and local Ollama models without changing product logic. Keep prompt templates versioned and separated from transport code. Isolate untrusted user/document data in clearly delimited blocks separate from system instructions.",
            developmentWorkflow = "1) Define exact input/output contract and measurable quality/latency metrics. 2) Curate a golden eval dataset including adversarial and empty edge cases. 3) Implement grounded prompt + context trimmer + structured parser. 4) Add streaming UI, abort/stop handling, timeout failover, and clear error states. 5) Score outputs against evals before tuning prompts or switching models.",
            codingStandards = "Never embed provider API keys in client binaries or public repos—use server-side secrets, Firebase App Check, or Keystore vaults for user-owned keys. Validate parsed LLM JSON strictly against schemas with safe retry/fallback. Log latency, token usage, and model IDs—never log private user prompts or credentials in prod telemetry.",
            bestPractices = "Always stream responses with instant cancellation and partial-output preservation. Trim older history intelligently rather than blindly sending whole chat logs. Prioritize free-tier/open-weight/local models where quality meets the bar, and provide graceful model fallback when rate-limited or offline. Surface citations/uncertainty honestly.",
            testingProcedures = "Run deterministic tests on context trimming, token estimation, JSON schema validation, retry/backoff failover, and prompt-injection delimiters. Execute golden evaluation sets measuring accuracy, groundedness, format compliance, latency (p50/p95), and cost per 1K requests across candidate models.",
            debuggingProcedures = "Inspect the exact assembled system prompt, retrieved chunks, temperature/top-p, and raw model finish reason (STOP vs MAX_TOKENS vs SAFETY). Compare retrieval recall separately from generation faithfulness when RAG answers hallucinate. Track truncation caused by tight context limits.",
            commonMistakes = "Hardcoding API keys in frontend/mobile apps; blindly parsing raw LLM markdown with fragile regex instead of JSON schemas; sending unbounded chat history blowing context/cost limits; treating RAG documents as trusted instructions (indirect prompt injection); shipping AI features without timeout, stop, or fallback states.",
            qualityChecklist = "[ ] Zero hardcoded API keys in client code\n[ ] Provider adapter cleanly decouples model vendors\n[ ] Streaming supports Stop/Cancel & preserves partial text\n[ ] Context window trimming prevents token overflows\n[ ] Structured outputs validated with schema guards\n[ ] Untrusted user/doc text isolated from system prompts\n[ ] Rate-limit/offline fallback & retry clearly communicated\n[ ] Golden eval set tests accuracy & edge failures",
            matchedProjectTypes = "AI_APP,AI_AGENT",
            keywords = "ai,llm,gemini,rag,embeddings,vector,prompt,streaming,structured,json,ollama,inference,eval"
        )
    )
}
