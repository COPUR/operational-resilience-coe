package org.opresilience.coe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.opresilience.coe.cli.CliReviewRunner;
import org.opresilience.coe.config.CoeProperties;
import org.opresilience.coe.contract.ContractLoader;
import org.opresilience.coe.contract.ContractModels;
import org.opresilience.coe.contract.ContractViolationException;
import org.opresilience.coe.reviewer.InvalidReviewInputException;
import org.opresilience.coe.reviewer.ResilienceReviewerAdapter;
import org.opresilience.coe.reviewer.ReviewEngine;
import org.opresilience.coe.reviewer.ReviewLlmGateway;
import org.opresilience.coe.reviewer.SpringAiChatClientGateway;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class CoeUnitTests {

    @Autowired
    private ContractLoader contractLoader;

    @Autowired
    private ReviewEngine reviewEngine;

    @Autowired
    private CliReviewRunner cliReviewRunner;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void checklistLoadsAndValidatesAgainstSchema() {
        ContractModels.Checklist checklist = contractLoader.loadResilienceChecklist();
        assertThat(checklist.contractVersion()).isEqualTo("1.0.0");
        assertThat(checklist.reviewer()).isEqualTo("resilience");
        assertThat(checklist.items()).hasSizeGreaterThanOrEqualTo(5);
        assertThat(contractLoader.validateChecklistJson("{\"bad\":true}")).isNotEmpty();
    }

    @Test
    void openApiAndContractEndpointsServeVersionedSpecs() throws Exception {
        MvcResult docs = mockMvc.perform(get("/v3/api-docs")).andReturn();
        assertThat(docs.getResponse().getStatus()).isEqualTo(200);
        assertThat(docs.getResponse().getContentAsString()).contains("/api/v1/reviews");

        MvcResult manifest = mockMvc.perform(get("/api/v1/contracts/1.0.0")).andReturn();
        assertThat(manifest.getResponse().getStatus()).isEqualTo(200);
        assertThat(manifest.getResponse().getContentAsString()).contains("findings.schema.json");

        MvcResult checklist = mockMvc.perform(get("/api/v1/contracts/1.0.0/checklist")).andReturn();
        assertThat(checklist.getResponse().getStatus()).isEqualTo(200);
        assertThat(checklist.getResponse().getContentAsString()).contains("COE-RES-01");
    }

    @Test
    void reviewEngineScoresResilienceRisksAndHandlesCleanDiffAndValidationErrors() {
        ContractModels.ReviewReport risky = reviewEngine.review(new ContractModels.ReviewRequest(
                "PR-202",
                "diff --git a/Client.java b/Client.java\n+++ b/Client.java\n+Thread.sleep(5000);\n+catch (Exception e) {}\n",
                "resilience",
                "demo-repo"
        ));
        assertThat(risky.contractVersion()).isEqualTo("1.0.0");
        assertThat(risky.findings()).hasSizeGreaterThanOrEqualTo(2);
        assertThat(risky.iterativeImprovement()).isNotBlank();

        // Clean diff still produces a baseline iterative improvement
        ContractModels.ReviewReport clean = reviewEngine.review(new ContractModels.ReviewRequest(
                "",
                "diff --git a/README.md b/README.md\n+++ b/README.md\n+Updated docs.\n",
                null,
                "demo-repo"
        ));
        assertThat(clean.prId()).isEqualTo("PR-UNKNOWN");
        assertThat(clean.findings()).hasSize(1);
        assertThat(clean.findings().getFirst().ruleId()).isEqualTo("COE-RES-05");

        assertThatThrownBy(() -> reviewEngine.review(null))
                .isInstanceOf(InvalidReviewInputException.class);
        assertThatThrownBy(() -> reviewEngine.review(new ContractModels.ReviewRequest(
                "PR-BIG", "x".repeat(200_005), "resilience", "repo")))
                .isInstanceOf(InvalidReviewInputException.class);
        assertThatThrownBy(() -> reviewEngine.review(new ContractModels.ReviewRequest(
                "PR-BAD-ROLE", "+int a = 1;", "unknown-role", "repo")))
                .isInstanceOf(InvalidReviewInputException.class);
    }

    @Test
    void restApiRejectsMalformedJsonAndUnsupportedReviewer() throws Exception {
        MvcResult badJson = mockMvc.perform(post("/api/v1/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not-json"))
                .andReturn();
        assertThat(badJson.getResponse().getStatus()).isEqualTo(400);

        MvcResult badRole = mockMvc.perform(post("/api/v1/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prId\":\"PR-9\",\"diff\":\"+a\",\"reviewerRole\":\"nonexistent\"}"))
                .andReturn();
        assertThat(badRole.getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void springAiChatClientGatewayDelegatesToProviderAgnosticChatClient() {
        SpringAiChatClientGateway unconfigured = new SpringAiChatClientGateway(null);
        assertThat(unconfigured.isConfigured()).isFalse();
        assertThat(unconfigured.complete("sys", "usr")).isEmpty();

        ChatClient mockClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec callSpec = mock(ChatClient.CallResponseSpec.class);
        when(mockClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callSpec);
        when(callSpec.content()).thenReturn("{\"summary\":\"ok\"}");

        SpringAiChatClientGateway configured = new SpringAiChatClientGateway(mockClient);
        assertThat(configured.isConfigured()).isTrue();
        assertThat(configured.complete("sys", "usr")).contains("{\"summary\":\"ok\"}");

        when(callSpec.content()).thenReturn("   ");
        assertThat(configured.complete("sys", "usr")).isEmpty();
    }

    @Test
    void resilienceAdapterUsesLlmFindingsWhenConfiguredAndFallsBackWhenMalformed() {
        CoeProperties props = new CoeProperties("1.0.0", "resilience", new CoeProperties.Provider("gemini", "gemini-2.5-flash"), 200000);
        ContractModels.Checklist checklist = contractLoader.loadResilienceChecklist();

        String llmJson = """
                ```json
                {
                  "summary": "LLM resilience review completed.",
                  "iterativeImprovement": "Add 2s connect timeout on HTTP client.",
                  "findings": [
                    {
                      "id": "F-LLM-1",
                      "ruleId": "COE-RES-02",
                      "axis": "Operational Excellence, Resilience & Reliability",
                      "severity": "HIGH",
                      "title": "Missing HTTP timeout",
                      "location": "src/Client.java",
                      "recommendation": "Configure explicit connect and read timeouts.",
                      "iterativeImprovement": "Add 2s connect timeout on HTTP client."
                    }
                  ]
                }
                ```
                """;
        ReviewLlmGateway goodGateway = new ReviewLlmGateway() {
            @Override
            public boolean isConfigured() {
                return true;
            }

            @Override
            public Optional<String> complete(String systemPrompt, String userPrompt) {
                return Optional.of(llmJson);
            }
        };
        ResilienceReviewerAdapter adapter = new ResilienceReviewerAdapter(goodGateway, props, objectMapper);
        assertThat(adapter.systemPrompt(checklist)).contains("COE-RES-01");
        ContractModels.ReviewReport report = adapter.review(
                new ContractModels.ReviewRequest("PR-LLM", "+httpClient.send(req);", "resilience", "repo"),
                checklist
        );
        assertThat(report.findings()).hasSize(1);
        assertThat(report.findings().getFirst().id()).isEqualTo("F-LLM-1");

        ReviewLlmGateway badGateway = new ReviewLlmGateway() {
            @Override
            public boolean isConfigured() {
                return true;
            }

            @Override
            public Optional<String> complete(String systemPrompt, String userPrompt) {
                return Optional.of("not-valid-json");
            }
        };
        ResilienceReviewerAdapter fallbackAdapter = new ResilienceReviewerAdapter(badGateway, props, objectMapper);
        ContractModels.ReviewReport fallback = fallbackAdapter.review(
                new ContractModels.ReviewRequest("PR-FB", "+httpClient.send(req);", "resilience", "repo"),
                checklist
        );
        assertThat(fallback.findings()).isNotEmpty();
    }

    @Test
    void cliRunnerHandlesInlineDiffManifestVerifyAndErrorPaths() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();

        int okInline = cliReviewRunner.execute(
                new String[]{"--cli", "--diff", "+httpClient.send(req);", "--pr-id", "CLI-1", "--repo", "r"},
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8)
        );
        assertThat(okInline).isEqualTo(0);
        assertThat(contractLoader.validateFindingsJson(out.toString(StandardCharsets.UTF_8))).isEmpty();

        out.reset();
        err.reset();
        int okManifest = cliReviewRunner.execute(
                new String[]{"--cli", "--verify-manifest", "."},
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8)
        );
        assertThat(okManifest).isEqualTo(0);
        assertThat(out.toString(StandardCharsets.UTF_8)).contains("verified");

        out.reset();
        err.reset();
        Path emptyDir = Files.createTempDirectory("coe-empty-manifest-");
        int badManifest = cliReviewRunner.execute(
                new String[]{"--verify-manifest", emptyDir.toString()},
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8)
        );
        assertThat(badManifest).isEqualTo(3);

        out.reset();
        err.reset();
        int missingFile = cliReviewRunner.execute(
                new String[]{"--diff-file", emptyDir.resolve("missing.patch").toString()},
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8)
        );
        assertThat(missingFile).isEqualTo(2);

        out.reset();
        err.reset();
        int unknownArg = cliReviewRunner.execute(
                new String[]{"--bogus"},
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8)
        );
        assertThat(unknownArg).isEqualTo(2);
    }

    @Test
    void applicationHelpersDetectCliModeAndEnvApiKeys() {
        assertThat(CoeApplication.isCliInvocation(new String[]{"--cli"})).isTrue();
        assertThat(CoeApplication.isCliInvocation(new String[]{"--diff-file", "a.patch"})).isTrue();
        assertThat(CoeApplication.isCliInvocation(new String[]{"--server.port=8080"})).isFalse();
        assertThat(CoeApplication.hasLiveApiKey(Map.of())).isFalse();
        assertThat(CoeApplication.hasLiveApiKey(Map.of("GOOGLE_GENAI_API_KEY", "test-placeholder"))).isTrue();
        assertThat(CoeApplication.hasLiveApiKey(Map.of("GEMINI_API_KEY", "test-placeholder"))).isTrue();
        assertThat(CoeApplication.buildSpringArgs(new String[]{"--server.port=0"}, Map.of(), false))
                .contains("--server.port=0", "--spring.ai.model.chat=none");
        assertThat(CoeApplication.buildSpringArgs(new String[]{"--cli"}, Map.of("GEMINI_API_KEY", "k"), true))
                .containsExactly("--logging.level.root=OFF");
        assertThat(CoeApplication.runCli(new String[]{"--cli", "--verify-manifest", "."})).isEqualTo(0);
        assertThatThrownBy(() -> contractLoader.verifyManifestDigests(Path.of("nonexistent-dir")))
                .isInstanceOf(ContractViolationException.class);
    }
}
