---
name: spring-boot3-review
description: "Review Spring Boot 3 backends: @Transactional pitfalls, JPA N+1, Spring Security config, application properties, auth, idempotency and request limits. Use when reviewing Spring controllers, services or entities."
metadata:
  version: "1.0.0"
---

# Spring Boot 3 review

Review a Spring Boot 3 backend from its source files and `application*.yml|properties`. Read only.
Never run the application, never connect to a database, never print a secret in full.

## When to use

- "Review this Spring controller or service."
- Code with `@Transactional`, `@Entity`, `@OneToMany` or a `SecurityFilterChain`.
- Slow queries caused by lazy loading, or a review of `application.yml`.

## When NOT to use

- Migrating from Spring Boot 2: use spring-boot-2to3-migration.
- OAuth2 or OIDC flows in depth (PKCE, token validation): use oauth-oidc-review.
- Outbox, consumers and Kafka offsets: use outbox-idempotency.
- Slow queries confirmed by a plan: use postgres-explain-review or mysql-explain-tuning on the exported EXPLAIN.
- Kotlin coroutine code in Spring: use kotlin-server.

## Flow

1. Identify modules, controllers, services and entities.
2. Run the scanner: `sh scripts/scan.sh path/to/project`.
3. Read each high finding in context and decide if it is real (see `references/checklist.md`).
4. Propose the smallest fix: a fetch join or `@EntityGraph`, `@Size` limits, a service-layer `@Transactional`.
5. Check that security is not open by default: every route should end in `anyRequest().authenticated()`.
6. Review `application.yml` and every profile file for secrets and Actuator exposure.
7. Deliver a report ordered by severity: rule id, file:line, why, fix.

## Script

```sh
sh scripts/scan.sh path/to/project
```

Prints `SK035-Rxx file:line message`. Covers R01 (private `@Transactional`), R02, R03 (EAGER collections),
R04, R05 (`anyRequest().permitAll()`, CSRF off), R06 and R08 (secrets masked to 4 characters, Actuator).
Exit 0 clean, 1 findings, 2 usage or input error. It is line based and approximate: it does not see
self-invocation, lazy access in loops or missing request limits (R07). Use the checklist for those.

## Report rules

- Order by severity: high, medium, low.
- Quote a secret as its first 4 characters plus `****`.
- A finding is a suspicion until you read the surrounding code.
- Out of scope: Spring Boot 2 to 3 migration, a full OAuth audit.

The full tool is the `spring-boot3-review` CLI (all eight rules, JSON and Markdown) and the pro package.
