# Evaluation: Collaborative Study App (`outputs/Collaborative_Study_App_Plan.md`)

## Context
The user asked for an honest read on whether this plan is a strong junior-CS portfolio project in the 2026 job market, and what would make it more unique. This is advice only. Nothing gets implemented.

## Verdict
**It's above average, but only if you build the backend core well. The product idea won't make it stand out.**

### What's strong (the parts recruiters and interviewers will notice)
- **A real distributed-systems problem.** Server-assigned revisions, idempotent operation IDs, snapshot plus catch-up on reconnect, and save-before-broadcast. That's sync-engine design, and most junior projects never get past CRUD.
- **Authorization enforced in three places**: database rows, file storage and WebSocket sessions. This is a good interview topic ("how do you stop a removed member who still has a socket open?").
- **Version-pinned annotations with page-relative geometry.** Shows you thought about how the data model changes over time.
- **Testing plan**: two-browser Playwright, duplicate delivery, nonmember access. Rare at junior level.
- **Disciplined scope**: prototype first, then a pilot with real groups.

### What's weak
1. **"Study app / Notion-Figma for students" is one of the most common portfolio categories.** Reviewers will see the title and assume it's a CRUD app. Lead with the engineering, not the product.
2. **Supabase hides your backend skill.** Auth, database and storage are managed, so the custom WebSocket service is the only part that proves you can do backend work. It has to be excellent and documented.
3. **Feature sprawl.** Meeting polls, goals, tasks and notes are commodity features that add surface area but no signal. A half-finished app with 8 features is worse than a polished one with 3.
4. **No numbers yet.** In this market, "built X" loses to "built X, handling N concurrent users at p95 Y ms, used by Z real students."

## What to add to make it unique (ranked by signal per effort)

1. **Session replay / time-travel scrubber (high signal, cheap).** You already plan an ordered revision log per document version, which is basically event sourcing. Add a timeline slider that replays how a study session's annotations evolved. It demos well, it's visually memorable, and it shows you understand the architecture you built.
2. **Measured reliability report in the README.**
   - Load test (k6 or Artillery): e.g. 100 simulated clients across rooms, broadcast latency at p50/p95/p99.
   - Chaos test: kill the WebSocket server mid-session, restart it, and show zero lost or duplicated annotations.
   - These give you concrete resume numbers.
3. **Horizontal scaling of the WebSocket tier.** Run 2+ instances with Redis pub/sub (or Postgres LISTEN/NOTIFY) for cross-instance broadcast, and write up how you keep revision ordering correct across instances. This is the "distributed systems" line that separates you from other juniors.
4. **"Confusion heatmap" (the unique product feature).** Aggregate unresolved questions, highlights and comment density per page across the group. It shows which pages the group struggles with and can generate a review agenda for the next meeting. It's data-driven and specific to studying, which most competitors don't do.
5. **Grounded AI, done carefully (optional, 2026-relevant).** Not a chatbot. Generate practice questions *from the group's own unresolved questions and highlighted passages*, with citations back to the exact page and annotation (pgvector + embeddings). Include a small evaluation (e.g. are the citations correct?). Generic AI wrappers are a negative signal. Grounded and evaluated AI is a positive one.
6. **Observability.** OpenTelemetry traces across Next.js → WebSocket → Postgres, plus a small Grafana or metrics dashboard. It's cheap to add and signals production thinking.
7. **An architecture decision record (ADR) on CRDT vs server-ordered revisions.** Explain why you chose server revisions over Yjs or Automerge for annotations. Optionally use Yjs for live notes and compare the two. Interviewers love tradeoff writeups.

## Suggested scope adjustment
- **Keep:** rooms, invites, roles, PDF annotation sync, reconnect recovery, unresolved questions → tasks, the heatmap, replay.
- **Cut or defer indefinitely:** meeting polls, goals, the large canvas, calendar features.
- **Order:** core sync → authz → reliability tests and load numbers → replay → heatmap → scaling → (optional) AI.

## Backend-oriented architecture (Supabase = Postgres + Auth only)

- **Next.js**: UI only. Uses Supabase Auth to log in and sends the user's access token to your API. No business logic in Next.js server code, and no direct database calls from the browser.
- **API service (yours)**: Fastify (TypeScript), Go, or Spring Boot. Verifies Supabase tokens against Supabase's published public keys. Owns rooms, invites, roles, materials, tasks and questions. Write an OpenAPI spec.
- **Realtime service (yours)**: WebSocket with the same token check. Redis pub/sub so updates reach users on any server instance. Presence in Redis with expiry.
- **Database**: Supabase Postgres accessed only by your services (through the pooler). Your own migrations. Turn on RLS with no policies so the browser can't reach tables through Supabase's built-in API.
- **Files**: S3-compatible storage (Cloudflare R2, or MinIO locally). Presigned upload and download links issued by the API, plus a "finalize upload" step that checks size, type and checksum.
- **Worker + job queue** (pg-boss or BullMQ): PDF processing (page count, thumbnails, text extraction for search), invite emails, compacting the annotation log into snapshots. Retries, a failed-jobs queue, and jobs that are safe to run twice.
- **Transactional outbox**: save the annotation and an "event" row in one transaction, and a publisher sends it to Redis. That way nothing is broadcast that wasn't saved, and nothing saved goes unbroadcast.
- **Search**: Postgres full-text search over extracted PDF text.
- **Rate limiting**: Redis token bucket on the API and WebSocket.
- **Ops**: docker-compose for local dev, Testcontainers integration tests in GitHub Actions, OpenTelemetry + Prometheus metrics. Frontend on Vercel; API, realtime and worker on Fly.io, Railway or Render.

## How you'll know it worked (portfolio "verification")
- A public demo plus a 60–90s video showing two browsers, a server kill and recovery, and replay.
- A README with an architecture diagram, permission rules, load-test numbers and ADRs.
- At least one real pilot group, with numbers (sessions, active members, return visits).
- A resume bullet like: *"Built a real-time collaborative PDF annotation service (Node/WebSocket, Postgres) with idempotent ops and gap-free reconnect recovery; sustained 100 concurrent clients at p95 < 80 ms; piloted with 5 study groups (N students)."*
