# Operational Resilience Center of Excellence (CoE)

A standalone, vendor- and orchestrator-agnostic agentive service and CLI that scores Pull Request diffs through a cross-cutting operational resilience lens and recommends **at least one small, measurable iterative improvement per PR** without blocking delivery pipelines.

## Governance & Documentation

- [Charter & RACI Matrix](docs/charter-and-raci.md)
- [Dependency Feature-Adoption Gate](docs/dependencies/feature-adoption.md)
- [BDD Gherkin Specification](features/coe_core_contract_mvp.feature)

## Published Contract (`v1.0.0`)

All contract artifacts live under `contracts/v1.0.0/` and are embedded directly into the executable JAR:

| Artifact | Purpose |
| :--- | :--- |
| `contracts/v1.0.0/checklist.schema.json` | JSON Schema (Draft 2020-12) for machine-readable CoE checklists |
| `contracts/v1.0.0/findings.schema.json` | JSON Schema (Draft 2020-12) for findings emitted by REST API and CLI |
| `contracts/v1.0.0/resilience-checklist.json` | Resilience reviewer checklist (`COE-RES-01` .. `COE-RES-05`) |
| `contracts/v1.0.0/openapi.yaml` | Versioned OpenAPI 3.1 contract for `/api/v1/*` |
| `contracts/v1.0.0/manifest.json` | SemVer contract manifest with SHA-256 digests |

## Provider-Agnostic Spring AI Configuration

The review engine uses Spring AI's `ChatClient` abstraction behind `ReviewLlmGateway` (`SpringAiChatClientGateway`). Default configuration targets Google Gemini via environment variables—no API keys are ever committed and providers can be swapped through configuration without code changes:

```bash
export GOOGLE_GENAI_API_KEY="<your-key>"   # or GEMINI_API_KEY
export COE_AI_MODEL="gemini-2.5-flash"     # optional override
export COE_AI_CHAT_PROVIDER="google-genai" # set to 'none' for offline deterministic mode
```

When no API key is present in the environment, the application falls back cleanly to deterministic rule-based resilience scoring while enforcing the identical `findings.schema.json` v1.0.0 contract.

## Running Locally (Java 25 + Maven)

### Build, Test (JUnit 5 + Cucumber), and JaCoCo >= 85% Gate
```bash
mvn -B verify
```

### Versioned REST API & OpenAPI
```bash
java -jar target/operational-resilience-coe-1.0.0.jar
```
- `POST /api/v1/reviews` — score a PR diff and receive schema-valid findings JSON (`400` RFC 7807 `ProblemDetail` for empty/invalid diffs).
- `GET /api/v1/contracts/1.0.0` — fetch the contract manifest and SHA-256 digests.
- `GET /api/v1/contracts/1.0.0/checklist` — fetch the resilience checklist.
- `GET /v3/api-docs` & `GET /swagger-ui.html` — live OpenAPI 3.1 specification and UI.

### Standalone JAR / CLI Mode
```bash
# Score a PR diff file (emits contract v1.0.0 JSON to stdout)
java -jar target/operational-resilience-coe-1.0.0.jar \
  --cli --pr-id PR-101 --reviewer resilience --diff-file path/to/pr.diff

# Verify contract manifest SHA-256 digests
java -jar target/operational-resilience-coe-1.0.0.jar --cli --verify-manifest .
```

## SemVer Releases & CI Isolation

- `.github/workflows/ci.yml` enforces zero git submodules, zero hard cross-repo dependencies outside documentation, and full Java 25 `mvn -B verify` (JUnit 5 + Cucumber + JaCoCo >= 85%) on visibility-safe free runners.
- `.github/workflows/release.yml` builds, verifies contract manifest SHA-256 digests via the packaged JAR, generates `SHA256SUMS.txt`, and publishes schemas, OpenAPI spec, manifest, and JAR on `v*.*.*` tag pushes.
