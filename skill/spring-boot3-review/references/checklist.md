# Eight-rule checklist

| Id | Check | Look for | Fix |
| --- | --- | --- | --- |
| SK035-R01 | Transaction boundaries | `@Transactional` on a private method, or a method calling another `@Transactional` method of the same class | Make it public on another bean; inject the bean instead of calling `this` |
| SK035-R02 | Transaction layer | `@Transactional` inside a `@RestController` | Move it to the service |
| SK035-R03 | JPA N+1 | `fetch = FetchType.EAGER` on a collection; a loop that reads a lazy collection | `LAZY` plus `join fetch` or `@EntityGraph` |
| SK035-R04 | Paging | `findAll()` with no arguments in a controller | `findAll(Pageable)` with a size cap |
| SK035-R05 | Security chain | `anyRequest().permitAll()`, `permitAll` on `/**`, CSRF disabled without a reason | `anyRequest().authenticated()`; comment why CSRF is off (stateless token API) |
| SK035-R06 | Idempotency | POST that creates or charges with no idempotency key or unique constraint | `Idempotency-Key` header stored with a unique index |
| SK035-R07 | Input limits | `@RequestBody` without `@Valid`; DTO strings and lists without `@Size`; no rate limit | Bean validation limits, body size cap, a rate limit filter |
| SK035-R08 | Configuration | plain-text password, key or token; Actuator exposing `*`, `env`, `heapdump`; shutdown enabled | Placeholders backed by a secret store; expose `health,info` only |

Quote secrets as 4 characters plus `****`. Findings in dev, local, test or demo profile files are lower severity.
