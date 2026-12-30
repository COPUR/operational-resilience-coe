package com.copur.coe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.copur.coe.contract.ContractLoader;
import com.copur.coe.contract.ContractModels;
import com.copur.coe.reviewer.ReviewEngine;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class CoeUnitTests {

    @Autowired
    private ContractLoader contractLoader;

    @Autowired
    private ReviewEngine reviewEngine;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void checklistLoadsAndValidatesAgainstSchema() {
        ContractModels.Checklist checklist = contractLoader.loadResilienceChecklist();
        assertThat(checklist.contractVersion()).isEqualTo("1.0.0");
        assertThat(checklist.reviewer()).isEqualTo("resilience");
        assertThat(checklist.items()).hasSizeGreaterThanOrEqualTo(5);
    }

    @Test
    void openApiEndpointServesVersionedReviewSpec() throws Exception {
        MvcResult res = mockMvc.perform(get("/v3/api-docs")).andReturn();
        assertThat(res.getResponse().getStatus()).isEqualTo(200);
        assertThat(res.getResponse().getContentAsString()).contains("/api/v1/reviews");
    }

    @Test
    void reviewEngineScoresResilienceRisksAndProvidesIterativeImprovement() {
        ContractModels.ReviewReport report = reviewEngine.review(new ContractModels.ReviewRequest(
                "PR-202",
                "diff --git a/Client.java b/Client.java\n+Thread.sleep(5000);\n+catch (Exception e) {}\n",
                "resilience",
                "demo-repo"
        ));
        assertThat(report.contractVersion()).isEqualTo("1.0.0");
        assertThat(report.findings()).isNotEmpty();
        assertThat(report.iterativeImprovement()).isNotBlank();
    }
}
