package org.opresilience.coe.api;

import org.opresilience.coe.contract.ContractLoader;
import org.opresilience.coe.contract.ContractModels;
import org.opresilience.coe.reviewer.ReviewEngine;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Operational Resilience CoE v1", description = "Versioned PR review and contract v1.0.0 endpoints")
public class ReviewController {

    private final ReviewEngine reviewEngine;
    private final ContractLoader contractLoader;

    public ReviewController(ReviewEngine reviewEngine, ContractLoader contractLoader) {
        this.reviewEngine = reviewEngine;
        this.contractLoader = contractLoader;
    }

    @PostMapping(value = "/reviews", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Score a PR diff using the selected CoE reviewer")
    @ApiResponse(responseCode = "200", description = "Schema-valid findings report for contract v1.0.0")
    @ApiResponse(responseCode = "400", description = "Empty/invalid PR diff or unsupported reviewer role")
    public ContractModels.ReviewReport review(@RequestBody ContractModels.ReviewRequest request) {
        return reviewEngine.review(request);
    }

    @GetMapping(value = "/contracts/1.0.0", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get semver contract v1.0.0 manifest and SHA-256 artifact digests")
    public ContractModels.ContractManifest contractManifest() {
        return contractLoader.loadManifest();
    }

    @GetMapping(value = "/contracts/1.0.0/checklist", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get machine-readable resilience checklist for contract v1.0.0")
    public ContractModels.Checklist resilienceChecklist() {
        return contractLoader.loadResilienceChecklist();
    }
}
