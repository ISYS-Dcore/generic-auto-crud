# Code Review & Improvement Plan — `generic-auto-crud`

> Review date: 2026-12-14 · Version reviewed: 0.7.5 · Author: GitHub Copilot

This document is the result of a full code-base review covering **security issues**,
**dependency vulnerabilities**, **industry-standard / best-practice gaps**, and a
prioritised **plan for improvements and bug fixes**.

---

## Status (updated 2026-12-17)

Security fixes and dependency remediation have been applied:

- **Code security** (§3): path traversal, mass-assignment, RSQL soft-delete bypass,
  error-handler information disclosure, Mongo regex injection and malformed-RSQL
  handling are fixed.
- **Dependency remediation** (§2): `tomcat-embed-core` removed; `spring-web` /
  `spring-webmvc` / `spring-data-mongodb` / `spring-hateoas` / `jackson-databind`
  bumped to patched versions; `junit-jupiter` pinned from `RELEASE` to `6.1.0`.
- **Dependency alignment** (§4.1): the Spring stack is now managed by the
  `spring-boot-dependencies:3.5.16` BOM (Spring Framework 6.2.19, Security 6.5.11,
  Data 2025.0.13, HATEOAS 2.5.3, Hibernate 6.6.53), with Jackson pinned to **2.21.10**
  via a dedicated `jackson-bom` import.

**Decision (updated 2026-12-17) — migrated to Spring Boot 4.2.0 (Spring Framework
7.1.0).** This clears the **3 residual CVEs** that only have fixes in Spring
Framework 7.0.9+ (no 6.2.x patch exists):

| CVE | Severity | Artifact | Area | Status |
|---|---|---|---|---|
| CVE-2026-47884 | Critical | spring-webmvc | `XsltView` path traversal | Fixed (Framework 7.1.0) |
| CVE-2026-47890 | Critical | spring-webmvc | SSE fragment rendering | Fixed (Framework 7.1.0) |
| CVE-2026-59281 | Medium | spring-web | `EscapedErrors` XSS (JSP) | Fixed (Framework 7.1.0) |

The project is now at **version 0.8.0**. See
`docs/CODEBASE-IMPROVEMENT-AND-MODULARIZATION-PLAN.md` for the follow-up plan
(module split into `core` / `sql` / `nosql` and remaining best-practice cleanups).

**Code cleanups (completed 2026-12-17):**
- Constructor injection replaces field injection in the four generic service
  classes and `AuditService` (§4.2); `save()` no longer swallows exceptions or
  returns null (§4.3).
- MongoDB `String` ids are generated via `prepareForSave()` on save (§4.4).
- `GenericRestControllerAbstract` no longer NPEs via `object.getClass()`; typo
  `RESOIRCE_NAME` → `RESOURCE_NAME`; `isDeleted` → `deleted` (§4.4).
- `@Valid` added to create/update bodies (§4.7); pagination clamped in
  `DefaultSearchParameters` (§4.4); HATEOAS assemblers now fail loudly (§4.4).
- Test scaffolding moved from `src/main` to `src/test` and published as a
  `-tests` classifier via `maven-jar-plugin` `test-jar`; test-only dependencies
  moved to `test` scope (§4.5, §4.6).
- `AuditLog` fixed: added `@Entity`, `@Table(name = "audit_log")`,
  `@GeneratedValue`, and replaced `@Data` with `@Getter`/`@Setter` (§4.4).
- JUnit consolidated on Jupiter: `AppTest` migrated to JUnit 5 and the JUnit 4
  dependency removed; 14 unit tests added for `FileStorageService`,
  `DefaultSearchParameters`, `DateUtils` and `MongoRsqlSpec` (§4.5, §4.6).
- OWASP `dependency-check` added as an opt-in `security-scan` Maven profile
  (`mvn -Psecurity-scan verify`) for CI reproduction of the CVE scan.

---

## 1. Executive summary

The library is well structured conceptually (clear `generics`, `query`, `audit`,
`utils` packages and a DTO vs direct-entity split), but it currently ships in a
state that is **not safe to consume in production**:

1. **Dependency version alignment is broken** — the POM mixes Spring Framework 7,
   Spring Data 3.5 / 4.0, Spring Boot 3.5 and Hibernate 6.4, which will produce an
   incompatible classpath for almost every consumer.
2. **45 known CVEs** were found across 6 direct dependencies, including several
   **critical** issues in `tomcat-embed-core`, `spring-webmvc` and `jackson-databind`.
3. Several **first-party security issues** exist (path traversal in
   `FileStorageService`, mass-assignment of audit fields, RSQL soft-delete bypass,
   error-handler information disclosure).

The fixes below are ordered so that security issues are addressed first, then
dependency hygiene, then structural/best-practice cleanup.

---

## 2. Dependency vulnerabilities (CVE findings)

45 CVEs across 6 dependencies (source: GitHub Security Advisories). Full machine-readable
report: `target/cve-assessment.json`.

| Dependency | Version | CVEs | Worst severity | Fix |
|---|---|---|---|---|
| `org.apache.tomcat.embed:tomcat-embed-core` | 11.0.21 | 15+ | **CRITICAL** | Remove from library (see §4.1) or bump to **11.0.25+** |
| `com.fasterxml.jackson.core:jackson-databind` | 2.21.2 | 16+ | **HIGH** | **2.21.7+** (or 2.22.3+) |
| `org.springframework:spring-webmvc` | 7.0.7 | 8+ | **CRITICAL** | **7.0.9+** (or align to a Spring BOM) |
| `org.springframework:spring-web` | 7.0.7 | 2 | MEDIUM | **7.0.9+** |
| `org.springframework.hateoas:spring-hateoas` | 2.5.1 | 2 | HIGH | **2.5.3+** / 3.0.4+ |
| `org.springframework.data:spring-data-mongodb` | 4.0.3 | 2 | HIGH | **4.5.12+** / 5.0.6+ |

Notable criticals:

- `tomcat-embed-core` 11.0.21: `CVE-2026-41293` (HTTP/2 header validation),
  `CVE-2026-43515`, `CVE-2026-43512`, `CVE-2026-55276`, `CVE-2026-68525`,
  `CVE-2026-65182`, `CVE-2026-65905`, `CVE-2026-65637`.
- `spring-webmvc` 7.0.7: `CVE-2026-47884` (XsltView path traversal),
  `CVE-2026-47890` (SSE corruption), plus multiple HIGH.
- `jackson-databind` 2.21.2: `CVE-2026-54512` / `CVE-2026-54513`
  (PolymorphicTypeValidator bypass → arbitrary class instantiation),
  `CVE-2026-68497` (unbounded number parse DoS), `CVE-2026-91776` / `CVE-2026-91777`.
- `spring-data-mongodb` 4.0.3: `CVE-2026-41717` (SpEL expression injection).

> **Note:** `org.junit.jupiter:junit-jupiter` is declared with version `RELEASE`,
> which is non-deterministic and was not scannable — it must be pinned to a fixed
> version (see §4.5).

---

## 3. First-party security issues (code)

### 3.1 🔴 CRITICAL — Path traversal in `FileStorageService`
`src/main/java/.../utils/FileStorageService.java`

- `saveFile` resolves `file.getOriginalFilename()` directly against the storage
  directory. A filename such as `../../etc/passwd` (or an absolute path) escapes the
  storage root. `Path.resolve` with an absolute name also ignores the directory.
- `readFile(fileName, ...)`, `deleteFile(fileName, ...)`, `fileExists(...)` accept an
  arbitrary `fileName` and resolve it against the root with **no containment check** →
  arbitrary file read / delete.
- No size limit, no content-type check, overwrite (`REPLACE_EXISTING`) enabled.

**Fix:** sanitise the filename (`Paths.get(name).getFileName().toString()`), reject
names containing separators/`..`, and verify `filePath.normalize().startsWith(root.normalize())`
before any read/write/delete. Add max-size validation. Store the generated (random)
name rather than the client-supplied name.

### 3.2 🔴 HIGH — Mass assignment of audit fields on JSON deserialisation
`GenericSqlEntity` / `GenericNoSqlEntity`

Both use:
```java
@JsonIgnoreProperties(value = {"deleted","deletedAt","updatedAt","createdAt","updatedBy","deletedBy"}, allowSetters = true)
```
`allowSetters = true` means the fields are hidden on output but their **setters still
run on input**. A client can POST `{"deleted": true}` or `{"deletedBy": "x"}` and
mutate audit state. Direct-entity controllers (`GenericRestControllerAbstract`) bind
the request body straight to the entity, so this is exploitable.

**Fix:** remove `allowSetters = true` (use `@JsonProperty(access = WRITE_ONLY)` only
where genuinely needed), and never bind the raw entity to the request body in
direct-entity controllers — or add explicit `@JsonIgnore` on the audit setters.

### 3.3 🟠 HIGH — RSQL soft-delete bypass / query injection
`GenericSqlRestServiceAbstract.findAll(String...)`, `...Dto.findAll(String...)`,
`GenericNoSqlRestServiceAbstract.findAll(String...)` (+ DTO variant), and `count(...)`.

The query is built by string concatenation:
```java
String defaultQuery = "deleted==false;(" + query + ")";
```
Because RSQL gives `;` (AND) higher precedence than `,` (OR), a client can close the
parenthesis and inject an OR branch that returns soft-deleted records, e.g.:

```
query = id==*),deleted==true;(deleted==true
→ deleted==false;(id==*),deleted==true;(deleted==true
→ (deleted==false AND id==*) OR (deleted==true AND deleted==true)
```

This exposes logically-deleted data. The same pattern allows querying **any**
property (including sensitive ones) — which is partly by design, but should be
constrained to an allow-list of searchable fields.

**Fix:**
- Parse the user query **in isolation**, then AND it with the soft-delete predicate
  programmatically (build the `Specification`/`Criteria` for `deleted==false` and
  combine with `Specification.where(...).and(userSpec)`), never by string concatenation.
- Optionally restrict queryable properties to an explicit allow-list.

### 3.4 🟠 MEDIUM — Information disclosure via error responses
`GenericRestExceptionHandler` (and the deprecated `CustomRestExceptionHandler`).

`handleAll`, `handleConflict` and `handleHttpMessageNotReadable` put
`findCauseUsingPlainJava(ex.getCause()).toString()` into the response, and
`handleConstraintViolation` includes `ex.toString()`. This leaks internal class names,
framework details, SQL fragments and file paths to clients.

**Fix:** return a stable, generic message for 500s; log the full stack trace
server-side only. Do not serialise exception `toString()` into responses.

### 3.5 🟠 MEDIUM — Regex injection / ReDoS in MongoDB queries
`MongoRsqlSpec.toCriteria()`.

`str.replace("*", ".*")` builds an unescaped regex (`"^" + regex + "$"`). Values
containing regex metacharacters (`(`, `[`, `$`, etc.) either throw
`PatternSyntaxException` (500) or construct pathological patterns (ReDoS) executed
server-side, case-insensitively, often without an index.

**Fix:** escape the literal using `Pattern.quote()` before wrapping in `.*`, and
consider rejecting or bounding wildcard patterns.

### 3.6 🟠 MEDIUM — Malformed RSQL causes unhandled 500s (DoS vector)
`GenericRsqlSpec.toPredicate()` and `MongoRsqlSpec`.

- `args.get(0)` / `argument.equals("empty")` without null/empty guards →
  `IndexOutOfBoundsException` / `NullPointerException` for inputs like `field==`.
- `castArguments` uses `Integer.valueOf` / `Long.valueOf` / `UUID.fromString` directly →
  `NumberFormatException` / `IllegalArgumentException` → 500 instead of 400.

**Fix:** validate argument count up-front, and convert values defensively (return 400
on parse failure). Add a size/depth limit on the RSQL input.

---

## 4. Structural, best-practice and bug findings

### 4.1 🔴 Dependency / scope hygiene (`pom.xml`)
- **Wrong scopes:** `junit`, `junit-jupiter`, `hamcrest`, `spring-boot-test`,
  `spring-boot-test-autoconfigure` are in `compile` scope — they must be `test`.
- **Not library dependencies at all:** `tomcat-embed-core` (an embedded servlet
  container) and `spring-webmvc` do not belong in a reusable library; they force a
  servlet container onto every consumer and are the source of most critical CVEs.
- **Version misalignment:** Spring Framework 7.0.7 + Spring Data JPA 3.5.4 +
  Spring Data MongoDB 4.0.3 + Spring Boot 3.5.14 + Spring Security 7.0.5 +
  Hibernate 6.4.4. These target different Spring generations (6.2 vs 7.0). Consumers
  will hit `NoSuchMethodError`/`ClassNotFoundException` at runtime.
- **No BOM:** adopt `spring-boot-dependencies` (import scope `pom`) or
  `spring-framework-bom` + matching Spring Data/Security/HATEOAS releases.
- `jackson-annotations` 2.18.3 is paired with `jackson-databind` 2.21.2 — mismatched
  minor line; align via the Boot BOM.
- `jakarta.platform:jakarta.jakartaee-api:9.1.0` (EE 9) conflicts with
  `tomcat-embed-core` 11 (Servlet 6.1 / EE 11). Resolve by aligning the Jakarta BOM.
- Dead property `json-smart.version` (unused) and misleading `apache-commons.version`
  (actually the Commons CSV version).

### 4.2 🟠 Field injection and visibility
`GenericSqlRestServiceAbstract`, `GenericSqlRestServiceAbstractDto`,
`GenericNoSqlRestServiceAbstract`, `GenericNoSqlRestServiceAbstractDto`, `AuditService`.

`@Autowired public REPOSITORY repository;` — prefer **constructor injection** with
`private final` / `protected final` fields. Public mutable dependencies break
encapsulation and make testing harder.

### 4.3 🟠 Error handling & null returns
All `save(...)` methods catch `Exception`, `printStackTrace()`, log, and **return
`null`**. Controllers then call `assembler.toModel(saved)` with `null` → NPE (or
`ResponseEntity.ok(null)`). `findById` logs a synthetic `RuntimeException` as flow
control.

**Fix:** let exceptions propagate to the exception handler; never return null from
service methods; use `Optional` or throw domain exceptions.

### 4.4 🟠 Bugs (functional)
- **`GenericNoSqlRestServiceAbstractDto.delete(id, deletedBy)`** does **not** call
  `oldEntity.setDeleted(Boolean.TRUE)` nor `setDeletedAt(...)` — it only sets
  `deletedBy`. The record is never soft-deleted.
- **`GenericNoSqlEntity` string `@Id` is never generated.** Spring Data MongoDB does
  not auto-generate `String` IDs; `prepareForSave()` exists but is **not called** by
  `GenericNoSqlRestServiceAbstract.save(...)`. MongoDB saves can fail with a null id.
- **`AuditLog` is missing `@Entity`**, and `@Table(schema = "audit_log")` sets the
  *schema*, not the *table name* (they likely meant `@Table(name = "audit_log")`).
  Without `@Entity`, `AuditRepository extends CrudRepository<AuditLog, Long>` cannot
  work.
- **`GenericRestControllerAbstract.object` NPE:** `findById`/`update` call
  `object.getClass()`; `object` is only set by the 2-arg constructor. Using the
  1-arg constructor then calling `findById`/`update` throws NPE instead of a clean 404.
- **Field-name inconsistency:** controller sets `isDeleted==false` while the services
  and entity use `deleted` (`isDeleted` vs `deleted`). Currently only used for link
  parameters, but it is a latent bug.
- **`RESOIRCE_NAME`** (typo) is `final ""` and not overridable — subclasses must rely
  on class-level `@RequestMapping`. Rename to `RESOURCE_NAME` and make it configurable.
- **`DefaultSearchParameters.preparePages`** has no validation: negative `page`/`size`
  throws 500, and unbounded `size` enables memory exhaustion. Sorting always uses
  `createdAt` and ignores the requested column.
- **`GenericModelAssembler.toModel`** returns `null` when reflection fails (e.g. a DTO
  without `getId`), producing `ResponseEntity.ok(null)`.

### 4.5 🟠 Build / reproducibility
- `org.junit.jupiter:junit-jupiter` uses `RELEASE` — non-reproducible. Pin a fixed
  version and use `junit-bom` for all JUnit 5 artifacts (also removes the duplicate
  `junit-jupiter-api:6.1.0` / `junit-jupiter:RELEASE` mix).
- Duplicate test deps: `junit` (JUnit 4) and JUnit Jupiter both present — consolidate
  on JUnit 5.
- GPG key ID hardcoded in `pom.xml`; prefer loading signing config from CI/settings.

### 4.6 🟡 Public API pollution
The `io.github.isysdcore.genericAutoCrud.test.*` package (integration-test scaffolding)
is shipped in `src/main/java`. This inflates the public API and drags test
dependencies into compile scope. Move to `src/test/java` (or a separate
`-tests` classifier artifact).

### 4.7 🟡 Missing input validation on controllers
No `@Valid`/`@Validated` on `create`/`update` request bodies, even though
`jakarta.validation-api` is a dependency. Add `@Valid` so bean-validation constraints
are enforced.

---

## 5. Prioritised action plan

### Phase 0 — Quick wins (low risk, high value)
1. Pin `junit-jupiter` to a fixed version; move all test-only deps to `test` scope.
2. Remove `tomcat-embed-core` and `spring-webmvc` from library dependencies
   (or, if MVC must stay, align to a BOM and a patched release).
3. Bump patched releases of the remaining CVE-affected deps (see table in §2):
   `jackson-databind 2.21.7+`, `spring-hateoas 2.5.3+`, `spring-data-mongodb 4.5.12+`.
4. Remove `allowSetters = true` from `@JsonIgnoreProperties` (§3.2).
5. Fix `AuditLog`: add `@Entity` and `@Table(name = "audit_log")` (§4.4).

### Phase 1 — Security hardening
6. Harden `FileStorageService` against path traversal (§3.1) — sanitise + contain.
7. Build the soft-delete predicate programmatically instead of string concatenation
   (§3.3); optionally add a searchable-field allow-list.
8. Remove exception details from error responses (§3.4).
9. Escape MongoDB regex literals and bound wildcards (§3.5).
10. Validate RSQL argument count + defensive type conversion; return 400 on bad input (§3.6).

### Phase 2 — Architecture & dependencies
11. Import a Spring BOM and align Spring Framework / Data / Security / HATEOAS /
    Hibernate / Jakarta versions to one generation (§4.1).
12. Convert field injection to constructor injection (§4.2).
13. Remove `return null` / `printStackTrace()` patterns; centralise error handling (§4.3).

### Phase 3 — Bug fixes & robustness
14. Fix MongoDB soft-delete (set `deleted` + `deletedAt`) (§4.4).
15. Generate or delegate MongoDB `String` id on save (§4.4).
16. Remove the `object` NPE in `GenericRestControllerAbstract` (§4.4).
17. Fix `deleted` vs `isDeleted` naming; rename `RESOIRCE_NAME` (§4.4).
18. Validate and cap pagination in `DefaultSearchParameters` (§4.4).
19. Make `GenericModelAssembler` fail loudly instead of returning null (§4.4).

### Phase 4 — Quality & release
20. Move `test.*` scaffolding out of the main artifact (§4.6).
21. Add `@Valid` to controller bodies (§4.7).
22. Add unit/integration tests for the RSQL parsers, file storage, and the fixed bugs.
23. Reproduce the review periodically with a CVE scan in CI.

### Future — Spring Boot 4 migration (planned, not scheduled)
24. Migrate to Spring Boot 4 / Spring Framework 7 once backward-compatibility
    constraints allow, to clear the 3 residual CVEs. Target BOM:
    `spring-boot-dependencies:4.0.10` (Spring Framework 7.0.11, Security 7.0.9,
    Data 2025.1.9, HATEOAS 3.0.7). Boot 4 manages Jackson 3 and Hibernate 7 by
    default — either migrate `com.fasterxml.jackson` imports to Jackson 3 and the
    Hibernate 7 API, or pin `jackson-bom:2.21.10` + `hibernate-core:6.6.53` to
    defer that code migration.

---

## 6. Suggested next step

Start with **Phase 0 + Phase 1** (security and dependency hygiene), since those are
blockers for any production usage. Each fix is small and independently verifiable.
