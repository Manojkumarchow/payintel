# ADR-0001: Core stack choices

- Status: Accepted
- Date: 2026-07-02

## Context
PayIntel is a payments-domain AI copilot built as a portfolio and interview-preparation
project over roughly three months. It must demonstrate current, credible engineering
choices: an interviewer should read the stack and see something they would actually run
in 2026, not an outdated tutorial scaffold.

Constraints:
- Java 17 as the language baseline (a hard requirement).
- Gradle as the build tool, Groovy DSL.
- Spring ecosystem, since that is the target job market (backend + AI at fintech firms).

## Decision
- **Java 17.** Kept as the source/target level via a Gradle Java toolchain, so the build
  is reproducible regardless of the JDK the developer happens to run.
- **Spring Boot 4.1.** This is the current, open-source-supported baseline (supported
  through July 2027). Spring Boot 3.x reached open-source end of life on 30 June 2026, so
  starting a new 2026 project on 3.x would ship known-EOL. Crucially, Spring Boot 4.x still
  requires only **Java 17**, so the Java-17 constraint is fully preserved.
- **Gradle 8.14.3 (Groovy DSL), via the wrapper.** Spring Boot 4.x requires Gradle 8.14+
  (or Gradle 9). The wrapper is committed so the project bootstraps with `./gradlew` and
  needs no pre-installed Gradle.
- **Multi-module layout.** One `common` module for shared DTOs/protos, one `payintel-service`
  (the AI copilot), and two downstream services (`transaction-service`, `merchant-risk-service`)
  so that inter-service calls cross a real network boundary later (gRPC vs Feign benchmark).
- **Dependency management via the Spring Boot BOM platform** (`spring-boot-dependencies`),
  not the `io.spring.dependency-management` plugin, keeping the build to a single managed
  version source.

## Consequences
- Positive: current supported platform; Java 17 preserved; clean module seams for the
  later AI, retrieval, event, and inter-service work; reproducible builds via toolchain.
- Negative / watch-outs: Spring Boot 4 brings Jackson 3 (`tools.jackson`), removes Undertow
  and JUnit 4, and clears 3.x deprecations. Learning material still skews toward 3.x + Spring
  AI 1.x, so some examples need translation to the 4.x / Spring AI 2.x APIs.
- Spring AI (added in weeks 3+) will be **2.0.x**, which targets Spring Boot 4.0/4.1 — the
  two decisions are consistent by design.

## Alternatives considered
- **Spring Boot 3.5 + Spring AI 1.0.** More tutorials and Stack Overflow answers, but 3.5 is
  OSS-EOL as of 30 June 2026; a weaker signal for a brand-new project.
- **Maven instead of Gradle.** Rejected: Gradle is the stated preference and gives cleaner
  multi-module ergonomics.
- **Single-module app.** Rejected: it would remove the real network hop that makes the
  gRPC-vs-Feign benchmark meaningful.
