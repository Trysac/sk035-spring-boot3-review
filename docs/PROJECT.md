# Project

`spring-boot3-review` (`sk035`) is a static review of Spring Boot 3 backends: transaction proxy
pitfalls, JPA N+1, Spring Security gaps, missing idempotency and input limits, plain-text secrets
and Actuator exposure. It reads Java and Kotlin sources and application configuration.

Rules are identified as `SK035-Rnn`; [rules.md](rules.md) lists them and [usage.md](usage.md) shows
the command line. The lite skill in `skill/` works without a build.
