# Rules

All rules are static and line based. Secrets are masked in every output.

## SK035-R01 transaction proxy bypass

Severity: high for a private method, medium for self-invocation.
Detects: `@Transactional` on a private method; a non-transactional method calling a `@Transactional` method of the same class (skipped when the class itself is `@Transactional`).
Why: Spring applies transactions through a proxy. Private methods and `this.` calls skip the proxy, so no transaction starts.
Positive: `@Transactional private void archive(long id)`. Negative: the same method public, called from another bean.
Fix: make the method public and call it through an injected bean, or move it to another service.

## SK035-R02 transaction in the controller

Severity: medium.
Detects: `@Transactional` inside a `@Controller` or `@RestController`.
Why: it holds a database connection while the web layer serializes the response and mixes layers.
Positive: `@Transactional` on a controller method. Negative: the annotation on the service method it calls.
Fix: move the annotation to the service.

## SK035-R03 JPA N+1

Severity: high for EAGER collections, medium for a lazy collection read in a loop.
Detects: `@OneToMany`, `@ManyToMany` or `@ElementCollection` with `fetch = FetchType.EAGER`; a collection getter read inside a `for` or `forEach` in a non-entity file.
Why: every parent row triggers one more query per collection, so one list call becomes N+1 queries.
Positive: `@OneToMany(fetch = FetchType.EAGER) List<Order> orders`. Negative: LAZY plus a `join fetch` query.
Fix: keep LAZY, load with `join fetch` or `@EntityGraph`, or map to a projection.

## SK035-R04 unpaged findAll

Severity: medium.
Detects: `.findAll()` with no arguments in a controller.
Why: it loads the whole table into memory and the response grows without bound.
Positive: `return repo.findAll();`. Negative: `repo.findAll(pageable)`.
Fix: accept a `Pageable`, cap the page size, return a page.

## SK035-R05 security chain

Severity: high for `anyRequest().permitAll()` and `permitAll` on `/**` or `/*`; medium for a broad `/x/**` path or CSRF disabled with no comment and no `STATELESS` session policy.
Detects: those patterns in a `SecurityFilterChain`.
Why: default-open routes expose new endpoints automatically; CSRF off is only safe for stateless token APIs.
Positive: `.anyRequest().permitAll()`. Negative: `.requestMatchers("/public/health").permitAll()` then `.anyRequest().authenticated()`.
Fix: end every chain with `authenticated()`, narrow permitAll paths, and comment why CSRF is off.

## SK035-R06 POST without idempotency

Severity: medium.
Detects: a POST handler whose file shows no idempotency key, `Idempotency-Key` header or duplicate handling. Read-like names (search, query, find, get, list) are exempt.
Why: client retries and double submits create duplicates (two charges, two orders).
Positive: `@PostMapping("/payments")` with only the body. Negative: a handler that takes `@RequestHeader("Idempotency-Key")`.
Fix: require the header and store it with a unique constraint.

## SK035-R07 input limits

Severity: medium for a raw `@RequestBody` type (`String`, `Map`, `byte[]`, `JsonNode`) or `@RequestBody` without `@Valid`; low for DTO strings and collections without `@Size(max)`, `@Length`, `@Pattern` or `@Digits`, and for a project with controllers but no rate limiting.
Detects: those shapes, following nested DTOs.
Why: unbounded input enables memory exhaustion and abuse.
Positive: `@RequestBody String body`; `private String title;`. Negative: `@Valid @RequestBody NoteRequest` with `@Size(max = 200) String title`.
Fix: typed DTOs, bean validation limits, a body size cap, and a rate limiter such as Bucket4j or Resilience4j.

## SK035-R08 configuration

Severity: high for plain-text secrets (medium in dev, local, test, h2, docker, demo or sample profile files), high for Actuator exposing `*`, `env`, `heapdump`, `threaddump`, `configprops`, `shutdown` or `loggers` and for shutdown enabled; medium for `beans`, `mappings`, `httpexchanges`, `conditions`; low for `show-details: always`.
Detects: keys with password, secret, key or token holding a literal value rather than a `${...}` placeholder.
Why: committed secrets leak through the repository; open Actuator endpoints leak environment and memory.
Positive: `password: Sup3rSecret`. Negative: `password: ${db_password}`.
Fix: placeholders backed by a secret store, rotate the exposed value, expose `health,info` only.
