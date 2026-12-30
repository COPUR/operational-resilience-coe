package org.opresilience.coe.cli;

import org.opresilience.coe.contract.ContractLoader;
import org.opresilience.coe.contract.ContractModels;
import org.opresilience.coe.contract.ContractViolationException;
import org.opresilience.coe.reviewer.InvalidReviewInputException;
import org.opresilience.coe.reviewer.ReviewEngine;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class CliReviewRunner {

    private final ReviewEngine reviewEngine;
    private final ContractLoader contractLoader;
    private final ObjectMapper objectMapper;

    public CliReviewRunner(
            ReviewEngine reviewEngine,
            ContractLoader contractLoader,
            ObjectMapper objectMapper
    ) {
        this.reviewEngine = reviewEngine;
        this.contractLoader = contractLoader;
        this.objectMapper = objectMapper;
    }

    public int execute(String[] args, PrintStream out, PrintStream err) {
        String diffFile = null;
        String inlineDiff = null;
        String prId = "CLI-PR";
        String reviewer = "resilience";
        String repository = "standalone";
        String verifyManifestDir = null;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--cli" -> { /* mode marker */ }
                case "--diff-file" -> diffFile = nextValue(args, ++i, "--diff-file");
                case "--diff" -> inlineDiff = nextValue(args, ++i, "--diff");
                case "--pr-id" -> prId = nextValue(args, ++i, "--pr-id");
                case "--reviewer" -> reviewer = nextValue(args, ++i, "--reviewer");
                case "--repo" -> repository = nextValue(args, ++i, "--repo");
                case "--verify-manifest" -> verifyManifestDir = nextValue(args, ++i, "--verify-manifest");
                default -> {
                    writeError(err, "unknown_argument", "Unknown CLI argument: " + args[i]);
                    return 2;
                }
            }
        }

        if (verifyManifestDir != null) {
            try {
                contractLoader.verifyManifestDigests(Path.of(verifyManifestDir));
                out.println(objectMapper.writeValueAsString(Map.of(
                        "status", "verified",
                        "contractVersion", ContractLoader.CONTRACT_VERSION
                )));
                return 0;
            } catch (ContractViolationException ex) {
                writeError(err, "manifest_verification_failed", ex.getMessage());
                return 3;
            }
        }

        String diffText = inlineDiff;
        if (diffFile != null) {
            Path p = Path.of(diffFile);
            if (!Files.isRegularFile(p)) {
                writeError(err, "diff_file_not_found", "Diff file does not exist: " + diffFile);
                return 2;
            }
            try {
                diffText = Files.readString(p, StandardCharsets.UTF_8);
            } catch (IOException ex) {
                writeError(err, "diff_file_unreadable", "Could not read diff file: " + ex.getMessage());
                return 2;
            }
        }

        try {
            ContractModels.ReviewReport report = reviewEngine.review(
                    new ContractModels.ReviewRequest(prId, diffText, reviewer, repository)
            );
            out.println(objectMapper.writeValueAsString(report));
            return 0;
        } catch (InvalidReviewInputException ex) {
            writeError(err, "invalid_input", ex.getMessage());
            return 2;
        } catch (ContractViolationException ex) {
            writeError(err, "contract_violation", ex.getMessage());
            return 3;
        }
    }

    private static String nextValue(String[] args, int index, String flag) {
        if (index >= args.length) {
            throw new IllegalArgumentException("Missing value for " + flag);
        }
        return args[index];
    }

    private void writeError(PrintStream err, String code, String message) {
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("error", code);
        payload.put("message", message);
        err.println(objectMapper.writeValueAsString(payload));
    }
}
