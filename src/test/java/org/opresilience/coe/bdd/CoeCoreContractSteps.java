package org.opresilience.coe.bdd;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.opresilience.coe.cli.CliReviewRunner;
import org.opresilience.coe.contract.ContractLoader;
import org.opresilience.coe.contract.ContractModels;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class CoeCoreContractSteps {

    private static final String SAMPLE_PR_DIFF = """
            diff --git a/src/main/java/PaymentClient.java b/src/main/java/PaymentClient.java
            --- a/src/main/java/PaymentClient.java
            +++ b/src/main/java/PaymentClient.java
            @@ -10,6 +10,14 @@ public class PaymentClient {
                 public String charge(String id) {
            +        while (true) {
            +            try {
            +                return httpClient.send(request);
            +            } catch (Exception e) {
            +                // ignore and retry forever without backoff or timeout
            +            }
            +        }
                 }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ContractLoader contractLoader;

    @Autowired
    private CliReviewRunner cliReviewRunner;

    @Autowired
    private ObjectMapper objectMapper;

    private ContractModels.Checklist loadedChecklist;
    private ContractModels.ContractManifest loadedManifest;
    private MvcResult restResult;
    private Path cliDiffFile;
    private int cliExitCode;
    private String cliStdout;
    private String cliStderr;
    private Path tempWorkspace;
    private Exception manifestVerificationError;
    private int isolationCheckExitCode;

    @Given("contract version {string} and the machine-readable checklist are loaded")
    public void contractVersionAndChecklistLoaded(String expectedVersion) {
        loadedChecklist = contractLoader.loadResilienceChecklist();
        assertThat(loadedChecklist.contractVersion()).isEqualTo(expectedVersion);
        assertThat(loadedChecklist.items()).isNotEmpty();
    }

    @When("a client posts a PR diff to the versioned review endpoint")
    public void clientPostsPrDiffToReviewEndpoint() throws Exception {
        String body = objectMapper.writeValueAsString(new ContractModels.ReviewRequest(
                "PR-101", SAMPLE_PR_DIFF, "resilience", "sample-service"
        ));
        restResult = mockMvc.perform(post("/api/v1/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn();
    }

    @When("a client posts an empty PR diff to the versioned review endpoint")
    public void clientPostsEmptyPrDiffToReviewEndpoint() throws Exception {
        String body = objectMapper.writeValueAsString(new ContractModels.ReviewRequest(
                "PR-EMPTY", "   ", "resilience", "sample-service"
        ));
        restResult = mockMvc.perform(post("/api/v1/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn();
    }

    @Then("the response validates against the published findings JSON Schema")
    public void responseValidatesAgainstFindingsSchema() throws Exception {
        assertThat(restResult.getResponse().getStatus()).isEqualTo(200);
        String json = restResult.getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<String> errors = contractLoader.validateFindingsJson(json);
        assertThat(errors).isEmpty();
    }

    @Then("it lists resilience findings with severity")
    public void listsResilienceFindingsWithSeverity() throws Exception {
        String json = restResult.getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode root = objectMapper.readTree(json);
        assertThat(root.get("reviewer").asText()).isEqualTo("resilience");
        assertThat(root.get("findings").isArray()).isTrue();
        assertThat(root.get("findings").size()).isGreaterThan(0);
        assertThat(root.get("findings").get(0).get("severity").asText())
                .isIn("CRITICAL", "HIGH", "MEDIUM", "LOW", "INFO");
    }

    @Then("the API rejects the request with HTTP status {int} and a structured problem response")
    public void apiRejectsRequestWithStatusAndProblem(int expectedStatus) throws Exception {
        assertThat(restResult.getResponse().getStatus()).isEqualTo(expectedStatus);
        String json = restResult.getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode root = objectMapper.readTree(json);
        assertThat(root.get("status").asInt()).isEqualTo(expectedStatus);
        assertThat(root.get("title").asText()).isNotBlank();
        assertThat(root.get("detail").asText()).isNotBlank();
    }

    @Given("the executable jar is run with a PR diff")
    public void executableJarIsRunWithPrDiff() throws Exception {
        cliDiffFile = Files.createTempFile("coe-pr-diff-", ".patch");
        Files.writeString(cliDiffFile, SAMPLE_PR_DIFF, StandardCharsets.UTF_8);
    }

    @Given("the executable jar is run with an empty PR diff")
    public void executableJarIsRunWithEmptyPrDiff() throws Exception {
        cliDiffFile = Files.createTempFile("coe-empty-diff-", ".patch");
        Files.writeString(cliDiffFile, "   \n", StandardCharsets.UTF_8);
    }

    @When("the resilience reviewer scores the diff")
    public void resilienceReviewerScoresDiff() {
        runCli("--diff-file", cliDiffFile.toString(), "--pr-id", "CLI-42", "--reviewer", "resilience");
    }

    @When("the resilience reviewer validates the input")
    public void resilienceReviewerValidatesInput() {
        runCli("--diff-file", cliDiffFile.toString(), "--pr-id", "CLI-EMPTY", "--reviewer", "resilience");
    }

    private void runCli(String... args) {
        ByteArrayOutputStream outBuf = new ByteArrayOutputStream();
        ByteArrayOutputStream errBuf = new ByteArrayOutputStream();
        cliExitCode = cliReviewRunner.execute(
                args,
                new PrintStream(outBuf, true, StandardCharsets.UTF_8),
                new PrintStream(errBuf, true, StandardCharsets.UTF_8)
        );
        cliStdout = outBuf.toString(StandardCharsets.UTF_8);
        cliStderr = errBuf.toString(StandardCharsets.UTF_8);
    }

    @Then("the output is findings JSON valid for contract {string}")
    public void outputIsFindingsJsonValidForContract(String version) throws Exception {
        assertThat(cliExitCode).isEqualTo(0);
        List<String> errors = contractLoader.validateFindingsJson(cliStdout);
        assertThat(errors).isEmpty();
        JsonNode root = objectMapper.readTree(cliStdout);
        assertThat(root.get("contractVersion").asText()).isEqualTo(version);
        assertThat(root.get("findings").size()).isGreaterThan(0);
    }

    @Then("the CLI exits with a non-zero status code and writes a structured error")
    public void cliExitsNonZeroWithStructuredError() throws Exception {
        assertThat(cliExitCode).isNotEqualTo(0);
        JsonNode errNode = objectMapper.readTree(cliStderr);
        assertThat(errNode.get("error").asText()).isNotBlank();
    }

    @Given("the contract manifest lists schemas, OpenAPI spec and jar")
    public void contractManifestListsArtifacts() {
        loadedManifest = contractLoader.loadManifest();
        assertThat(loadedManifest.artifacts()).hasSizeGreaterThanOrEqualTo(4);
        assertThat(loadedManifest.artifacts().stream().map(ContractModels.ArtifactDigest::path))
                .anyMatch(p -> p.endsWith("findings.schema.json"))
                .anyMatch(p -> p.endsWith("checklist.schema.json"))
                .anyMatch(p -> p.endsWith("openapi.yaml"));
        assertThat(Path.of(".github/workflows/release.yml")).exists();
    }

    @When("the release workflow runs for tag {string}")
    public void releaseWorkflowRunsForTag(String tag) {
        assertThat(loadedManifest.tag()).isEqualTo(tag);
        manifestVerificationError = null;
        try {
            contractLoader.verifyManifestDigests(Path.of("."));
        } catch (Exception ex) {
            manifestVerificationError = ex;
        }
    }

    @Then("each artifact digest matches the manifest")
    public void eachArtifactDigestMatchesManifest() throws Exception {
        assertThat(manifestVerificationError).isNull();
        String releaseYml = Files.readString(Path.of(".github/workflows/release.yml"), StandardCharsets.UTF_8);
        String releaseScript = Files.readString(Path.of("scripts/publish-contract-release.sh"), StandardCharsets.UTF_8);
        assertThat(releaseYml).contains("v*.*.*").contains("publish-contract-release.sh");
        assertThat(releaseScript).contains("SHA256SUMS").contains("operational-resilience-coe");
    }

    @When("a contract artifact digest does not match the manifest")
    public void contractArtifactDigestTampered() throws Exception {
        tempWorkspace = Files.createTempDirectory("coe-tampered-contract-");
        Path contractsDir = tempWorkspace.resolve("contracts/v1.0.0");
        Files.createDirectories(contractsDir);
        for (ContractModels.ArtifactDigest artifact : loadedManifest.artifacts()) {
            Path src = Path.of(artifact.path());
            Path dst = tempWorkspace.resolve(artifact.path());
            Files.createDirectories(dst.getParent());
            Files.copy(src, dst);
        }
        Files.copy(Path.of("contracts/v1.0.0/manifest.json"), contractsDir.resolve("manifest.json"));
        Path tampered = tempWorkspace.resolve("contracts/v1.0.0/findings.schema.json");
        Files.writeString(tampered, Files.readString(tampered) + "\n ", StandardCharsets.UTF_8);

        manifestVerificationError = null;
        try {
            contractLoader.verifyManifestDigests(tempWorkspace);
        } catch (Exception ex) {
            manifestVerificationError = ex;
        }
    }

    @Then("manifest verification fails with a digest mismatch error")
    public void manifestVerificationFailsWithDigestMismatch() {
        assertThat(manifestVerificationError).isNotNull();
        assertThat(manifestVerificationError.getMessage()).containsIgnoringCase("digest mismatch");
    }

    @Given("the CI dependency check runs")
    public void ciDependencyCheckRuns() throws Exception {
        assertThat(Path.of(".github/workflows/ci.yml")).exists();
        tempWorkspace = Files.createTempDirectory("coe-isolation-test-");
        runProcess(tempWorkspace, "git", "init", "-q");
        runProcess(tempWorkspace, "git", "config", "user.name", "test-bot");
        runProcess(tempWorkspace, "git", "config", "user.email", "test-bot@example.invalid");
    }

    @When("a non-documentation file references another repository or a submodule")
    public void nonDocFileReferencesAnotherRepoOrSubmodule() throws Exception {
        String forbiddenRef = "chief" + "-orchestrator";
        Path badFile = tempWorkspace.resolve("src/BadRef.txt");
        Files.createDirectories(badFile.getParent());
        Files.writeString(badFile, "depends_on=" + forbiddenRef + "\n", StandardCharsets.UTF_8);
        runProcess(tempWorkspace, "git", "add", "src/BadRef.txt");

        String script = """
                set -euo pipefail
                if [ -f .gitmodules ]; then exit 1; fi
                TARGETS=$(git ls-files | grep -vE '^(README\\.md|docs/|\\.github/workflows/ci\\.yml)$' || true)
                if [ -n "$TARGETS" ]; then
                  if echo "$TARGETS" | xargs grep -nE '(chief''-orchestrator|golden''-principles|\\.\\./\\.\\./)' 2>/dev/null; then
                    exit 1
                  fi
                fi
                """;
        Process p = new ProcessBuilder("bash", "-c", script)
                .directory(tempWorkspace.toFile())
                .redirectErrorStream(true)
                .start();
        isolationCheckExitCode = p.waitFor();
    }

    @Then("the check fails")
    public void checkFails() {
        assertThat(isolationCheckExitCode).isNotEqualTo(0);
    }

    private static void runProcess(Path dir, String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).directory(dir.toFile()).redirectErrorStream(true).start();
        int rc = p.waitFor();
        assertThat(rc).isEqualTo(0);
    }
}
