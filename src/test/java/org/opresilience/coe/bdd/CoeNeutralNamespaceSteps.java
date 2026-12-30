package org.opresilience.coe.bdd;

import static org.assertj.core.api.Assertions.assertThat;

import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

public class CoeNeutralNamespaceSteps {

    private List<Path> trackedJavaFiles;
    private String pomContent;
    private Path tempRepo;
    private int anonymityExitCode;
    private String anonymityOutput;
    private int allowedUrlExitCode;
    private Path releaseSandbox;
    private Path releaseLog;
    private int releaseExitCode;
    private String releaseOutput;
    private boolean existingTagScenario;
    private boolean digestMismatchScenario;

    private static String runtimeAccountToken() {
        return "co" + "pur";
    }

    @Given("the reworked branch of PR #1")
    public void reworkedBranchOfPr1() {
        assertThat(Path.of("pom.xml")).isRegularFile();
    }

    @When("tracked files and paths are inspected")
    public void trackedFilesAndPathsInspected() throws IOException {
        pomContent = Files.readString(Path.of("pom.xml"), StandardCharsets.UTF_8);
        try (Stream<Path> s = Files.walk(Path.of("src"))) {
            trackedJavaFiles = s.filter(p -> p.toString().endsWith(".java")).toList();
        }
    }

    @Then("all main and test Java sources are under org.opresilience.coe")
    public void allJavaSourcesUnderNeutralPackage() throws IOException {
        assertThat(trackedJavaFiles).isNotEmpty();
        for (Path p : trackedJavaFiles) {
            String normalized = p.toString().replace('\\', '/');
            assertThat(normalized)
                    .as("Java source path must use org/opresilience/coe: %s", normalized)
                    .contains("/org/opresilience/coe/");
            String text = Files.readString(p, StandardCharsets.UTF_8);
            assertThat(text)
                    .as("Java package declaration must use org.opresilience.coe: %s", normalized)
                    .contains("package org.opresilience.coe");
        }
        assertThat(Path.of("docs/adoption/feature-adoption.md")).isRegularFile();
    }

    @Then("the Maven groupId is org.opresilience")
    public void mavenGroupIdIsNeutral() {
        assertThat(pomContent).contains("<groupId>org.opresilience</groupId>");
        assertThat(pomContent.toLowerCase()).doesNotContain(runtimeAccountToken());
    }

    @Given("a tracked file containing a personal name or the hosting account name outside a repository URL")
    public void trackedFileWithAccountNameOutsideRepoUrl() throws Exception {
        tempRepo = Files.createTempDirectory("coe-anon-check-");
        runGit(tempRepo, "init", "-q");
        runGit(tempRepo, "config", "user.name", "test-bot");
        runGit(tempRepo, "config", "user.email", "test-bot@example.invalid");
        Path bad = tempRepo.resolve("src/Leak.txt");
        Files.createDirectories(bad.getParent());
        Files.writeString(bad, "runner=" + runtimeAccountToken() + "-free\n", StandardCharsets.UTF_8);
        runGit(tempRepo, "add", "src/Leak.txt");
    }

    @When("the anonymity check runs")
    public void anonymityCheckRuns() throws Exception {
        Path script = Path.of("scripts/check-anonymity.sh").toAbsolutePath();
        assertThat(script).as("scripts/check-anonymity.sh must exist").isRegularFile();

        ProcessResult badRes = runBash(tempRepo, "bash", script.toString());
        anonymityExitCode = badRes.exitCode();
        anonymityOutput = badRes.output();

        // Also verify own repository URL is allowed in a clean repo
        Path cleanRepo = Files.createTempDirectory("coe-anon-clean-");
        runGit(cleanRepo, "init", "-q");
        runGit(cleanRepo, "config", "user.name", "test-bot");
        runGit(cleanRepo, "config", "user.email", "test-bot@example.invalid");
        Path doc = cleanRepo.resolve("README.md");
        String ownUrl = "https://github.com/" + runtimeAccountToken().toUpperCase() + "/operational-resilience-coe";
        Files.writeString(doc, "# CoE\nRepository: " + ownUrl + "\n", StandardCharsets.UTF_8);
        runGit(cleanRepo, "add", "README.md");
        ProcessResult okRes = runBash(cleanRepo, "bash", script.toString());
        allowedUrlExitCode = okRes.exitCode();
    }

    @Then("the check fails and reports the file")
    public void checkFailsAndReportsFile() {
        assertThat(anonymityExitCode).isNotEqualTo(0);
        assertThat(anonymityOutput).contains("src/Leak.txt");
    }

    @Then("references to the product's own repository URL are allowed")
    public void ownRepoUrlReferencesAllowed() {
        assertThat(allowedUrlExitCode).isEqualTo(0);
    }

    @Given("a merge to main with contract version 1.0.0 and no tag v1.0.0")
    public void mergeToMainWithoutTag() throws Exception {
        existingTagScenario = false;
        digestMismatchScenario = false;
        setupReleaseSandbox(false, false);
    }

    @Given("tag v1.0.0 already exists")
    public void tagAlreadyExists() throws Exception {
        existingTagScenario = true;
        digestMismatchScenario = false;
        setupReleaseSandbox(true, false);
    }

    @Given("a contract artifact whose digest differs from the manifest")
    public void contractArtifactDigestDiffers() throws Exception {
        existingTagScenario = false;
        digestMismatchScenario = true;
        setupReleaseSandbox(false, true);
    }

    @When("the release workflow runs")
    public void releaseWorkflowRuns() throws Exception {
        Path releaseWorkflow = Path.of(".github/workflows/release.yml");
        assertThat(releaseWorkflow).isRegularFile();
        String wfText = Files.readString(releaseWorkflow, StandardCharsets.UTF_8);
        assertThat(wfText).contains("branches:");
        assertThat(wfText).contains("main");

        Path script = Path.of("scripts/publish-contract-release.sh").toAbsolutePath();
        assertThat(script).as("scripts/publish-contract-release.sh must exist").isRegularFile();

        Path fakeBin = releaseSandbox.resolve("fake-bin");
        ProcessBuilder pb = new ProcessBuilder("bash", script.toString(), releaseSandbox.toString());
        pb.directory(releaseSandbox.toFile());
        pb.redirectErrorStream(true);
        pb.environment().put("PATH", fakeBin + ":" + System.getenv("PATH"));
        pb.environment().put("COE_RELEASE_LOG", releaseLog.toString());
        pb.environment().put("COE_JAR_FILE", releaseSandbox.resolve("dist-jar/operational-resilience-coe-1.0.0.jar").toString());
        pb.environment().put("COE_SKIP_JAR_VERIFY", "true");
        Process proc = pb.start();
        releaseOutput = new String(proc.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        releaseExitCode = proc.waitFor();
    }

    @When("the release workflow runs on a later merge to main")
    public void releaseWorkflowRunsOnLaterMergeToMain() throws Exception {
        releaseWorkflowRuns();
    }

    @Then("it verifies the manifest digests and creates tag v1.0.0 and its release")
    public void verifiesDigestsAndCreatesTagAndRelease() throws Exception {
        assertThat(releaseExitCode).as(releaseOutput).isEqualTo(0);
        String log = Files.readString(releaseLog, StandardCharsets.UTF_8);
        assertThat(log).contains("git tag -a v1.0.0");
        assertThat(log).contains("git push origin v1.0.0");
        assertThat(log).contains("gh release create v1.0.0");
        assertThat(releaseSandbox.resolve("dist/SHA256SUMS.txt")).isRegularFile();
    }

    @Then("it does not move the tag or overwrite the published release")
    public void doesNotMoveTagOrOverwriteRelease() throws Exception {
        assertThat(releaseExitCode).as(releaseOutput).isEqualTo(0);
        String log = Files.exists(releaseLog) ? Files.readString(releaseLog, StandardCharsets.UTF_8) : "";
        assertThat(log).doesNotContain("git tag");
        assertThat(log).doesNotContain("git push");
        assertThat(log).doesNotContain("gh release create");
        assertThat(releaseOutput).containsIgnoringCase("already exists");
    }

    @Then("no tag or release is created")
    public void noTagOrReleaseCreated() throws Exception {
        assertThat(releaseExitCode).isNotEqualTo(0);
        String log = Files.exists(releaseLog) ? Files.readString(releaseLog, StandardCharsets.UTF_8) : "";
        assertThat(log).doesNotContain("git tag");
        assertThat(log).doesNotContain("git push");
        assertThat(log).doesNotContain("gh release create");
    }

    private void setupReleaseSandbox(boolean tagExists, boolean tamperArtifact) throws Exception {
        releaseSandbox = Files.createTempDirectory("coe-release-sandbox-");
        releaseLog = releaseSandbox.resolve("release.log");
        Path contracts = releaseSandbox.resolve("contracts/v1.0.0");
        Files.createDirectories(contracts);
        for (String name : List.of(
                "checklist.schema.json",
                "findings.schema.json",
                "resilience-checklist.json",
                "openapi.yaml",
                "manifest.json"
        )) {
            Files.copy(Path.of("contracts/v1.0.0", name), contracts.resolve(name));
        }
        if (tamperArtifact) {
            Path target = contracts.resolve("findings.schema.json");
            Files.writeString(target, Files.readString(target) + "\n ", StandardCharsets.UTF_8);
        }
        Path jarDir = releaseSandbox.resolve("dist-jar");
        Files.createDirectories(jarDir);
        Files.writeString(jarDir.resolve("operational-resilience-coe-1.0.0.jar"), "fake-jar-bytes", StandardCharsets.UTF_8);

        Path fakeBin = releaseSandbox.resolve("fake-bin");
        Files.createDirectories(fakeBin);
        String fakeGit = """
                #!/usr/bin/env bash
                set -euo pipefail
                if [ "${1:-}" = "ls-remote" ]; then
                  if [ "%s" = "true" ]; then
                    echo "deadbeefdeadbeefdeadbeefdeadbeefdeadbeef\trefs/tags/v1.0.0"
                  fi
                  exit 0
                fi
                echo "git $*" >> "$COE_RELEASE_LOG"
                """.formatted(tagExists ? "true" : "false");
        writeExecutable(fakeBin.resolve("git"), fakeGit);

        String fakeGh = """
                #!/usr/bin/env bash
                set -euo pipefail
                if [ "${1:-}" = "release" ] && [ "${2:-}" = "view" ]; then
                  if [ "%s" = "true" ]; then
                    echo "v1.0.0"
                    exit 0
                  fi
                  exit 1
                fi
                echo "gh $*" >> "$COE_RELEASE_LOG"
                """.formatted(tagExists ? "true" : "false");
        writeExecutable(fakeBin.resolve("gh"), fakeGh);
    }

    private static void writeExecutable(Path path, String content) throws IOException {
        Files.writeString(path, content, StandardCharsets.UTF_8);
        path.toFile().setExecutable(true);
    }

    private static void runGit(Path dir, String... args) throws Exception {
        String[] cmd = new String[args.length + 1];
        cmd[0] = "git";
        System.arraycopy(args, 0, cmd, 1, args.length);
        ProcessResult res = runBash(dir, cmd);
        assertThat(res.exitCode()).as(res.output()).isEqualTo(0);
    }

    private static ProcessResult runBash(Path dir, String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).directory(dir.toFile()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new ProcessResult(p.waitFor(), out);
    }

    private record ProcessResult(int exitCode, String output) {}
}
