# Usage

## CLI

```text
spring-boot3-review check <path> [--format json|md] [--min-severity low|medium|high] [--profile web|batch]
spring-boot3-review --version
spring-boot3-review --help
```

Build and run: `javac -d out src/main/java/sb3review/*.java` then `java -cp out sb3review.Main ...`.

| Flag | Default | Meaning |
| --- | --- | --- |
| `--format` | `md` | `md` or `json` |
| `--min-severity` | `low` | drop findings below this level |
| `--profile` | `web` | `batch` skips R02, R04, R05, R06 and R07 |

Scanned: `*.java`, `*.kt`, `application*.yml`, `application*.yaml`, `application*.properties`.
Skipped: `build/`, `target/`, `out/`, `.git/`, `node_modules/`, `src/test/`.

## Exit codes

0 no findings, 1 findings, 2 usage or input error (stderr starts with `error:`).

## Guarantees

- Deterministic output: files sorted, findings sorted by severity, file, line, rule.
- Paths are relative to the scanned path and use `/`.
- No network and no environment reads.
- A secret is shown as its first 4 characters plus `****`.

## JSON schema

```json
{
  "tool": "spring-boot3-review",
  "version": "1.0.0",
  "path": "testdata/r08-secrets",
  "profile": "web",
  "summary": {"files": 3, "findings": 8, "high": 5, "medium": 2, "low": 1},
  "findings": [
    {"rule": "SK035-R08", "severity": "high", "file": "src/main/resources/application.yml",
     "line": 5, "message": "...", "fix": "..."}
  ]
}
```

## Examples

```sh
sh scripts/check.sh
java -cp out sb3review.Main check testdata/clean            # exit 0
java -cp out sb3review.Main check testdata/r05-permitall    # exit 1
java -cp out sb3review.Main check testdata/empty            # exit 2
```

The scanner is heuristic and line based. A finding is a lead to verify, not a verdict.

## Related repositories

- u044-idempotency-keys: the idempotency pattern in TypeScript (R06).
- u076-sql-migration-lint: schema migration checks.
- sk036: Spring Boot 2 to 3 migration (out of scope here).
- sk041: full OAuth audit (out of scope here).
- sk043: related review skill in the same batch.
