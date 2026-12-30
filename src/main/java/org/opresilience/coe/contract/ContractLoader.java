package org.opresilience.coe.contract;

import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class ContractLoader {
    public static final String CONTRACT_VERSION = "1.0.0";
    private static final String BASE = "contracts/v" + CONTRACT_VERSION + "/";

    private final ObjectMapper objectMapper;
    private final Schema checklistSchema;
    private final Schema findingsSchema;

    public ContractLoader(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        SchemaRegistry registry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);
        this.checklistSchema = registry.getSchema(readClasspathText(BASE + "checklist.schema.json"), InputFormat.JSON);
        this.findingsSchema = registry.getSchema(readClasspathText(BASE + "findings.schema.json"), InputFormat.JSON);
    }

    public ContractModels.Checklist loadResilienceChecklist() {
        String rawJson = readClasspathText(BASE + "resilience-checklist.json");
        List<String> errors = validateChecklistJson(rawJson);
        if (!errors.isEmpty()) {
            throw new ContractViolationException("Checklist schema validation failed: " + String.join("; ", errors));
        }
        return objectMapper.readValue(rawJson, ContractModels.Checklist.class);
    }

    public ContractModels.ContractManifest loadManifest() {
        String rawJson = readClasspathText(BASE + "manifest.json");
        return objectMapper.readValue(rawJson, ContractModels.ContractManifest.class);
    }

    public List<String> validateChecklistJson(String checklistJson) {
        return checklistSchema.validate(checklistJson, InputFormat.JSON)
                .stream()
                .map(Error::toString)
                .toList();
    }

    public List<String> validateFindingsJson(String findingsJson) {
        return findingsSchema.validate(findingsJson, InputFormat.JSON)
                .stream()
                .map(Error::toString)
                .toList();
    }

    public void verifyManifestDigests(Path rootDir) {
        Path manifestFile = rootDir.resolve(BASE + "manifest.json");
        ContractModels.ContractManifest manifest;
        try {
            String raw = Files.isRegularFile(manifestFile)
                    ? Files.readString(manifestFile, StandardCharsets.UTF_8)
                    : readClasspathText(BASE + "manifest.json");
            manifest = objectMapper.readValue(raw, ContractModels.ContractManifest.class);
        } catch (IOException ex) {
            throw new ContractViolationException("Failed to read contract manifest: " + ex.getMessage(), ex);
        }

        for (ContractModels.ArtifactDigest artifact : manifest.artifacts()) {
            Path target = rootDir.resolve(artifact.path());
            if (!Files.isRegularFile(target)) {
                throw new ContractViolationException("Missing contract artifact: " + artifact.path());
            }
            try {
                String actual = sha256Hex(Files.readAllBytes(target));
                if (!actual.equalsIgnoreCase(artifact.sha256())) {
                    throw new ContractViolationException(
                            "Contract artifact digest mismatch for " + artifact.path()
                                    + ": expected " + artifact.sha256() + ", got " + actual
                    );
                }
            } catch (IOException ex) {
                throw new ContractViolationException("Failed to hash artifact " + artifact.path(), ex);
            }
        }
    }

    public String sha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private static String readClasspathText(String path) {
        ClassPathResource res = new ClassPathResource(path);
        try (InputStream in = res.getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new ContractViolationException("Missing contract resource on classpath: " + path, ex);
        }
    }
}
