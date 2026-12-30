package org.opresilience.coe.reviewer;

import java.util.Optional;

public interface ReviewLlmGateway {
    boolean isConfigured();

    Optional<String> complete(String systemPrompt, String userPrompt);
}
