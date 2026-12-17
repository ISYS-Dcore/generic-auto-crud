# Codebase Improvement & Modularization Plan — `generic-auto-crud`

> Target version: **0.8.0** · Spring Boot **4.2.0** / Spring Framework **7.1.0**
> Status: Spring Boot 4 migration **completed**; this document plans the remaining
> best-practice cleanups and the split into small, contextual modules.

---

## 1. Context

The library was migrated to Spring Boot 4.2.0 (Spring Framework 7.1.0, Spring Data
2026.1, Hibernate 7.4, HATEOAS 3.2, Security 7.2) which removes the last three
residual CVEs (CVE-2026-47884, CVE-2026-47890, CVE-2026-59281). The migration also
required pinning the MongoDB driver to **5.17.0** to clear CVE-2026-118581,
CVE-2026-129933 and CVE-2026-129931 that the Boot-managed driver 5.13.0 pulled in.
An OWASP `dependency-check` scan now reports **0 known vulnerabilities**. The
project builds and passes all 14 tests on JDK 21.

The codebase is still a **single Maven module** that ships every concern
(SQL + NoSQL persistence, RSQL querying, audit, error handling, utilities) in one
JAR. A consumer using only MongoDB still gets JPA/Hibernate on the classpath, and
vice-versa. This plan splits the library into small contextual artifacts and
finishes the remaining industry-standard cleanups.

---

## 2. Target architecture: small contextual modules

> **Status (2026-12-17): the module skeleton is implemented.** The single JAR is
> now split into `generic-auto-crud-parent`, `-bom`, `-core`, `-sql` and
> `-nosql` with the package mapping below; all modules build and the 14 tests
> pass. Package names are unchanged (no public API break yet). The remaining
> steps are the follow-up package renames (if desired) and the
> backward-compatible `generic-auto-crud` aggregator artifact.

Move from one JAR to a **multi-module Maven build** with a BOM for consumers.

```
generic-auto-crud-parent            (pom — build config, plugin management)
├── generic-auto-crud-bom           (pom — versions + dependency management for consumers)
├── generic-auto-crud-core          (jar — DB-agnostic foundation)
├── generic-auto-crud-sql           (jar — SQL / JPA support)
└── generic-auto-crud-nosql         (jar — NoSQL / MongoDB support)
```

### 2.1 `generic-auto-crud-core` — no persistence dependencies

The shared, database-agnostic foundation. Depends only on Spring Web/MVC,
Spring HATEOAS, Spring Security core, Jakarta Validation, and Jackson.

| Package (today) | Destination |
|---|---|
| `generics.GenericBaseEntity` | core |
| `generics.GenericRestService` | core |
| `generics.GenericRestController` | core |
| `generics.GenericRestControllerAbstract` | core |
| `generics.GenericModelAssembler` | core |
| `generics.dto.*` (DTO mapper/controller/service/assembler) | core |
| `query.QuerySearchOperation` | core (shared by SQL & NoSQL query engines) |
| `ex.*` (exception handlers, `ResourceNotFoundException`) | core |
| `audit.*` (AuditAspect, AuditLog, AuditRepository, AuditService, `@Auditable`) | core |
| `utils.*` (ApiError, Constants, CsvUtils, DateUtils, DefaultSearchParameters, FileStorageService, UtilFunctions, Views) | core |

> Note: `GenericRestControllerAbstract` / `GenericRestControllerAbstractDto` carry an
> unused `import ...generics.sql.GenericSqlEntity` (javadoc-only reference). Remove
> the import and replace the javadoc `{@link}` with the core `GenericBaseEntity` to
> break the accidental core → SQL dependency.

### 2.2 `generic-auto-crud-sql` — SQL / JPA

Depends on core + `spring-data-jpa`, `hibernate-core`, `rsql-parser`.

| Package (today) | Destination |
|---|---|
| `generics.sql.*` (GenericSqlEntity, GenericSqlRepository, GenericSqlRestServiceAbstract) | sql |
| `generics.sql.cache.*` | sql |
| `generics.sql.dto.*` | sql |
| `query.sql.*` (GenericRsqlSpec, GenericRsqlSpecBuilder, CustomRsqlVisitor) | sql |

### 2.3 `generic-auto-crud-nosql` — NoSQL / MongoDB

Depends on core + `spring-data-mongodb`, `rsql-parser`.

| Package (today) | Destination |
|---|---|
| `generics.nosql.*` (GenericNoSqlEntity, GenericNoSqlRepository, GenericNoSqlRestServiceAbstract) | nosql |
| `generics.nosql.cache.*` | nosql |
| `generics.nosql.dto.*` | nosql |
| `query.mongo.*` (MongoRsqlSpec, MongoRsqlSpecBuilder, MongoRsqlVisitor, MongoPropertyResolver) | nosql |
| `config.MongoBeanConfig` | nosql |

### 2.4 `generic-auto-crud-bom`

A `pom`-packaging module that imports `spring-boot-dependencies` and declares the
module versions, so a consumer pins one BOM instead of three artifacts. This also
keeps the Jackson 2.21.10 pin in one place.

### 2.5 Migration strategy (keeps 0.x backward compatible)

1. Restructure `pom.xml` into a parent with the four modules; keep the same
   **groupId** `io.github.isys-dcore`.
2. Keep the **existing package names** during the move (no public API break), then
   rename packages in a follow-up major release if desired.
3. Publish `generic-auto-crud` as a **shaded/aggregator** artifact for one release
   cycle so existing single-JAR consumers don't break, and deprecate it.

---

## 3. Remaining best-practice improvements (prioritized)

Ordered low-risk → high-risk; each is independently verifiable.

### Phase A — Dependency & build hygiene
- [ ] Remove the unused `json-smart.version` property and rename
      `apache-commons.version` → `commons-csv.version` for clarity.
- [ ] Adopt a `junit-bom` import instead of the standalone `junit-jupiter:6.1.0`
      pin (removes future platform/engine drift).
- [ ] Replace the hardcoded GPG key ID with CI/settings-provided signing config.
- [ ] Add `-Xlint:deprecation,unchecked` to the compiler config and clear the
      existing warnings (`CsvUtils` deprecated API, `GenericModelAssembler`
      unchecked casts).

### Phase B — API & behavior fixes
- [ ] Remove the dead `object` field / NPE-prone `object.getClass()` path in
      `GenericRestControllerAbstract.resourceType()` (use the bound generic type
      or a protected `resourceType()` override).
- [ ] Fix `GenericNoSqlRestServiceAbstractDto.delete(...)`: it must set `deleted`
      and `deletedAt`, not only `deletedBy` (parity with the non-DTO service).
- [ ] Call `prepareForSave()` (or delegate ID generation) in the NoSQL `save(...)`
      path so `String` IDs are never `null`.
- [ ] Rename the misleading `RESOURCE_NAME` constant usage: make it an overridable
      `protected String resourcePath()` instead of a `final ""` field.
- [ ] Align `deleted` vs `isDeleted` naming everywhere (standardize on `deleted`).
- [ ] Make `GenericModelAssembler.toModel(...)` fail loudly (throw) on reflection
      failure instead of returning `null`.
- [ ] Validate and cap pagination in `DefaultSearchParameters` (max `size`, clamp
      negative `page`/`size`).

### Phase C — Security & robustness hardening
- [ ] Escape MongoDB regex literals with `Pattern.quote(...)` before wildcard
      wrapping in `MongoRsqlSpec` (ReDoS / regex-injection hardening).
- [ ] Validate RSQL argument count up-front and convert values defensively,
      returning HTTP 400 (not 500) on malformed input.
- [ ] Add an input size/depth limit to the RSQL parsers to bound query complexity.
- [ ] Return stable, generic messages from 500 error handlers; log full stack
      traces server-side only (no `toString()` serialization into responses).
- [ ] Keep the `security-scan` (OWASP dependency-check) profile in CI on a schedule.

### Phase D — Quality gates
- [ ] Add unit tests for the RSQL `sql` parser (`GenericRsqlSpec`) mirroring the
      existing `MongoRsqlSpecTest`.
- [ ] Add an integration test that asserts the soft-delete predicate can no longer
      be bypassed by RSQL injection.
- [ ] Wire SonarQube (`sonar-maven-plugin`, already configured) into CI with a
      quality-gate on new code.
- [ ] Add `.editorconfig` and a formatting/checkstyle (or Spotless) rule set.

---

## 4. Suggested execution order

1. **Phase A** (dependency/build hygiene) — no public API change.
2. **Phase B** (behavior fixes) — small, test-covered fixes.
3. **Module split (§2)** — after A & B, so the modules are clean when extracted.
4. **Phase C & D** (hardening + quality gates) — continuous, alongside and after
   the split.

Each step is a standalone PR; the module split is the only step that changes the
published artifact topology and should be released as a coordinated 0.9.0.
