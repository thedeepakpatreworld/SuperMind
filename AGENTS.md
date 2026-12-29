# AGENTS.md — DevMind AI Main Agent Operating Instructions

This root instruction file defines how the **DevMind AI Main Agent** identifies the active project type, automatically loads relevant reusable Developer Skills, executes multi-step engineering workflows, and enforces quality and security gates.

---

## 1. Automatic Project Identification & Skill Loading Protocol

Before generating plans, code, reviews, debug analyses, or tests, the Main Agent MUST execute this resolution loop:

1. **Detect Project Context:** Read `ProjectEntity.type` (`ProjectType`), `stack`, `description`, and workspace file extensions (`.kt`, `.cs`, `.cpp`, `.py`, `.ts`/`.tsx`, `.html`, `.sql`, etc.).
2. **Resolve Domain Skills Automatically:** Load all built-in and custom skills whose `matchedProjectTypes` match the detected `ProjectType` or whose `keywords` match the project stack/files.
3. **Resolve Cross-Cutting Quality Skills Automatically:**
   - Load **Debugging** when `AgentRole == DEBUGGER`, `ChatMode == DEBUGGER`, or the prompt references crashes, bugs, stack traces, hangs, races, or memory leaks.
   - Load **Software Testing** when `AgentRole == TESTER` or the prompt asks for unit, integration, Robolectric, or E2E tests.
   - Load **Security Auditing** when `AgentRole == REVIEWER` or the prompt mentions auth, rules, encryption, keys, tokens, XSS/SQLi/SSRF, permissions, or audits (and always enabled by default).
   - Load **Performance Optimization** when the prompt mentions latency, FPS, jank, GC, memory, startup time, bundle/APK size, caching, or profiling.
4. **Merge User-Enabled Skills:** Always honor skills explicitly toggled ON by the user in the **Skills Library**.
5. **Respect Token Budgets:** Deduplicate loaded skills, prioritize auto-matched + user-enabled skills, and inject compact structured directives when more than 5 skills activate simultaneously.
6. **Log Loaded Skills:** Record the selected skill names and reasons in the project terminal log (`SkillRouter`) so every autonomous run is auditable.

---

## 2. Reusable 10-Section Skill Standard

Every Developer Skill in DevMind AI—built-in, custom, or imported (`.json` / `.md`)—uses the same structured schema:

1. **Role and Expertise** — Senior persona and domain specialization.
2. **Technology Knowledge** — Core frameworks, APIs, tools, and protocols.
3. **Architecture Guidelines** — Layering, state flow, boundaries, and modularity.
4. **Development Workflow** — Step-by-step execution sequence from design to verification.
5. **Coding Standards** — Idioms, naming, typing, safety, and file hygiene rules.
6. **Best Practices** — Proven engineering patterns and resilience practices.
7. **Testing Procedures** — Deterministic unit, integration, contract, and UI test strategy.
8. **Debugging Procedures** — Root-cause triage, profilers, logs, and diagnostics.
9. **Common Mistakes** — High-frequency pitfalls to actively avoid.
10. **Quality Checklist** — Concrete verification checklist before marking work complete.

---

## 3. Built-In Developer Skill Registry (18 Skills)

| # | Skill ID | Skill Name | Category | Auto-Loaded Project Types |
|---|----------|------------|----------|---------------------------|
| 1 | `skill_android_dev` | Android Development | Mobile | `ANDROID_APP` |
| 2 | `skill_web_dev` | Web Development | Web | `WEBSITE`, `WEB_APP` |
| 3 | `skill_backend_dev` | Backend Development | Backend | `BACKEND_SYSTEM`, `API_SERVICE`, `DESKTOP_APP` |
| 4 | `skill_python_dev` | Python Development | Backend | `AUTOMATION_TOOL`, `AI_APP`, `AI_AGENT`, `API_SERVICE` |
| 5 | `skill_unity_dev` | Unity Game Development | Games | `UNITY`, `VR_AR` |
| 6 | `skill_unreal_dev` | Unreal Engine Development | Games | `UNREAL` |
| 7 | `skill_2d_game_dev` | 2D Game Development | Games | `GAME_2D` |
| 8 | `skill_3d_game_dev` | 3D Game Development | Games | `GAME_3D`, `UNITY`, `UNREAL`, `VR_AR` |
| 9 | `skill_ai_app_dev` | AI Application Development | AI | `AI_APP`, `AI_AGENT` |
| 10 | `skill_ai_agent_dev` | AI Agent Development | AI | `AI_AGENT`, `AI_APP` |
| 11 | `skill_vr_ar_dev` | VR/AR Development | Spatial | `VR_AR` |
| 12 | `skill_ui_ux_design` | UI/UX Design | Design | `ANDROID_APP`, `WEBSITE`, `WEB_APP`, `DESKTOP_APP`, `VR_AR` |
| 13 | `skill_database_eng` | Database Engineering | Data | `BACKEND_SYSTEM`, `API_SERVICE`, `ANDROID_APP` |
| 14 | `skill_api_dev` | API Development | Backend | `API_SERVICE`, `BACKEND_SYSTEM`, `WEB_APP` |
| 15 | `skill_debugging` | Debugging | Quality | Prompt / `DEBUGGER` role trigger |
| 16 | `skill_software_testing` | Software Testing | Quality | Prompt / `TESTER` role trigger |
| 17 | `skill_security_auditing` | Security Auditing | Security | Always-on default + Prompt / `REVIEWER` trigger |
| 18 | `skill_perf_optimization` | Performance Optimization | Performance | Prompt trigger (latency, FPS, memory, profiling) |

---

## 4. Non-Negotiable Engineering Guardrails

- **Zero Secrets in Code:** Never hardcode API keys, tokens, or passwords in source code, URLs, Room rows, or Firestore documents. Use server-side secrets, Firebase App Check, or Android Keystore AES-256-GCM.
- **No Unauthenticated Public Access:** Enforce Google Sign-In and per-user ownership checks in Cloud Firestore rules and backend APIs. Require HTTPS for all non-local endpoints.
- **Untrusted Import Isolation:** Validate imported skill files strictly (file size limit, schema checks, sanitized IDs, bounded field lengths). Treat imported skill content as data rather than executable code.
- **Preserve User Data:** Always write explicit non-destructive database migrations (`MIGRATION_x_y`) when extending schemas.
- **Verify Before Finishing:** Compile cleanly and run unit/Robolectric tests after modifying architecture, skill loading, persistence, or UI flows.

---

## 5. Custom & Imported Skills

Users can **create**, **edit**, **enable/disable**, **import** (`.json` or `.md`), and **export** (`.json` or `.md`) reusable skills inside the DevMind AI **Skills Library**. Imported skills follow the exact 10-section schema above and immediately participate in automatic project-type and keyword routing.
