# Changelog

All notable changes to this project will be documented in this file.

## [0.8.0] - 2026-12-17
### Changed
- Migrated to **Spring Boot 4.2.0** / Spring Framework 7.1.0 to resolve the
  residual CVEs (CVE-2026-47884, CVE-2026-47890, CVE-2026-59281).
- Aligned Jakarta EE 11 APIs (Persistence 3.2, Validation 3.1) and removed the
  obsolete `jakarta.jakartaee-api` umbrella dependency.
- Replaced Hibernate `@CreationTimestamp`/`@UpdateTimestamp` with JPA-standard
  `@PrePersist`/`@PreUpdate` lifecycle callbacks for Hibernate 7 compatibility.
- Switched the `AutoConfigureMockMvc` test dependency to the new
  `spring-boot-webmvc-test` module introduced in Spring Boot 4.

## [0.9.0] - 2026-12-17
### Changed
- Split the single JAR into a multi-module build: `generic-auto-crud-parent`,
  `generic-auto-crud-bom`, `generic-auto-crud-core` (DB-agnostic foundation),
  `generic-auto-crud-sql` (JPA) and `generic-auto-crud-nosql` (MongoDB).
- Removed the JPA API dependency from the NoSQL module (replaced
  `EntityNotFoundException` with `ResourceNotFoundException` and dropped the
  ineffective `@Transactional` on MongoDB services).

## [2025-10-27]
### Added
- Generic test support integration
- Security improvements.
- Generic Auditor to track activities 

### Improved
- Documentation with detailed explanations and warnings regarding cache usage.
- Memory usage optimization to handle larger datasets more efficiently.

### Fixed
- Several bug fixes to improve overall system stability.

## [2025-08-18]
### Added
- Cache support to improve performance across multiple microservice instances.

### Improved
- Documentation with detailed explanations and warnings regarding cache usage.
- Memory usage optimization to handle larger datasets more efficiently.

### Fixed
- Several bug fixes to improve overall system stability.
