# Stack

| Choice | Why |
|---|---|
| Java 21 | Matches the projects it reviews; records and text blocks keep the code short. |
| Java standard library only | No runtime dependencies to audit or update. |
| Maven, factory layout (`scripts/Check.java`) | The factory gate layout for Java. |
| google-java-format (Spotless), Error Prone, semgrep | Format and lint gates. |
| JUnit 5 + JaCoCo | Test runner and the 80 % coverage gate. |

Rejected: a Java parser library (JavaParser) — a heavy dependency, and line-based rules over masked
source are enough for these checks.
