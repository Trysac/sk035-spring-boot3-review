# Process log

## Time
- Start: 2026-12-03T01:28:49Z
- End: 2026-12-03T01:39:12Z
- Total: about 20 minutes of build time

## Tokens
Builder agent (Sonnet) total for its first assignment: 123,372 tokens and 147 tool calls across 4 repos (sk039, sk045, sk046, sk035), about 30,800 tokens per repo. The orchestrator measured this from the agent usage report; per-repo values are an even split, not separate measurements.

## Errors, causes and fixes
| step | error | cause | fix |
| --- | --- | --- | --- |
| fixtures | clean fixture reported an R01 self-invocation | AccountService.close() called the public transactional archive() on the same class | removed that call from the fixture; the scanner was right |
| tests | ClassNotFoundException when running TestMain | java on Windows uses ; as the classpath separator | check.sh compiles main and test classes into one directory so no separator is needed |
| lite script | clean fixture flagged CSRF disabled | the justification sits in a comment on the previous line | track the previous comment line and the STATELESS policy |
| lite script | Actuator include "*" not found | the quote before the star was not in the character class | added quote characters to the class |
| pro script | clean fixture flagged R05 on /public/** | broad-prefix rule had no exemption | exempted /public/ routes |
| pro script | dev profile detection matched the path | the regex ran on the whole path (testdata contains test) | match the base file name only |
| pro script | self-invocation not found | this.audit() call has a dot, which the plain-call regex skips | added an explicit this.name( rule |

## Decisions
- The Java scanner is heuristic and line based: comments stripped, statements joined by paren depth, then per-rule checks.
- Profile batch skips R02, R04, R05, R06 and R07; R01, R03 and R08 stay.
- Single-controller fixtures also get the low project-level R07 rate-limit finding, so tests check rule presence, not counts.
- Secrets are masked to the first 4 characters plus ****; dev, local, test, h2, docker, demo and sample profile files lower R08 to medium.
- The lite awk scanner covers R01 (private), R02, R03 (EAGER), R04, R05, R06 and R08; the pro scanner adds self-invocation, loop reads, broad permitAll, R07 partial and severity.
- No Maven or Gradle: plain javac with an own TestMain harness.

## Verification
- scripts/check.sh green: 36 unit tests, 31 e2e tests, exit codes, determinism, lite script on fixtures, pro tests.
- Pro scripts run once on the fixtures: scan.sh on r01-self reported R01 medium for audit(); on r03-eager R03 high plus a loop R03 medium; on r08-secrets R08 with masked values (Sup3****) and the Actuator exposure; on clean it printed No findings with exit 0; on the batch fixture with --profile batch it kept R01 and R08 and omitted R02 and R04.
- Pro tests/run.sh: 23 passed, 0 failed.
