# ADR-0002: OpenSearch as the vector store

- Status: Accepted
- Date: 2026-07-02

## Context
PayIntel answers questions over a payments-domain corpus (gateway/error-code docs, dispute
reason-code glossaries, payout and onboarding policies) plus structured records. Retrieval
needs to serve two very different query shapes:

1. Exact-token lookups — response code `05`, a specific MID, a reason code — where lexical
   matching is decisive.
2. Paraphrased, semantic questions — "why would a payout be held?" — where vector similarity
   wins.

The project also needs a store that is realistic to talk about in interviews and that the
developer is deliberately building skills in.

## Decision
Use **OpenSearch 2.x** (kNN plugin, HNSW) as the single store for **both** lexical (BM25) and
vector (kNN) retrieval, and fuse the two result sets with reciprocal rank fusion (RRF).
Spring AI's OpenSearch vector store integration is used for the vector side (added in weeks 3-4).

## Consequences
- Positive: one system serves hybrid retrieval, avoiding a second dedicated vector database
  and the operational split-brain of keeping two stores in sync. HNSW parameters
  (`m`, `ef_construction`, `ef_search`) become a concrete tuning/benchmark story. Directly
  builds the OpenSearch depth the developer is targeting.
- Negative / watch-outs: OpenSearch kNN tuning is less turnkey than a purpose-built vector DB;
  memory use of HNSW graphs must be watched; index mapping (a `text` field for BM25 and a
  `knn_vector` field for embeddings) must be designed up front.

## Alternatives considered
- **A dedicated vector DB (e.g. pgvector, a managed vector store).** Cleaner vector ergonomics,
  but adds a second system for lexical search or forces lexical into a store not built for it,
  and does not advance the OpenSearch skill goal.
- **Pure vector search, no lexical.** Rejected: it fails the exact-code lookups that dominate
  payments support queries — the failure mode ADR-0002 exists to avoid.

## Notes
The retrieval benchmark (lexical vs vector vs hybrid; recall@k and MRR against a labelled
query set) is the artifact that validates this decision. See docs/PayIntel-project-plan.md,
weeks 2-4.
