package com.copur.coe.contract;

import java.nio.file.Path;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ContractLoader {
    public static final String CONTRACT_VERSION = "1.0.0";

    public ContractModels.Checklist loadResilienceChecklist() {
        throw new UnsupportedOperationException("RED stub: loadResilienceChecklist not implemented");
    }

    public ContractModels.ContractManifest loadManifest() {
        throw new UnsupportedOperationException("RED stub: loadManifest not implemented");
    }

    public List<String> validateChecklistJson(String checklistJson) {
        throw new UnsupportedOperationException("RED stub: validateChecklistJson not implemented");
    }

    public List<String> validateFindingsJson(String findingsJson) {
        throw new UnsupportedOperationException("RED stub: validateFindingsJson not implemented");
    }

    public void verifyManifestDigests(Path rootDir) {
        throw new UnsupportedOperationException("RED stub: verifyManifestDigests not implemented");
    }

    public String sha256Hex(byte[] bytes) {
        throw new UnsupportedOperationException("RED stub: sha256Hex not implemented");
    }
}
