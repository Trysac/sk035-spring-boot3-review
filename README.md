# spring-boot3-review

Static review of Spring Boot 3 backends. It reads Java and Kotlin sources plus
`application*.yml|properties` and reports transaction pitfalls, JPA N+1, Spring Security gaps,
missing idempotency and input limits, and secrets in configuration. It never runs the app,
never connects to a database, and masks secrets (first 4 characters plus `****`).

Includes an agent skill (`skill/spring-boot3-review`) that works without compiling anything.

## Install

Java 21 or newer, no runtime dependencies.

```sh
javac -d out src/main/java/sb3review/*.java
java -cp out sb3review.Main --version
```

Development: `java scripts/Check.java` runs the full quality gate (needs Maven 3.9); see
[AGENTS.md](AGENTS.md).

Skill only: copy `skill/spring-boot3-review` into your agent skills folder and run `sh scripts/scan.sh path`.

## Usage

```sh
java -cp out sb3review.Main check path/to/project
java -cp out sb3review.Main check path/to/project --format json --min-severity medium
java -cp out sb3review.Main check path/to/batch-app --profile batch
```

Example output:

```text
# Spring Boot 3 review

Path: testdata/r01-private
Profile: web
Findings: 1 (high 1, medium 0, low 0)

## High

- SK035-R01 src/main/java/demo/AccountService.java:19 @Transactional on a private method ...
  Fix: ...
```

## Rules

| Rule | What |
| --- | --- |
| SK035-R01 | `@Transactional` on a private or self-invoked method |
| SK035-R02 | `@Transactional` in a controller |
| SK035-R03 | EAGER collection, or lazy collection read in a loop |
| SK035-R04 | `findAll()` without paging in a controller |
| SK035-R05 | broad `permitAll`, CSRF disabled without a reason |
| SK035-R06 | POST without idempotency or duplicate control |
| SK035-R07 | input without limits (`@Valid`, `@Size`, rate limit) |
| SK035-R08 | plain-text secrets, Actuator exposure |

The `batch` profile skips the web rules R02, R04, R05, R06 and R07.

## Exit codes

- 0 no findings
- 1 findings
- 2 usage or input error (bad flag, missing path, no scannable files)

## More

- [docs/usage.md](docs/usage.md) CLI reference and JSON schema
- [docs/rules.md](docs/rules.md) every rule with examples
- [docs/process-log.md](docs/process-log.md) how it was built
- [skill/spring-boot3-review](skill/spring-boot3-review/SKILL.md) the lite skill

Run `sh scripts/check.sh` to build and test everything. MIT licensed.
