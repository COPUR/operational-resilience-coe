@PLT-722 @UC-COE-01 @COE-FS-01 @COE-F01 @p0 @contract
Feature: Neutral namespace and automatic contract release
  As the owner of a standalone CoE product
  I want a neutral Java namespace and an automatic first contract release
  So that the product is anonymous and consumers can pin contract v1.0.0

  @happy
  Scenario: Product uses a neutral namespace
    Given the reworked branch of PR #1
    When tracked files and paths are inspected
    Then all main and test Java sources are under org.opresilience.coe
    And the Maven groupId is org.opresilience

  @negative
  Scenario: Personal or hosting account names are detected outside repository URLs
    Given a tracked file containing a personal name or the hosting account name outside a repository URL
    When the anonymity check runs
    Then the check fails and reports the file
    And references to the product's own repository URL are allowed

  @happy @contract
  Scenario: First contract release is published after merge
    Given a merge to main with contract version 1.0.0 and no tag v1.0.0
    When the release workflow runs
    Then it verifies the manifest digests and creates tag v1.0.0 and its release

  @negative @contract
  Scenario: Existing release is never overwritten
    Given tag v1.0.0 already exists
    When the release workflow runs on a later merge to main
    Then it does not move the tag or overwrite the published release

  @negative @contract
  Scenario: Digest mismatch prevents release
    Given a contract artifact whose digest differs from the manifest
    When the release workflow runs
    Then no tag or release is created
