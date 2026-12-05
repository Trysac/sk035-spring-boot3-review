# AGENTS.md

Instructions for coding agents (and humans) working on `spring-boot3-review` (`sk035`).

## Commands

| Task | Command |
|---|---|
| Full quality gate | `java scripts/Check.java` |
| Format | `mvn -q spotless:apply` |
| Compile and lint (Error Prone, `-Werror`) | `mvn -q test-compile` |
| Tests only | `mvn -q test` |
| CLI classes | `javac -d out src/main/java/sb3review/*.java` |

The gate runs, in order: google-java-format check (Spotless), javac with Error Prone and
`-Xlint:all -Werror` (doclint on public API), semgrep, tests with at least 80 % line coverage
(JaCoCo), the docs manifest, gitleaks and the dependency audit. It needs a JDK 21 and Maven 3.9.

## Layout

| Path | Contents |
|---|---|
| `src/main/java/sb3review/` | `Main` (CLI), `Src` (source loading and masking), `Config` (YAML and properties flattening), `Rules` (SK035-R01 to R08), `Render` (Markdown and JSON), `Finding`. |
| `src/test/java/sb3review/` | `TestMain` (fixture-driven checks) wrapped by the JUnit test `HarnessTest`. |
| `testdata/` | Positive and negative fixtures per rule. |
| `skill/` | The agent skill, including the lite `scan.sh` script. |
| `scripts/` | Factory-owned gate scripts; do not edit (except the legacy `check.sh`). |

## Conventions

- Java 21, standard library only at runtime.
- Never weaken a gate: no `@SuppressWarnings`, no threshold changes, no deleted tests.
- Every rule change ships with positive and negative fixtures in `testdata/`.
- Secrets in reports are always masked.
- Conventional commits.
