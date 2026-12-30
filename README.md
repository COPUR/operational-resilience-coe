# Operational Resilience Center of Excellence (CoE)

A standalone, vendor- and orchestrator-agnostic agentive product that evaluates every Pull Request through a cross-cutting operational excellence lens and enforces **at least one small, measurable iterative improvement per PR** without blocking delivery pipelines.

## CoE Axes

1. **Operational Excellence, Resilience & Reliability** — SLOs, error budgets, timeouts, retries, idempotency, backoff, circuit breaking, and graceful degradation.
2. **Performance & Scale** — Per-PR performance, I/O, and scale budgets (no hot-path filesystem scans, no N+1 queries, bounded result sets).
3. **Exception Handling** — Structured exception taxonomy, safe error propagation, handler patterns, dead-letter/quarantine hygiene.
4. **EU DORA & Business Continuity** — Digital Operational Resilience Act (ICT risk, incident handling, resilience testing, ICT third-party risk, information sharing), RTO/RPO, and DR drills.
5. **CI Economy** — Free-only, visibility-safe, local-first CI runners and lean pipeline execution.
6. **Agent Economy** — Role/complexity-scored model and effort routing, cost/rework accounting, and zero default-effort drift.
7. **Inference & Context Economy** — Prompt/context budget discipline, bounded diffs/artifacts, caching, and token-efficiency hygiene.

## Planned Architecture

- **Runtime stack**: Java 25 LTS, Spring Boot, and Spring AI (provider-agnostic `ChatClient` abstraction, default provider configuration targeting Gemini models via environment-provided credentials, never hard-wired).
- **Interfaces**: Versioned REST API with OpenAPI specification + standalone CLI/JAR mode for scoring PR diffs.
- **Published Contract**: Semver-versioned JSON Schemas for the per-PR checklist and findings output.
- **Verification**: Red-first TDD with JUnit 5 + Cucumber (Gherkin as single source of truth) and JaCoCo coverage >= 85%.
- **Isolation**: Zero hard dependencies on any external or sibling repository at build, test, or runtime.

## Status

Repository bootstrapped with README skeleton and CI scaffolding for AI-SDLC feature delivery.
