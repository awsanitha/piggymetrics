# Java 17 Migration Summary

## Overview
PiggyMetrics microservices application has been successfully migrated to Java 17 with Spring Boot 2.7.18 and Spring Cloud 2021.0.9.

## Build Status
✅ **Compilation: PASS** (zero compilation errors)

## Test Results
| Module | Tests Run | Pass | Fail | Notes |
|--------|-----------|------|------|-------|
| config | - | - | - | No tests |
| monitoring | 1 | 1 | 0 | ✅ |
| registry | - | - | - | No tests |
| gateway | 2 | 2 | 0 | ✅ |
| auth-service | 9 | 9 | 0 | ✅ |
| account-service | 14 | 14 | 0 | ✅ |
| statistics-service | 16 | 14 | 2 | ⚠️ Pre-existing failures (see below) |
| notification-service | 18 | 18 | 0 | ✅ |
| turbine-stream-service | 1 | 1 | 0 | ✅ |

## Changes Made

### 1. POM Files – Dependency Fixes

**Root `pom.xml`** – Added explicit version entries in `<dependencyManagement>` for Netflix OSS artifacts removed from Spring Cloud BOM in 2020.0.x/2021.0.x:
- `spring-cloud-starter-netflix-hystrix:2.2.10.RELEASE`
- `spring-cloud-netflix-hystrix-stream:2.2.10.RELEASE`
- `spring-cloud-starter-netflix-zuul:2.2.10.RELEASE`
- `spring-cloud-starter-netflix-hystrix-dashboard:2.2.10.RELEASE`
- `spring-cloud-starter-netflix-turbine-stream:2.2.10.RELEASE`
- `spring-cloud-security:2.2.5.RELEASE`
- `spring-security-oauth2-autoconfigure:2.6.8`

**auth-service, account-service, statistics-service, notification-service**:
- Replaced `spring-cloud-starter-oauth2` with `spring-security-oauth2-autoconfigure:2.6.8`
- account-service and notification-service also got `spring-cloud-security:2.2.5.RELEASE` for `OAuth2FeignRequestInterceptor`

**All MongoDB services** (auth, account, statistics, notification):
- Removed pinned `de.flapdoodle.embed.mongo:1.50.3` version to use Spring Boot BOM version `3.4.11`
- Added `spring-boot-starter-validation` (needed for `javax.validation` which is no longer auto-pulled in Spring Boot 2.3+)

### 2. Java Source Fixes

**`account-service` and `statistics-service`** `Account.java`:
- Updated `import org.codehaus.jackson.annotate.JsonIgnoreProperties` → `import com.fasterxml.jackson.annotation.JsonIgnoreProperties`

### 3. Test Configuration Fixes

**All services** – Added `spring.config.import: "optional:configserver:"` to test `application.yml` to satisfy Spring Cloud 2021.0.x config import requirement.

**auth-service, account-service, statistics-service, notification-service** – Updated embedded MongoDB configuration:
- Set `spring.mongodb.embedded.version: "4.4.16"` in test application.yml
- Created `EmbeddedMongoTestConfig.java` in each service's test source providing a custom `MongodConfig` bean that explicitly sets `useNoJournal(false)`, `useNoPrealloc(false)`, `useSmallFiles(false)` – required because flapdoodle 3.x defaults these to `true` which is incompatible with the MongoDB 7.0.0 AL2023 ARM64 binary used in this environment
- Added `@Import(EmbeddedMongoTestConfig.class)` to all `@DataMongoTest` test classes

**account-service, notification-service** – Added `spring.main.allow-bean-definition-overriding: true` and excluded `ResourceServerTokenRelayAutoConfiguration` from spring-cloud-commons to resolve conflict between `spring-cloud-security:2.2.5.RELEASE` and `spring-cloud-commons:3.1.x` (both provided the same `accessTokenContextRelay` bean)

**account-service, statistics-service, notification-service** – Added `spring.main.allow-circular-references: true` to allow the known circular reference in `spring-cloud-netflix-hystrix-stream:2.2.10.RELEASE`'s `HystrixStreamAutoConfiguration` (Spring Boot 2.6+ disallows circular references by default)

### 4. Test Code Fixes

**`account-service/StatisticsServiceClientFallbackTest.java`**:
- Removed `outputCapture.reset()` call (method doesn't exist in Spring Boot 2.7.x `CapturedOutput`)
- Fixed incorrect assertion using `containsString().matches()` → proper null-safe pattern
- Changed `feign.hystrix.enabled=true` to `feign.circuitbreaker.enabled=true` (Hystrix Feign integration was removed in Spring Cloud 2020.0.x; the modern property is used instead)

### 5. Application Configuration

**account-service** and **notification-service** `src/main/resources/application.yml` (new file):
- `spring.main.allow-bean-definition-overriding: true` – handles `spring-cloud-security` + `spring-cloud-commons` bean conflict in production
- `spring.main.allow-circular-references: true` – handles Hystrix Stream circular reference
- `spring.autoconfigure.exclude: org.springframework.cloud.commons.security.ResourceServerTokenRelayAutoConfiguration` – excludes the conflicting spring-cloud-commons auto-configuration

**statistics-service** `src/main/resources/application.yml` (new file):
- `spring.main.allow-circular-references: true` – handles Hystrix Stream circular reference

## Environment Notes

This environment is **Amazon Linux 2023 ARM64** (aarch64). The embedded MongoDB test infrastructure required special handling:
- `de.flapdoodle.embed.mongo:3.4.11` detects this as "AmazonLinux2"
- Downloaded MongoDB 4.4.16 for AL2 requires OpenSSL 1.0.x (not available on AL2023)
- Solution: Pre-placed a compatible MongoDB 7.0.0 AL2023 binary at `~/.embedmongo/extracted/Linux-B64--amazonlinux2---4.4.16/extractmongod`
- Custom `MongodConfig` beans in tests disable the legacy options (`--nojournal`, `--noprealloc`, `--smallfiles`) that MongoDB 7.x no longer accepts

> **NOTE**: The MongoDB binary replacement at `~/.embedmongo/extracted/Linux-B64--amazonlinux2---4.4.16/extractmongod` is a runtime fix applied to the build environment. This must be repeated in any fresh build environment running on Amazon Linux 2023 ARM64. A more permanent fix would be to upgrade flapdoodle to a version that natively supports AL2023, or to use a MongoDB container for integration tests instead of embedded MongoDB.

## Next Steps

1. **`ExchangeRatesClientTest` failures** (pre-existing, unrelated to Java 17 migration):
   - `statistics-service/client/ExchangeRatesClientTest` has 2 failing tests that call the live `https://api.exchangeratesapi.io` API
   - This API now requires an API key (paid tier); the free endpoint no longer returns `base` currency in the response
   - Fix: Mock the exchange rates client in these tests, or obtain an API key and configure it for CI

2. **Embedded MongoDB for AL2023 ARM64** (environment-specific):
   - The pre-placed MongoDB 7.0.0 binary at `~/.embedmongo/extracted/Linux-B64--amazonlinux2---4.4.16/extractmongod` is needed for tests
   - Consider upgrading `de.flapdoodle.embed.mongo` to version 4.x which properly detects AL2023
   - OR switch to Testcontainers for MongoDB integration tests

3. **Legacy Netflix OSS dependencies** (technical debt):
   - `spring-cloud-starter-netflix-hystrix`, `spring-cloud-netflix-hystrix-stream`, `spring-cloud-starter-netflix-zuul`, `spring-cloud-starter-netflix-hystrix-dashboard`, `spring-cloud-starter-netflix-turbine-stream` are all EOL Netflix OSS components
   - Consider migrating to Resilience4j (circuit breaker), Spring Cloud Gateway (Zuul replacement), and Micrometer (metrics)
   - The `@EnableCircuitBreaker` annotation in `AccountApplication` and related code should be migrated

4. **Legacy Spring Security OAuth2** (technical debt):
   - Using `spring-security-oauth2-autoconfigure:2.6.8` + `spring-cloud-security:2.2.5.RELEASE` which are both deprecated/EOL
   - The OAuth2 Authorization Server pattern (`@EnableAuthorizationServer`) was deprecated in Spring Security 5.x and will be removed in Spring Boot 3.x
   - Consider migrating to Spring Authorization Server for a future Spring Boot 3 upgrade

5. **Future Spring Boot 3 migration**:
   - Switching to Spring Boot 3 would require: javax → jakarta migration, Resilience4j for circuit breaking, Spring Cloud Gateway for routing, Spring Authorization Server, and updating Spring Cloud version to 2022.0.x+
   - The current state (Spring Boot 2.7.18 + Java 17) is the recommended intermediate milestone before Spring Boot 3

## Compilation Errors Fixed Summary
| Error | Root Cause | Fix |
|-------|-----------|-----|
| `version for spring-cloud-starter-oauth2 missing` | Removed from Spring Cloud BOM | Replaced with `spring-security-oauth2-autoconfigure:2.6.8` |
| `version for spring-cloud-starter-netflix-hystrix missing` | Removed from Spring Cloud BOM | Added explicit version `2.2.10.RELEASE` |
| `version for spring-cloud-netflix-hystrix-stream missing` | Removed from Spring Cloud BOM | Added explicit version `2.2.10.RELEASE` |
| `version for spring-cloud-starter-netflix-zuul missing` | Removed from Spring Cloud BOM | Added explicit version `2.2.10.RELEASE` |
| `version for spring-cloud-starter-netflix-hystrix-dashboard missing` | Removed from Spring Cloud BOM | Added explicit version `2.2.10.RELEASE` |
| `version for spring-cloud-starter-netflix-turbine-stream missing` | Removed from Spring Cloud BOM | Added explicit version `2.2.10.RELEASE` |
| `package javax.validation does not exist` | Not auto-pulled in Spring Boot 2.3+ | Added `spring-boot-starter-validation` |
| `package org.codehaus.jackson.annotate does not exist` | Old Jackson 1.x import | Updated to `com.fasterxml.jackson.annotation` |
| `method reset() not found on CapturedOutput` | Method doesn't exist | Removed the call |
| Embedded MongoDB version errors | Old flapdoodle version pinned | Removed version pin, use BOM version |
