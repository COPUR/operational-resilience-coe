package org.opresilience.coe.reviewer;

import org.opresilience.coe.config.CoeProperties;
import org.opresilience.coe.contract.ContractLoader;
import org.opresilience.coe.contract.ContractModels;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class ResilienceReviewerAdapter implements ReviewerAdapter {

    private static final Pattern DIFF_FILE_PATTERN = Pattern.compile("^\\+\\+\\+ b/(.+)$", Pattern.MULTILINE);

    private final ReviewLlmGateway llmGateway;
    private final CoeProperties properties;
    private final ObjectMapper objectMapper;

    public ResilienceReviewerAdapter(
            ReviewLlmGateway llmGateway,
            CoeProperties properties,
            ObjectMapper objectMapper
    ) {
        this.llmGateway = llmGateway;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public String role() {
        return "resilience";
    }

    @Override
    public String axis() {
        return "Operational Excellence, Resilience & Reliability";
    }

    @Override
    public String systemPrompt(ContractModels.Checklist checklist) {
        StringBuilder sb = new StringBuilder();
        sb.append("You are the Operational Resilience CoE reviewer (role=resilience, contract=")
                .append(checklist.contractVersion())
                .append("). Evaluate the Pull Request diff against these machine-readable rules and return ")
                .append("strict JSON matching findings.schema.json with at least one small measurable iterative improvement:\n");
        for (ContractModels.ChecklistItem item : checklist.items()) {
            sb.append("- ").append(item.id())
                    .append(" [").append(item.defaultSeverity()).append("] ")
                    .append(item.title()).append(": ").append(item.description()).append("\n");
        }
        return sb.toString();
    }

    @Override
    public ContractModels.ReviewReport review(
            ContractModels.ReviewRequest request,
            ContractModels.Checklist checklist
    ) {
        String prId = (request.prId() == null || request.prId().isBlank()) ? "PR-UNKNOWN" : request.prId().trim();
        String provider = properties.provider().name();
        String model = properties.provider().model();

        if (llmGateway.isConfigured()) {
            Optional<ContractModels.ReviewReport> llmReport = tryLlmReview(request, checklist, prId, provider, model);
            if (llmReport.isPresent()) {
                return llmReport.get();
            }
        }

        List<ContractModels.ReviewFinding> findings = analyzeHeuristically(request.diff(), checklist);
        String topImprovement = findings.getFirst().iterativeImprovement();
        String summary = "Resilience review completed for " + prId
                + " with " + findings.size() + " finding(s) under contract " + ContractLoader.CONTRACT_VERSION + ".";

        return new ContractModels.ReviewReport(
                ContractLoader.CONTRACT_VERSION,
                role(),
                prId,
                provider,
                model,
                summary,
                topImprovement,
                Instant.now().toString(),
                findings
        );
    }

    private Optional<ContractModels.ReviewReport> tryLlmReview(
            ContractModels.ReviewRequest request,
            ContractModels.Checklist checklist,
            String prId,
            String provider,
            String model
    ) {
        String userPrompt = "PR ID: " + prId + "\nDiff:\n" + request.diff();
        Optional<String> rawOpt = llmGateway.complete(systemPrompt(checklist), userPrompt);
        if (rawOpt.isEmpty()) {
            return Optional.empty();
        }
        try {
            String cleaned = stripCodeFence(rawOpt.get());
            JsonNode node = objectMapper.readTree(cleaned);
            if (!node.has("findings") || !node.get("findings").isArray() || node.get("findings").isEmpty()) {
                return Optional.empty();
            }
            List<ContractModels.ReviewFinding> parsed = new ArrayList<>();
            int idx = 1;
            for (JsonNode f : node.get("findings")) {
                parsed.add(new ContractModels.ReviewFinding(
                        f.path("id").asString("F-RES-" + idx),
                        f.path("ruleId").asString("COE-RES-05"),
                        f.path("axis").asString(axis()),
                        ContractModels.Severity.valueOf(f.path("severity").asString("MEDIUM").toUpperCase()),
                        f.path("title").asString("Resilience improvement"),
                        f.path("location").asString(detectPrimaryLocation(request.diff())),
                        f.path("recommendation").asString("Add bounded timeout and structured error handling."),
                        f.path("iterativeImprovement").asString("Add one resilience safeguard with a unit test.")
                ));
                idx++;
            }
            String summary = node.path("summary").asString(
                    "Resilience review completed via " + provider + " for " + prId + "."
            );
            String iterativeImprovement = node.path("iterativeImprovement")
                    .asString(parsed.getFirst().iterativeImprovement());
            return Optional.of(new ContractModels.ReviewReport(
                    ContractLoader.CONTRACT_VERSION,
                    role(),
                    prId,
                    provider,
                    model,
                    summary,
                    iterativeImprovement,
                    Instant.now().toString(),
                    parsed
            ));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private List<ContractModels.ReviewFinding> analyzeHeuristically(String diff, ContractModels.Checklist checklist) {
        String location = detectPrimaryLocation(diff);
        List<ContractModels.ReviewFinding> findings = new ArrayList<>();
        String lower = diff.toLowerCase();
        int seq = 1;

        for (ContractModels.ChecklistItem item : checklist.items()) {
            if ("baseline".equalsIgnoreCase(item.patternHint())) {
                continue;
            }
            if (matchesAnyHint(lower, item.patternHint())) {
                findings.add(new ContractModels.ReviewFinding(
                        "F-RES-" + seq++,
                        item.id(),
                        item.axis(),
                        item.defaultSeverity(),
                        item.title(),
                        location,
                        item.description(),
                        "Apply " + item.id() + " (" + item.title() + ") with a targeted regression test in this PR."
                ));
            }
        }

        if (findings.isEmpty()) {
            ContractModels.ChecklistItem baseline = checklist.items().stream()
                    .filter(i -> "COE-RES-05".equals(i.id()))
                    .findFirst()
                    .orElse(checklist.items().getFirst());
            findings.add(new ContractModels.ReviewFinding(
                    "F-RES-1",
                    baseline.id(),
                    baseline.axis(),
                    baseline.defaultSeverity(),
                    baseline.title(),
                    location,
                    baseline.description(),
                    "Document explicit timeout, idempotency, or fallback invariant for the touched path in this PR."
            ));
        }
        return findings;
    }

    private static boolean matchesAnyHint(String lowerDiff, String patternHint) {
        for (String token : patternHint.split("\\|")) {
            String needle = token.trim().toLowerCase();
            if (!needle.isEmpty() && lowerDiff.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private static String detectPrimaryLocation(String diff) {
        Matcher m = DIFF_FILE_PATTERN.matcher(diff);
        if (m.find()) {
            return m.group(1).trim();
        }
        return "pr-diff";
    }

    private static String stripCodeFence(String raw) {
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }
}
