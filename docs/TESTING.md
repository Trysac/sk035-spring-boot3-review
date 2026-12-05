# Testing

- `java scripts/Check.java` runs the tests with JaCoCo and fails below 80 % line coverage.
- `src/test/java/sb3review/TestMain.java` drives the CLI over `testdata/`: every rule has a positive
  fixture that must raise it and a negative fixture that must stay clean; it also checks exit
  codes, flags, profiles and output determinism.
- `HarnessTest.java` runs the unit and e2e checks under JUnit 5 and fails with the list of failed
  checks.
- `sh scripts/check.sh` is the legacy javac-only gate; it also checks the lite skill script.
