# PayIntel — Project Plan & Design Doc

*An AI operations copilot for a payments platform. RAG + agentic tool-use over synthetic payments data, with hybrid semantic search on OpenSearch, event-driven anomaly detection on Kafka, packaged with Docker.*

**Stack:** Java 17 · Spring Boot 3.3+ · Gradle (Kotlin DSL) · Spring AI · OpenSearch 2.x · Kafka · gRPC + Feign · Docker Compose
**Cadence:** ~2 hrs/evening × 5 evenings = ~10 hrs/week over 12 weeks (~120 hrs)
**Goal:** A portfolio-grade system that doubles as a whiteboard-ready interview story for senior/staff backend + AI roles at fintech companies.

---

## 1. Scope

### What it is
A single service that lets a payments-ops or support engineer ask natural-language questions and get **grounded, cited answers** plus **agentic actions** over a synthetic payments dataset. Example prompts:

- "Why did merchant M-4821's last three payouts fail?"
- "Summarize open disputes for this MID this week and their reason codes."
- "This transaction was declined with code `05` — what does that mean and what should the merchant do?"
- "Anything anomalous in today's transaction stream?"

### What it is NOT
- Not Nestiti and shares no code with it.
- Not a real payment processor — every transaction, merchant, dispute, and payout is synthetic data you generate. No real PII, no licensing or privacy exposure.
- Not a chatbot toy — the point is the retrieval quality, the agent safety model, and the system architecture around the LLM, all of which you can defend with numbers.

### In scope
- Synthetic domain data generator (merchants, transactions, disputes, payouts, policy/gateway docs).
- Hybrid retrieval (lexical + vector) over OpenSearch with reranking.
- RAG assistant with citations and an evaluation harness.
- Agentic layer with tool-calling to downstream services (human-in-the-loop for anything state-changing).
- Event-driven anomaly detection on a Kafka transaction stream.
- Inter-service communication over gRPC, with a Feign variant for benchmarking.
- Observability, resilience, full Docker Compose stack.
- Written artifacts: ADRs, a retrieval benchmark, a RAG eval report, a gRPC-vs-Feign benchmark, and an interview narrative.

### Out of scope (deliberately)
- A polished frontend. A minimal HTML page or just REST + a Swagger UI is enough; this is a backend/AI role play.
- Real payment-gateway integrations.
- Multi-tenant auth/RBAC beyond a token stub.
- Production deployment (Kubernetes, cloud). Docker Compose locally is the target; mention the cloud path in the design doc but don't build it.

### Success criteria (interview-oriented)
By week 12 you can, without notes:
1. Whiteboard the full architecture end to end and justify every box.
2. State your retrieval quality numbers (recall@k, MRR) and explain *why* hybrid beat pure-vector on your data.
3. Explain the agent's safety model — how it's prevented from taking a wrong money-touching action.
4. Compare gRPC vs Feign with your own latency/throughput figures.
5. Discuss the cost/latency/quality triangle for the whole system with specifics.

### Constraints
- Java 17, Spring Boot 3.3+, Gradle multi-module (Kotlin DSL). No Java 21 features so it stays portable to typical enterprise baselines.
- Local-first and free where possible (Ollama for embeddings; local or API chat model).
- ~10 hrs/week; depth over breadth is the governing rule.

---

## 2. Architecture

### 2.1 Component overview
```
Chat + REST API
      │
Spring AI orchestration  ──────►  Downstream services (gRPC / Feign)
  (ChatClient + RAG + agent)         transaction-service, merchant-risk-service
      │
Hybrid retrieval
  (BM25 + kNN + rerank)
      │
OpenSearch  ◄──── Ingestion pipeline (chunk + embed docs)
            ◄──── Kafka + anomaly detector (streams txn signals)
```

The RAG path is the vertical spine: API → orchestration → retrieval → OpenSearch. Two independent writers populate the index — a batch ingestion pipeline (unstructured policy/gateway docs) and a streaming anomaly detector (transaction signals). The agent branch reaches sideways to real microservices over the network, which is where gRPC/Feign and resilience live.

### 2.2 Gradle multi-module layout
```
payintel/
├── settings.gradle.kts
├── build.gradle.kts                 (common config, version catalog)
├── common/                          shared DTOs + .proto definitions
├── payintel-service/                the AI copilot (main service)
│   └── src/main/java/.../payintel/
│       ├── api/                     REST + chat controllers
│       ├── ingestion/               chunking, embedding, index writes
│       ├── retrieval/               hybrid search, RRF, reranker
│       ├── ai/                      ChatClient, RAG advisors, agent tools, eval
│       └── events/                  Kafka consumers, anomaly detector
├── transaction-service/             downstream: gRPC + REST, owns txn data
└── merchant-risk-service/           downstream: risk scores, KYC status
```
Keep `payintel-service` as one deployable with internal packages (not a module per concern — that's over-engineering for a solo project). The two downstream services are genuinely separate deployables so the network hop is real.

### 2.3 Synthetic domain model
Structured records (queried by agent tools, and some indexed for search):
- **Merchant** — `mid`, name, category (MCC), onboarding status, risk score, KYC status.
- **Transaction** — `txnId`, `mid`, amount, currency, status, gateway, `responseCode`, timestamp, `failureReason`.
- **Dispute / chargeback** — `disputeId`, `txnId`, reason code, status, evidence-due date.
- **Payout** — `payoutId`, `mid`, amount, status, settlement date, hold reason.

Unstructured docs (the RAG corpus, generated as markdown):
- Gateway integration & error-code reference (what `05`, `51`, `54` mean and remediation).
- Dispute reason-code glossary.
- Payout & settlement policy docs.
- Merchant onboarding / KYC policy docs.

Generate a few hundred merchants, tens of thousands of transactions, and ~30–60 policy docs. Enough to make retrieval non-trivial and the anomaly stream interesting.

### 2.4 Key technical decisions (write these as ADRs)
| Decision | Choice | Why |
|---|---|---|
| Vector store | OpenSearch (kNN plugin, HNSW) | You're already learning it; one store for lexical + vector avoids a second system. |
| Retrieval | Hybrid: BM25 + kNN, fused with RRF | Payments docs are full of exact codes (`05`, MIDs) where lexical wins; vector wins on paraphrase. |
| Reranking | Cross-encoder over top-N | Test whether it earns its latency; don't assume. |
| Embeddings | Local via Ollama (e.g. `nomic-embed-text`) | Free, private, fast enough; swap-in API embeddings is one config change to compare. |
| Chat model | Spring AI, API-backed (with Ollama fallback) | Quality for grounded generation; abstract behind `ChatClient` so it's swappable. |
| Inter-service | gRPC primary, Feign variant | Real network hop + the benchmark you want. |
| Streaming | Kafka | Real event backbone for anomaly detection; standard fintech expectation. |
| Resilience | Resilience4j | Circuit breakers/timeouts on the agent→service calls. |
| Testing | JUnit 5 + Testcontainers | Spin up OpenSearch/Kafka in integration tests — strong senior signal. |
| Observability | Micrometer + Prometheus + Grafana + Zipkin | Trace a request through retrieval → LLM → tool call. |

### 2.5 Full local stack (Docker Compose services)
`opensearch`, `opensearch-dashboards`, `kafka` (+ `zookeeper` or KRaft), `ollama`, `prometheus`, `grafana`, `zipkin`, plus the three Spring Boot services. One `docker compose up` should bring the whole thing online.

---

## 3. Weekly plan

Each week has a focus, concrete tasks sized for ~10 hrs, a deliverable, and one **deep dive** — the research question that becomes an interview talking point. The deep dives are the differentiator; a demo shows you can wire things up, the deep dives show you can reason about them.

### Week 1 — Foundation
- `gradle init` multi-module skeleton (Kotlin DSL, version catalog), Spring Boot 3.3.
- Docker Compose with OpenSearch + Dashboards + Ollama; confirm all healthy.
- Write ADR-0001 (stack choices) and ADR-0002 (why OpenSearch as the vector store).
- Health-check REST endpoint and a smoke test.
- **Deliverable:** repo builds, stack comes up, two ADRs committed.
- **Deep dive:** OpenSearch kNN internals — HNSW graph, and what `m`, `ef_construction`, `ef_search` trade off (recall vs latency vs memory).

### Week 2 — Synthetic data
- Data generator for merchants, transactions, disputes, payouts (realistic distributions: most transactions succeed, a long tail of failure codes).
- Generate the markdown policy/gateway doc corpus.
- Seed structured data into MySQL (owned by the downstream services later); write docs to a folder for ingestion.
- **Deliverable:** reproducible dataset + a labeled question set (~30 Q→relevant-doc pairs) for later benchmarking.
- **Deep dive:** what makes a *good* evaluation set — why you label relevance now, before building retrieval, to avoid fooling yourself.

### Week 3 — Ingestion pipeline
- Chunking strategy (start with fixed-size + overlap; make it pluggable).
- Embed chunks via Ollama; write to an OpenSearch index with both a `text` field (BM25) and a `knn_vector` field.
- Spring AI `VectorStore` wired to OpenSearch.
- **Deliverable:** `POST /ingest` populates the index; you can eyeball results in Dashboards.
- **Deep dive:** chunk size vs retrieval quality — run the same query set across 2–3 chunk sizes and record the effect.

### Week 4 — Hybrid search
- BM25 query + kNN query, fused with reciprocal rank fusion (RRF).
- Retrieval evaluation runner: recall@k and MRR against your labeled set, comparing lexical-only / vector-only / hybrid.
- **Deliverable:** a `retrieval-benchmark.md` with a results table. **This is your headline artifact.**
- **Deep dive:** where lexical beats vector and vice versa — concretely, exact-code lookups (`responseCode 05`, a specific MID) vs paraphrased policy questions.

### Week 5 — RAG assistant (core)
- Spring AI `ChatClient` with a RAG advisor: retrieve → assemble context → grounded answer.
- Citations: every answer references the source chunks it used.
- Basic prompt design + a refusal path when context is insufficient.
- **Deliverable:** `POST /ask` returns grounded, cited answers over the corpus.
- **Deep dive:** grounding and hallucination — how citations + a "insufficient context" guardrail change answer trustworthiness.

### Week 6 — Reranking + RAG evaluation
- Add a cross-encoder reranker over top-N retrieved chunks.
- Eval harness: faithfulness + answer-relevance via LLM-as-judge; context precision/recall from the labeled set.
- Compare RAG quality and latency with vs without reranking.
- **Deliverable:** `rag-eval-report.md` with metrics and the rerank cost/benefit verdict.
- **Deep dive:** does reranking earn its latency here? Quantify it rather than assuming yes.

### Week 7 — Agentic layer (tools)
- Define tools via Spring AI function calling: `lookupTransaction`, `getMerchantRiskScore`, `listDisputes`, `draftRefund`.
- Multi-step orchestration: the model decides which tools to call and in what order.
- Read tools hit stub data first (real services arrive week 10).
- **Deliverable:** the assistant answers questions that require live lookups, not just document retrieval.
- **Deep dive:** tool-call reliability — handling malformed/failed tool calls, retries, and keeping the loop bounded.

### Week 8 — Agent safety & human-in-the-loop
- Any state-changing tool (`draftRefund`) produces a *proposed action* that requires explicit confirmation; it never executes autonomously.
- Input/output guardrails: validate tool arguments, cap amounts, log every decision.
- **Deliverable:** a demonstrable "the agent proposes, a human approves" flow for money-touching actions.
- **Deep dive:** why detection/proposal is separated from execution near money — the core safety story fintech interviewers probe.

### Week 9 — Event backbone + anomaly detection
- Kafka producer streams synthetic transaction events; a consumer maintains rolling baselines (per-merchant failure rate, velocity).
- Flag anomalies with a statistical rule; the LLM *explains* flagged anomalies but does not decide them.
- Write anomaly signals back into OpenSearch so the assistant can answer "what looked off today?"
- **Deliverable:** live anomaly feed queryable through the assistant.
- **Deep dive:** why the LLM narrates but the deterministic rule decides — separating detection from explanation.

### Week 10 — Real microservices (gRPC + Feign)
- Stand up `transaction-service` and `merchant-risk-service` as real Spring Boot deployables backed by MySQL.
- Expose them over gRPC (proto in `common`); wire the agent's read tools to call them.
- Build a Feign variant of the same calls behind a flag.
- Add Resilience4j circuit breakers + timeouts on these calls.
- **Deliverable:** agent tools now cross a real network boundary with resilience.
- **Deep dive:** gRPC vs Feign — protocol, serialization, streaming, and where each fits.

### Week 11 — Observability, resilience, benchmark
- Micrometer metrics + Prometheus + Grafana dashboard; Zipkin tracing across retrieval → LLM → tool call.
- Load-test the gRPC vs Feign paths; record latency (p50/p95/p99) and throughput.
- Testcontainers integration tests for OpenSearch + Kafka.
- **Deliverable:** `grpc-vs-feign-benchmark.md` + a Grafana dashboard screenshot in the repo.
- **Deep dive:** reading a distributed trace to find where time actually goes in a RAG+agent request.

### Week 12 — Packaging & interview narrative
- Architecture diagram, README with quickstart, design doc consolidating the ADRs.
- Write the interview narrative: 3–4 STAR stories and the trade-off talking points below.
- Record a 3–5 min screen demo.
- **Deliverable:** a repo a hiring manager can clone, run, and understand in 15 minutes.
- **Deep dive:** the full cost/latency/quality triangle — how you'd tune it differently for a support tool vs a real-time fraud path.

---

## 4. Research artifacts (your interview currency)
These four written outputs are what make the project read as senior rather than "did a tutorial":
1. **`retrieval-benchmark.md`** — lexical vs vector vs hybrid, recall@k / MRR.
2. **`rag-eval-report.md`** — faithfulness, relevance, context precision/recall; rerank cost/benefit.
3. **`grpc-vs-feign-benchmark.md`** — latency percentiles + throughput under load.
4. **ADR set** — every non-trivial decision, with the alternatives you rejected and why.

## 5. Interview mapping
- **System design round:** whiteboard §2. Lead with the dual-writer index and the agent safety boundary.
- **AI/LLM depth:** retrieval benchmark, reranking verdict, grounding/guardrails, LLM-as-judge eval.
- **Backend depth:** gRPC vs Feign numbers, Kafka anomaly pipeline, Resilience4j, Testcontainers.
- **Fintech domain:** the whole thing speaks payments — disputes, payout holds, response codes, refund safety.
- **Behavioral/STAR:** "I benchmarked three retrieval strategies and chose hybrid because…", "I separated anomaly detection from LLM explanation because…"

## 6. Risk & cut-line
If you fall behind, protect the RAG + agent + hybrid-search core (weeks 1–8, 12). **Cut in this order:** the Feign variant → Grafana dashboards → the anomaly-detection stream (weeks 9). Never cut the retrieval benchmark or the agent safety model — those are the two things interviewers remember.

## 7. Week-1 checklist
- [ ] `gradle init`, add Spring Boot 3.3 + Spring AI + version catalog.
- [ ] `docker-compose.yml` with `opensearch`, `opensearch-dashboards`, `ollama`; `docker compose up` clean.
- [ ] `ollama pull nomic-embed-text` and confirm an embedding call works.
- [ ] Health endpoint + smoke test green.
- [ ] Commit ADR-0001 and ADR-0002.
