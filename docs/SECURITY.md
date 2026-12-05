# Security model

`spring-boot3-review` reads source and configuration files that may come from untrusted
repositories or pull requests.

1. It only reads files; it never compiles, runs or loads them.
2. It makes no network calls and has no runtime dependencies beyond the Java standard library.
3. Secrets found in configuration are masked in every output (first 4 characters plus `****`).
4. Malformed input (unknown flags, missing paths, no scannable files) exits 2 with a message on
   stderr, never a stack trace.

Reporting: see [SECURITY.md](../SECURITY.md).
