# PayIntel

An AI operations copilot for a payments platform: RAG + agentic tool-use over synthetic
payments data, with hybrid semantic search on OpenSearch, event-driven anomaly detection on
Kafka, packaged with Docker.

This repository is the week-1 scaffold. The full plan lives in
[`docs/PayIntel-project-plan.md`](docs/PayIntel-project-plan.md); architecture and
technology decisions are recorded as ADRs in [`docs/adr/`](docs/adr).

## Stack
- Java 17 (toolchain-pinned)
- Spring Boot 4.1 · Gradle 8.14.3 (Groovy DSL, wrapper committed)
- OpenSearch 2.x · Ollama · (Kafka, gRPC/Feign added in later phases)

> On versions: the project plan targeted Spring Boot 3.3+, but Spring Boot 3.x reached
> open-source end of life on 30 June 2026. This scaffold uses Spring Boot 4.1, which is the
> current supported baseline **and still requires only Java 17**. See
> [ADR-0001](docs/adr/0001-stack-choices.md).

## Prerequisites
- JDK 17 or newer (the build runs on 17–26; it compiles to 17)
- Docker + Docker Compose

## Quickstart

### 1. Start the local stack
```bash
docker compose up -d
```
This brings up OpenSearch (`:9200`), OpenSearch Dashboards (`:5601`), and Ollama (`:11434`).

Verify:
```bash
curl http://localhost:9200/_cluster/health   # OpenSearch
# Dashboards: open http://localhost:5601 in a browser
```

Pull the embedding model used from week 3 onward:
```bash
docker exec -it payintel-ollama ollama pull nomic-embed-text
```

### 2. Build everything
```bash
./gradlew build
```
First run downloads Gradle 8.14.3 and the dependencies, then compiles all modules and runs
the tests.

### 3. Run the services
```bash
./gradlew :payintel-service:bootRun          # http://localhost:8080
./gradlew :transaction-service:bootRun       # http://localhost:8081
./gradlew :merchant-risk-service:bootRun     # http://localhost:8082
```

Health checks:
```bash
curl http://localhost:8080/api/health
curl http://localhost:8080/actuator/health
```

## Module layout
```
payintel/
├── common/                  shared DTOs (and protobuf defs later)
├── payintel-service/        the AI copilot (RAG + agent) — the main service
├── transaction-service/     downstream service, owns transaction data (week 10)
├── merchant-risk-service/   downstream service, risk scores + KYC (week 10)
├── docker-compose.yml       OpenSearch + Dashboards + Ollama
└── docs/
    ├── PayIntel-project-plan.md
    └── adr/                 architecture decision records
```

## Week-1 checklist
- [x] Multi-module Gradle skeleton (Groovy DSL), Spring Boot 4.1, Java 17 toolchain
- [x] `docker-compose.yml` with OpenSearch, Dashboards, Ollama
- [x] Application health endpoint + smoke test
- [x] ADR-0001 (stack) and ADR-0002 (OpenSearch as vector store)
- [ ] `docker compose up` clean on your machine
- [ ] `ollama pull nomic-embed-text` and confirm an embedding call works
- [ ] `./gradlew build` green

Next up is week 2 (synthetic data) and week 3 (ingestion + embeddings). See the plan.
