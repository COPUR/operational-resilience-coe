# Dependency Feature-Adoption Gate (Contract v1.0.0)

Every build, runtime, and verification dependency is pinned to its latest stable GA release verified on Maven Central with explicit adoption justification and zero deprecated workarounds.

| Dependency | Pinned Version | Status | Adoption Justification & Features Used |
| :--- | :--- | :--- | :--- |
| Java LTS | `25` | LTS GA | Records, pattern matching, `HexFormat`, `List.getFirst()`, and Java 25 bytecode support across Spring Boot 4.2 and JaCoCo 0.8.16. |
| `org.springframework.boot:spring-boot-starter-parent` | `4.2.1` | Latest GA | Spring Framework 7 baseline, Jackson 3 (`tools.jackson.databind`), RFC 7807 `ProblemDetail` (`HttpStatus.UNPROCESSABLE_CONTENT`), modular `spring-boot-starter-webmvc-test`, and executable JAR packaging. |
| `org.springframework.ai:spring-ai-bom` + `spring-ai-starter-model-google-genai` | `2.1.1` | Latest GA | Provider-agnostic `ChatClient` / `ChatClient.Builder` abstraction aligned with Spring Boot 4.2.1; default Google GenAI starter configured exclusively via environment variables (`GOOGLE_GENAI_API_KEY` / `GEMINI_API_KEY`) and swappable via `spring.ai.model.chat`. |
| `org.springdoc:springdoc-openapi-starter-webmvc-ui` | `3.3.1` | Latest GA | Native Spring Boot 4 / OpenAPI 3.1 generation at `/v3/api-docs` and interactive UI at `/swagger-ui.html`. |
| `com.networknt:json-schema-validator` | `3.0.9` | Latest GA | Native Jackson 3 (`tools.jackson`) JSON Schema Draft 2020-12 `SchemaRegistry` used to validate both `resilience-checklist.json` and every emitted `ReviewReport` against `findings.schema.json`. |
| `io.cucumber:cucumber-bom` (`cucumber-java`, `cucumber-junit-platform-engine`, `cucumber-spring`) | `8.1.0` | Latest GA | JUnit Platform `@Suite` execution of `features/*.feature` directly inside `mvn verify` with Spring Boot 4 `MockMvc` integration. |
| `org.jacoco:jacoco-maven-plugin` | `0.8.16` | Latest GA | Full Java 25 class-file instrumentation enforcing `>= 85%` bundle instruction and line coverage during `mvn verify`. |

## Security & Upgrade Policy
- Zero credentials, tokens, or API keys are committed; provider keys are injected strictly via environment variables.
- No snapshot, milestone, or release-candidate versions are permitted in `pom.xml`.
- Major upgrades require verifying all Cucumber BDD scenarios, JSON Schema validations, anonymity guardrails, and JaCoCo coverage thresholds before merge.
