@PLT-701 @UC-COE-01 @COE-FS-01 @COE-F01
Feature: CoE core and contract MVP with resilience reviewer
  As the owner operating an independent Operational Resilience CoE
  I want a versioned REST API, executable jar/CLI, machine-readable schemas, and a resilience reviewer behind a provider-agnostic ChatClient
  So that every PR diff is scored consistently against contract v1.0.0 without blocking delivery or coupling to external repositories

  @happy @rest
  Scenario: Review a PR diff through the versioned REST API
    Given contract version "1.0.0" and the machine-readable checklist are loaded
    When a client posts a PR diff to the versioned review endpoint
    Then the response validates against the published findings JSON Schema
    And it lists resilience findings with severity

  @negative @rest
  Scenario: Reject an empty or invalid PR diff through the versioned REST API
    Given contract version "1.0.0" and the machine-readable checklist are loaded
    When a client posts an empty PR diff to the versioned review endpoint
    Then the API rejects the request with HTTP status 400 and a structured problem response

  @happy @cli
  Scenario: Review a PR diff in jar/CLI mode
    Given the executable jar is run with a PR diff
    When the resilience reviewer scores the diff
    Then the output is findings JSON valid for contract "1.0.0"

  @negative @cli
  Scenario: Reject an empty or unreadable PR diff in jar/CLI mode
    Given the executable jar is run with an empty PR diff
    When the resilience reviewer validates the input
    Then the CLI exits with a non-zero status code and writes a structured error

  @happy @release
  Scenario: Publish the semver contract release
    Given the contract manifest lists schemas, OpenAPI spec and jar
    When the release workflow runs for tag "v1.0.0"
    Then each artifact digest matches the manifest

  @negative @release
  Scenario: Reject a tampered contract artifact whose digest differs from the manifest
    Given the contract manifest lists schemas, OpenAPI spec and jar
    When a contract artifact digest does not match the manifest
    Then manifest verification fails with a digest mismatch error

  @negative @isolation
  Scenario: Reject a hard cross-repo dependency
    Given the CI dependency check runs
    When a non-documentation file references another repository or a submodule
    Then the check fails
