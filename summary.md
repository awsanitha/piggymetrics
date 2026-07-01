# Java 21 Migration Summary

## Overview
The PiggyMetrics application has been upgraded to Java 21. This document summarizes all changes made to achieve a working build on Java 21 with Amazon Linux 2023 (aarch64).

## Changes Made

### 1. Root pom.xml — Java 21 Compatibility Fixes

**CGLIB / Module System Fix (all modules)**
- Added `maven-surefire-plugin` configuration with `--add-opens` JVM flags in `<pluginManagement>`:
  - `--add-opens java.base/java.lang=ALL-UNNAMED`
  - `--add-opens java.base/java.util=ALL-UNNAMED`
  - `--add-opens java.base/java.lang.reflect=ALL-UNNAMED`
- Spring Boot 2.0.3 uses Spring Framework 5.0.7's CGLIB which needs reflective access to `ClassLoader.defineClass()`, blocked by Java 9+ module system.
- Used `@{argLine}` late-binding to preserve JaCoCo agent arguments.
- Added empty `<argLine></argLine>` property so late-binding works for modules without JaCoCo.

**Mockito 4.x Upgrade**
- Added `<mockito.version>4.11.0</mockito.version>` property to override Spring Boot's managed Mockito 2.15.0.
- Mockito 2.x uses `sun.misc.Unsafe.defineClass()` which was removed in Java 9+; Mockito 4.x uses modern byte-buddy APIs.

**Byte-Buddy Upgrade**
- Added `net.bytebuddy:byte-buddy:1.12.18` and `net.bytebuddy:byte-buddy-agent:1.12.18` to `<dependencyManagement>`.
- Spring Boot 2.0.3 BOM manages byte-buddy at 1.7.11 which is incompatible with Java 21.

**commons-lang3 Upgrade**
- Added `org.apache.commons:commons-lang3:3.18.0` to `<dependencyManagement>`.
- Spring Boot 2.0.3 BOM manages commons-lang3 at 3.7, but flapdoodle 4.x requires `SystemProperties.getUserName(String)` introduced in 3.18.0.

**JAXB and JAF Dependencies**
- Added to parent `<dependencies>` (affecting all child modules):
  - `javax.xml.bind:jaxb-api` — JAXB API removed from JDK in Java 11+
  - `com.sun.xml.bind:jaxb-core:2.3.0` — JAXB core implementation
  - `com.sun.xml.bind:jaxb-impl:2.3.0` — JAXB runtime implementation
  - `com.sun.activation:javax.activation:1.2.0` — JavaBeans Activation Framework removed from JDK in Java 11+
- These packages were bundled in the JDK up to Java 8; Spring Security OAuth2 depends on them internally.

### 2. auth-service, account-service, statistics-service, notification-service pom.xml

**Flapdoodle Embedded MongoDB Upgrade**
- Changed `de.flapdoodle.embed:de.flapdoodle.embed.mongo` from `1.50.3` to `4.33.0`.
- Flapdoodle 2.x and 3.x only download x86_64 MongoDB binaries; they cannot run on ARM64 (aarch64).
- Flapdoodle 4.x uses `de.flapdoodle.os` library for OS/architecture detection and the `packageresolver` module which includes ARM64 package URLs for Amazon Linux 2023 (`/linux/mongodb-linux-aarch64-amazon2023-{version}.tgz`).
- Upgrading to 4.x automatically disables Spring Boot's `EmbeddedMongoAutoConfiguration` (which uses flapdoodle 2.x API `MongodStarter`) via `@ConditionalOnClass(MongodStarter.class)` — that class no longer exists in 4.x.

### 3. EmbeddedMongoContextInitializer (new per-module test class)

Created `EmbeddedMongoContextInitializer.java` in the test package of each service that uses MongoDB:
- `auth-service/src/test/java/com/piggymetrics/auth/`
- `account-service/src/test/java/com/piggymetrics/account/`
- `statistics-service/src/test/java/com/piggymetrics/statistics/`
- `notification-service/src/test/java/com/piggymetrics/notification/`

This `ApplicationContextInitializer` implementation:
1. Starts flapdoodle 4.x MongoDB 7.0 (V7_0, maps to 7.0.34) using `Mongod.instance().start(Version.Main.V7_0)` in a static block (shared across all tests in the JVM)
2. Reads the random port from the running process
3. Injects `spring.data.mongodb.port=<port>` into the Spring test environment before beans are created
4. Registers a JVM shutdown hook to stop MongoDB cleanly

MongoDB 7.0.34 is the first MongoDB version with official Amazon Linux 2023 aarch64 builds.

### 4. Test classes — @ContextConfiguration annotation

Added `@ContextConfiguration(initializers = EmbeddedMongoContextInitializer.class)` to all Spring context test classes (those using `@SpringBootTest` or `@DataMongoTest`) in the four affected services:

**auth-service:**
- `AuthServiceApplicationTests`
- `UserControllerTest`
- `UserRepositoryTest` (also removed unused `EmbeddedMongoAutoConfiguration` import)

**account-service:**
- `AccountServiceApplicationTests`
- `AccountControllerTest`
- `AccountRepositoryTest`
- `StatisticsServiceClientFallbackTest`

**statistics-service:**
- `StatisticsServiceApplicationTests`
- `StatisticsControllerTest`
- `DataPointRepositoryTest`
- `ExchangeRatesClientTest`

**notification-service:**
- `NotificationServiceApplicationTests`
- `RecipientControllerTest`
- `RecipientRepositoryTest`

### 5. Test files — Mockito API compatibility fixes

**auth-service/MongoUserDetailsServiceTest.java:**
- Changed `import static org.mockito.Matchers.any` → `import static org.mockito.ArgumentMatchers.any`
- `org.mockito.Matchers` class was deprecated in Mockito 2.x and removed in Mockito 3.x+.

**statistics-service/StatisticsControllerTest.java:**
- Changed `import static org.mockito.internal.verification.VerificationModeFactory.times` → `import static org.mockito.Mockito.times`
- Using public API instead of internal Mockito classes is more stable across versions.

## Build Status

| Module | Compile | Tests |
|--------|---------|-------|
| config | ✅ | N/A (no tests) |
| monitoring | ✅ | ✅ 1/1 passed |
| registry | ✅ | N/A (no tests) |
| gateway | ✅ | ✅ 2/2 passed |
| auth-service | ✅ | ✅ 9/9 passed |
| account-service | ✅ | ✅ 14/14 passed |
| statistics-service | ✅ | ⚠️ 14/16 passed (2 pre-existing failures) |
| notification-service | ✅ | ✅ 18/18 passed |
| turbine-stream-service | ✅ | N/A (no tests) |

**Overall: All modules compile. 58/60 tests pass.**

## Known Issues / Next Steps

### Pre-existing Test Failure: ExchangeRatesClientTest (unrelated to Java 21)
- **Location:** `statistics-service/src/test/java/.../client/ExchangeRatesClientTest.java`
- **Error:** `AssertionError: expected:<null> but was:<USD>` (2 test failures)
- **Root Cause:** The `exchangeratesapi.io` API now requires an access key (`access_key=YOUR_ACCESS_KEY`). When called without a key, it returns `{"success": false, "error": {"code": 101, "type": "missing_access_key"}}` — an error response where `base`, `date`, and `rates` fields are null.
- **This is NOT a Java 21 issue.** The external API authentication model changed.
- **Recommended Fix:** Replace the live external API calls with a mock/stub in the test, OR configure the test with a valid API key via test properties. The production code already has a `ExchangeRatesClientFallback` for circuit breaking.

### Spring Boot 2.0.3 end-of-life
- The project uses Spring Boot 2.0.3.RELEASE (EOL since 2019) and Spring Cloud Finchley.RELEASE (EOL).
- While the build now works on Java 21, it required adding back removed Java EE APIs (JAXB, JAF) and numerous workarounds.
- **Recommended:** Upgrade to Spring Boot 3.3.x / Spring Cloud 2024.0.x for proper Java 21 support. This would eliminate all the workarounds applied here.

### MongoDB Version for Tests
- Tests now download MongoDB 7.0.34 (ARM64 Amazon Linux 2023 build) on first run.
- The binary is cached in `~/.embedmongo/` after the first download.
- Subsequent test runs will be faster as the download is skipped.

### flapdoodle 4.x API incompatibility with Spring Boot 2.0.3 EmbeddedMongoAutoConfiguration
- Spring Boot 2.0.3's built-in `EmbeddedMongoAutoConfiguration` uses flapdoodle 2.x API (MongodStarter).
- Flapdoodle 4.x removes the old API entirely, so the old auto-configuration is simply skipped.
- The `EmbeddedMongoContextInitializer` bridges flapdoodle 4.x to Spring Boot 2.0.3's test context.
