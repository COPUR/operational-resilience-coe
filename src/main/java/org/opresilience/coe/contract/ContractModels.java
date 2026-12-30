package org.opresilience.coe.contract;

import java.util.List;

public final class ContractModels {
    private ContractModels() {}

    public enum Severity {
        CRITICAL, HIGH, MEDIUM, LOW, INFO
    }

    public record ChecklistItem(
            String id,
            String axis,
            String title,
            String description,
            Severity defaultSeverity,
            String patternHint
    ) {}

    public record Checklist(
            String contractVersion,
            String reviewer,
            String axis,
            List<ChecklistItem> items
    ) {}

    public record ReviewRequest(
            String prId,
            String diff,
            String reviewerRole,
            String repository
    ) {}

    public record ReviewFinding(
            String id,
            String ruleId,
            String axis,
            Severity severity,
            String title,
            String location,
            String recommendation,
            String iterativeImprovement
    ) {}

    public record ReviewReport(
            String contractVersion,
            String reviewer,
            String prId,
            String provider,
            String model,
            String summary,
            String iterativeImprovement,
            String generatedAt,
            List<ReviewFinding> findings
    ) {}

    public record ArtifactDigest(
            String path,
            String mediaType,
            String sha256
    ) {}

    public record ContractManifest(
            String contractVersion,
            String tag,
            List<ArtifactDigest> artifacts
    ) {}
}
