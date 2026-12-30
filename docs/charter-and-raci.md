# Operational Resilience Center of Excellence (CoE) — Charter & RACI

## 1. Charter

### Mission
Operate an independent, vendor- and orchestrator-agnostic Center of Excellence that evaluates every Pull Request along the operational resilience axis and drives **at least one small, measurable iterative improvement per PR** without blocking delivery pipelines.

### Core Principles
1. **Non-blocking iterative improvement:** Findings guide continuous improvement and are emitted as structured, schema-valid artifacts (`findings.schema.json` v1.0.0) without stalling shipping velocity.
2. **Contract-first governance:** Every checklist, finding payload, and OpenAPI endpoint is versioned under SemVer (`v1.0.0`) with SHA-256 digests recorded in `contracts/v1.0.0/manifest.json`.
3. **Provider-agnostic AI architecture:** The review engine delegates model invocations through Spring AI's `ChatClient` abstraction (`ReviewLlmGateway`). Default configuration targets Gemini via environment variables (`GOOGLE_GENAI_API_KEY` / `GEMINI_API_KEY`) and is never hard-wired to a single vendor or model.
4. **Strict repository isolation:** Zero build, test, or runtime dependencies on sibling or external repositories; zero git submodules; enforced continuously by CI.
5. **Free-only, visibility-safe CI:** Standard GitHub-hosted `ubuntu-latest` for public repositories; free self-hosted runners (`["self-hosted","linux","private-free"]`) if made private.

### Scope of Feature Set 1 (MVP v1.0.0)
- Machine-readable resilience checklist (`COE-RES-01` through `COE-RES-05`) validated against `checklist.schema.json`.
- Resilience reviewer role and prompt behind the `ReviewerAdapter` interface.
- Versioned REST API (`/api/v1/reviews`, `/api/v1/contracts/1.0.0`, `/api/v1/contracts/1.0.0/checklist`) with OpenAPI 3.1.
- Standalone executable JAR / CLI mode scoring PR diffs and verifying contract manifests.
- Automated SemVer release workflow publishing JSON Schemas, OpenAPI spec, manifest, checksums, and executable JAR.

## 2. RACI Matrix

| Activity | Owner | CoE Maintainer | Reviewer Adapter Author | Family Chief | Release Automation |
| :--- | :---: | :---: | :---: | :---: | :---: |
| CoE charter, axes, and SemVer breaking-change policy | A | R | C | I | I |
| Contract v1.0.0 JSON Schemas & OpenAPI specification | A | R | C | C | I |
| Resilience checklist rules & prompt engineering | I | A | R | C | I |
| Provider-agnostic Spring AI `ChatClient` configuration | A | R | C | I | I |
| Per-PR review invocation (REST API or jar/CLI) | I | C | I | R | A |
| CI isolation, BDD Cucumber suite, and JaCoCo >= 85% gate | I | A | R | I | R |
| SemVer tag release (`vX.Y.Z`) & SHA-256 manifest publication | A | C | I | I | R |

*Legend: **R** = Responsible, **A** = Accountable, **C** = Consulted, **I** = Informed.*
