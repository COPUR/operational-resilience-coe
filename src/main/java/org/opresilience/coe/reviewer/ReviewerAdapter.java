package org.opresilience.coe.reviewer;

import org.opresilience.coe.contract.ContractModels;

public interface ReviewerAdapter {
    String role();

    String axis();

    String systemPrompt(ContractModels.Checklist checklist);

    ContractModels.ReviewReport review(ContractModels.ReviewRequest request, ContractModels.Checklist checklist);
}
