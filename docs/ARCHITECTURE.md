# Architecture

`spring-boot3-review` is a single-process CLI. It never runs the application or connects to a
database.

1. `Main` parses arguments (`check <path>`, `--format`, `--min-severity`, `--profile`) and walks the
   path for Java, Kotlin and `application*.yml|properties` files, skipping tests and build folders.
2. `Src` loads a file and builds a masked copy where comments and string contents are blanked, so
   the rules never match inside them; it also finds classes, annotations and methods.
3. `Config` flattens YAML and properties files into dotted keys with their line numbers.
4. `Rules` applies SK035-R01 to R08; the `batch` profile skips the web rules.
5. `Render` prints Markdown or JSON; findings are sorted, so output is deterministic.

Exit codes: 0 no findings, 1 findings, 2 usage or input error.
