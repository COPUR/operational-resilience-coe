package org.opresilience.coe.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "coe")
public record CoeProperties(
        @DefaultValue("1.0.0") String contractVersion,
        @DefaultValue("resilience") String defaultReviewer,
        @DefaultValue Provider provider,
        @DefaultValue("200000") int maxDiffChars
) {
    public record Provider(
            @DefaultValue("gemini") String name,
            @DefaultValue("gemini-2.5-flash") String model
    ) {}
}
