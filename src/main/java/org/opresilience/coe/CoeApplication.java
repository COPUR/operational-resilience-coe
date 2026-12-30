package org.opresilience.coe;

import org.opresilience.coe.cli.CliReviewRunner;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.ConfigurableApplicationContext;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CoeApplication {

    public static void main(String[] args) {
        if (isCliInvocation(args)) {
            int exitCode = runCli(args);
            System.exit(exitCode);
        }
        SpringApplication app = new SpringApplication(CoeApplication.class);
        app.run(buildSpringArgs(args, System.getenv(), false));
    }

    static boolean isCliInvocation(String[] args) {
        return Arrays.stream(args).anyMatch(a ->
                "--cli".equals(a) || "--diff-file".equals(a) || "--diff".equals(a) || "--verify-manifest".equals(a)
        );
    }

    static boolean hasLiveApiKey(Map<String, String> env) {
        String googleKey = env.get("GOOGLE_GENAI_API_KEY");
        String geminiKey = env.get("GEMINI_API_KEY");
        return (googleKey != null && !googleKey.isBlank()) || (geminiKey != null && !geminiKey.isBlank());
    }

    static String[] buildSpringArgs(String[] originalArgs, Map<String, String> env, boolean cliMode) {
        List<String> springArgs = new ArrayList<>();
        if (!cliMode) {
            springArgs.addAll(Arrays.asList(originalArgs));
        } else {
            springArgs.add("--logging.level.root=OFF");
        }
        if (!hasLiveApiKey(env)) {
            springArgs.add("--spring.ai.model.chat=none");
        }
        return springArgs.toArray(String[]::new);
    }

    static int runCli(String[] args) {
        SpringApplication app = new SpringApplication(CoeApplication.class);
        app.setWebApplicationType(WebApplicationType.NONE);
        app.setBannerMode(Banner.Mode.OFF);
        try (ConfigurableApplicationContext ctx = app.run(buildSpringArgs(args, System.getenv(), true))) {
            CliReviewRunner runner = ctx.getBean(CliReviewRunner.class);
            return runner.execute(args, System.out, System.err);
        }
    }
}
