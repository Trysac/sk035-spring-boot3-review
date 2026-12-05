# 0001. Adopt the factory Maven layout for the quality gates

Status: accepted (2026-12-05)

## Context

The repository was built with `javac` and a shell script. Central CI runs the factory gate program,
which expects the Maven layout (`scripts/Check.java`, Spotless, Error Prone with `-Werror`, JaCoCo
at 80 %).

## Decision

Adopt the factory gate program unchanged. Fix the Error Prone and doclint findings in the code
instead of suppressing them. Wrap the existing `TestMain` harness in a JUnit test so coverage is
measured. Keep `scripts/check.sh` as the legacy javac gate.

## Consequences

- One gate command locally and in CI; no `@SuppressWarnings` or threshold changes.
- Contributors need a JDK 21 and Maven 3.9.
