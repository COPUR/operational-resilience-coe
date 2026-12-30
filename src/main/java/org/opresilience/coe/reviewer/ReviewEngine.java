package org.opresilience.coe.reviewer;

import org.opresilience.coe.config.CoeProperties;
import org.opresilience.coe.contract.ContractLoader;
import org.opresilience.coe.contract.ContractModels;
import org.opresilience.coe.contract.ContractViolationException;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
public class ReviewEngine {

    private final ContractLoader contractLoader;
    private final CoeProperties properties;
    private final ObjectMapper objectMapper;
    private final Map<String, ReviewerAdapter> adaptersByRole;

    public ReviewEngine(
            ContractLoader contractLoader,
            CoeProperties properties,
            ObjectMapper objectMapper,
            List<ReviewerAdapter> adapters
    ) {
        this.contractLoader = contractLoader;
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.adaptersByRole = adapters.stream()
                .collect(Collectors.toUnmodifiableMap(a -> a.role().toLowerCase(), Function.identity()));
    }

    public ContractModels.ReviewReport review(ContractModels.ReviewRequest request) {
        if (request == null || request.diff() == null || request.diff().isBlank()) {
            throw new InvalidReviewInputException("PR diff must be non-empty.");
        }
        if (request.diff().length() > properties.maxDiffChars()) {
            throw new InvalidReviewInputException(
                    "PR diff exceeds maxDiffChars budget (" + properties.maxDiffChars() + ")."
            );
        }

        String requestedRole = (request.reviewerRole() == null || request.reviewerRole().isBlank())
                ? properties.defaultReviewer()
                : request.reviewerRole().trim().toLowerCase();

        ReviewerAdapter adapter = adaptersByRole.get(requestedRole);
        if (adapter == null) {
            throw new InvalidReviewInputException("Unsupported reviewer role: " + requestedRole);
        }

        ContractModels.Checklist checklist = contractLoader.loadResilienceChecklist();
        ContractModels.ReviewReport report = adapter.review(request, checklist);

        String serialized = objectMapper.writeValueAsString(report);
        List<String> schemaErrors = contractLoader.validateFindingsJson(serialized);
        if (!schemaErrors.isEmpty()) {
            throw new ContractViolationException(
                    "Emitted findings report failed JSON Schema validation: " + String.join("; ", schemaErrors)
            );
        }
        return report;
    }
}
