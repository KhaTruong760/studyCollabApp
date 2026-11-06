# Collaborative Study App Plan

*Product and implementation summary*

November 6 2026

Build a shared study room where students upload course materials, annotate together, schedule sessions, share notes, and track tasks and learning goals. The chosen direction is a Figma-inspired workspace that starts with documents and adds a larger canvas later.

*Stack: Next.js frontend, Spring Boot backend, deployed on AWS. This architecture supersedes the Supabase-based "Backend-oriented architecture" section in `Project_Evaluation_and_Backend_Plan.md`.*

## App concept

### Purpose and audience

Start with existing college study groups of roughly 3 to 6 students preparing for an exam or completing a project. The product should help them know what to study, when to meet, and what to do next. Its value comes from connecting those activities into one repeatable study routine.

The idea is promising, but demand remains a hypothesis. Whiteboarding and note-taking tools already cover individual features; the proposed advantage is a simpler workflow built around student group study.

### Core capabilities

| Capability | Student outcome |
| --- | --- |
| Private study rooms | Invite classmates and organize work by course, exam, or project. |
| Documents and annotations | Read PDFs and images together; draw, highlight, and comment. |
| Shared notes | Write summaries together and link them to study materials. |
| Meeting planning | Vote on times, set an agenda, and share a meeting link. |
| Tasks and goals | Assign preparation work and track learning outcomes. |
| Unresolved questions | Flag confusing concepts and turn them into follow-up work. |

### The study routine

Prepare → Meet → Work together → Follow up

Example: A group uploads a biology worksheet, votes on a meeting time, divides preparation tasks, annotates diagrams during the session, then saves notes and assigns the questions that remain unresolved.

## The document first workspace

Use a familiar editor layout with simple study tools. Opening a document should immediately give the group a shared place to work. Students can discuss a specific page and write explanations beside the material.

| Area | Contents |
| --- | --- |
| Left sidebar | Documents, page thumbnails, and saved boards. |
| Center | The selected PDF or image with an annotation layer. |
| Toolbar | Select, pan, pen, highlighter, text, shapes, eraser, and comment. |
| Right sidebar | Discussion threads, shared notes, and unresolved questions. |
| Top bar | Room name, active classmates, sharing, and Follow presenter. |

### Two connected views

- Document view first. Read and annotate PDFs page by page. This is the default for slides, readings, and worksheets.
- Canvas view later. Arrange selected pages, images, sticky notes, and drawings across a larger board for concept maps and problem solving.

### Collaboration behavior

- Independent navigation. Each student controls their own page and zoom. Following a presenter is optional.
- Stable documents. Lock document pages by default so drawing does not accidentally move them.
- Persistent work. Save annotations and notes for classmates who join later; show saving and connection status.
- Contextual discussion. Attach comments and questions to the relevant page or drawing. Let unresolved questions become assigned tasks.

### Documents and annotations

Keep the original file separate from the saved annotation layer. Store each annotation against a document version and page, using positions relative to that page so it stays aligned across zoom levels and screen sizes. Give each completed stroke, highlight, or comment a unique ID. Live cursors, selections, and unfinished stroke previews are temporary presence data; save the completed annotation.

Replacing a file should create a new document version. Existing marks remain attached to the version on which they were created. Begin with PDFs and images; students can export Word documents and slides to PDF.

## Recommended technical architecture

Use Next.js only for the web interface. All business logic lives in one Spring Boot codebase, built as a modular monolith. The same build runs as the **API**, **realtime** or **worker** service depending on its Spring profile. You keep a single codebase, and the realtime tier can still be scaled on its own later. PostgreSQL is the source of truth for permissions, annotations, revisions, tasks and file metadata. Everything runs on AWS managed services. Validate the WebSocket design with a two-person annotation prototype before expanding the app.

```
                        ┌──────────────────────────────┐
  Browser (Next.js) ───►│ Amplify Hosting              │  UI only
     │      │           └──────────────────────────────┘
     │      │ REST (JWT)            WebSocket (JWT)
     │      ▼                          ▼
     │   ┌──────────── ALB (HTTPS /api/*, WSS /ws) ──────────┐
     │   ▼                                                    ▼
     │  Spring Boot API  ◄──── same codebase ────►  Spring Boot Realtime
     │  (rooms, invites,                            (annotation ops, presence,
     │   materials, tasks)                           revisions, catch-up)
     │      │      │                                     │       │
     │      │      └──────────► PostgreSQL (RDS) ◄───────┘       │
     │      │                   source of truth + outbox         │
     │      └────────► Redis (ElastiCache) ◄─────────────────────┘
     │                 pub/sub fan-out, presence, rate limits
     │
     └── presigned PUT/GET ──► S3 (PDFs, thumbnails)
                                  │ finalize upload
                                  ▼
                           SQS ──► Spring Boot Worker
                                   (PDFBox: page count, thumbnails,
                                    text extraction; SES emails)
```

### Tools

| Layer | Tool | Responsibility |
| --- | --- | --- |
| Frontend | Next.js, React, TypeScript | Screens, routing and forms. Calls the Spring API with the user's access token; no business logic or database access. |
| Frontend | shadcn/ui and Tailwind CSS | Dialogs, tabs, sidebars and the editor layout. |
| Frontend | pdfjs-dist with an SVG overlay | Renders PDF pages beneath the annotation layer. |
| Frontend | perfect-freehand | Smooth pen and highlighter strokes. |
| Frontend | TanStack Query, Zustand, Zod | REST data caching; local room state (tool, presence, pending ops); validation of WebSocket messages. |
| Frontend | Tiptap | Saved shared notes. Live co-editing comes later. |
| Backend | Java 21 and Spring Boot 3 | API, realtime and worker profiles in one codebase. Uses virtual threads. |
| Backend | Spring WebSocket (plain `WebSocketHandler`) | A custom JSON annotation protocol with operation IDs, revisions and catch-up. |
| Backend | Spring Security OAuth2 Resource Server | Validates Cognito JWTs on REST requests and on the WebSocket handshake. |
| Backend | Spring Data JPA and Flyway | Data access and versioned schema migrations. Annotation geometry is stored as `jsonb`. |
| Backend | springdoc-openapi and openapi-typescript | Publishes the OpenAPI spec and generates a typed client for the frontend. |
| Backend | Bucket4j (Redis-backed) | Rate limiting on the API and WebSocket. |
| Backend | Apache PDFBox | Page count, thumbnails and text extraction in the worker. |
| Backend | Spring Cloud AWS | Integration with S3, SQS, SES and Secrets Manager. |
| AWS | Amazon Cognito | Student sign-up, sign-in and token issuing. |
| AWS | RDS PostgreSQL | Memberships, document versions, annotations, revisions, outbox, tasks and notes. |
| AWS | ElastiCache (Redis or Valkey) | Cross-instance pub/sub, presence with expiry, and rate-limit buckets. |
| AWS | S3 | Private PDFs and thumbnails, accessed through presigned URLs issued by the API. |
| AWS | SQS with a dead-letter queue | Background jobs (document processing, invite emails, log compaction) with retries. |
| AWS | SES | Invitation emails. |
| AWS | ECS Fargate, ECR and ALB | Runs the API, realtime and worker containers. A single ALB routes `/api/*` and `/ws` and carries WebSockets. |
| AWS | Amplify Hosting | Hosts the Next.js frontend. |
| AWS | Secrets Manager, Route 53, ACM, CloudWatch | Secrets, DNS, TLS certificates, logs and alarms. |
| Infrastructure | Terraform | All AWS resources as code, so the environment can be rebuilt. |
| Local dev | Docker Compose with LocalStack | Postgres, Redis, and fake S3 and SQS on a laptop. |
| Testing | JUnit 5 and Testcontainers | Integration tests against real Postgres and Redis. |
| Testing | Playwright | Two-browser collaboration, access control and reconnection tests. |
| Testing | k6 | WebSocket load tests that measure broadcast latency. |
| Observability | Actuator, Micrometer, OpenTelemetry | Health checks, metrics and traces across the frontend, API, realtime service and database. |
| CI/CD | GitHub Actions | Build, test, push images to ECR and deploy to ECS. |

### How access and data flow

A student signs in through Cognito and receives a JWT. The frontend sends this token with every REST request and with the WebSocket handshake. Spring Security validates it against Cognito's published keys. The API checks room membership and role before returning room data or issuing a presigned S3 link. The realtime service checks the user's role on every operation. When a member is removed, the server closes their open sockets.

A live annotation follows this path:

1. The client sends `create_stroke { opId, documentVersion, page, annotationId, geometry }` over the WebSocket.
2. The realtime service checks the sender's role and validates the event.
3. In a single Postgres transaction it increments the document version's revision, inserts the annotation and its change record, and writes an outbox row. A unique constraint on `opId` makes retried events harmless.
4. An outbox publisher sends the committed event to Redis pub/sub. Each realtime instance broadcasts it to its own sockets and acknowledges the sender.
5. A client that reconnects loads a snapshot with its revision, then fetches every change after that revision before applying live updates.

Postgres assigns the order of changes and Redis only distributes them, so ordering stays correct with any number of realtime instances. Live cursors and unfinished stroke previews pass through Redis without being saved.

Files are uploaded straight to S3 using a presigned PUT. The client then calls a finalize endpoint, which checks size, type and checksum, creates the document version, and queues an SQS job. The worker records the page count, generates thumbnails and extracts text for Postgres full-text search.

### Key technical decisions

Write each of these up as a short architecture decision record (ADR) in the repository.

- **No Kafka.** The Postgres revision and outbox tables already form a durable, ordered event log. Redis pub/sub handles fan-out and SQS handles jobs. Amazon MSK would add significant cost and operational work without solving a problem the app has. Reconsider if several independent consumers need to replay a high-volume event stream.
- **Plain WebSocket instead of STOMP.** The protocol (operation IDs, revisions, catch-up) is custom, and running STOMP across multiple instances needs an external broker relay.
- **Server-ordered revisions instead of CRDTs for annotations.** Annotations are mostly independent create and delete operations, so a single server order is simpler to reason about, test and replay. Yjs remains an option for live notes.
- **Modular monolith first.** API, realtime and worker share one codebase and run as separate ECS services through Spring profiles.
- **AWS cost guardrails.** Avoid NAT Gateways (use public subnets with strict security groups, or VPC endpoints). Share one ALB between services. Use free-tier sizes (`db.t4g.micro`, `cache.t4g.micro`). Set AWS Budgets alerts on day one.

### WebSocket annotation protocol

- Start with create and delete events for complete strokes, highlights, and comments. Each event includes a unique operation ID, document version, page, and annotation ID; create events also include page-relative geometry or comment content. Reject events for the wrong document version or insufficient room role.
- Give accepted changes a server-assigned, increasing revision for the document version. Save each change before acknowledging it or broadcasting it. Use operation IDs to avoid applying a retried change twice.
- When a client connects or reconnects, load a consistent snapshot of current annotations and its revision, then catch up on later events before processing live updates. If an event is missed, request changes since the last revision or reload the current state. Show connection and saving status in the interface.
- Let independent annotations coexist when students draw at the same time. For edits or deletion of the same annotation, define a clear server-side rule and test it before adding more editing tools.
- Keep WebSocket messages small and rate-limit transient updates. The WebSocket connection carries live events; persistence, access control, and recovery are separate backend responsibilities.

### Whiteboard implementation choice

Recommended path: PDF.js plus a custom annotation interface synchronized through the WebSocket service. PDF.js supplies rendering; the application implements annotation tools, collaboration rules, and recovery. If the larger canvas becomes central, evaluate tldraw and its synchronization backend. Its PDF editor example is useful, and production use requires an appropriate license.

## Data model and delivery plan

### Core records

Accounts and access: profiles (linked to the Cognito user ID), study_rooms, room_members, and expiring room_invites. Use owner, editor and viewer roles. Apply room membership rules the same way to database rows, presigned S3 links and WebSocket sessions.

Study content: materials with document_versions (each with a `current_revision` counter) and page references; annotations and annotation_changes with a revision number and a unique operation ID; outbox_events for committed changes waiting to be published; notes, tasks and unresolved questions. Link questions to their source page or annotation, and link tasks to the questions they resolve. Use database constraints and transactions to prevent duplicate memberships and inconsistent document or annotation records.

Scheduling (deferred): study_sessions, session_options and session_votes. Store confirmed times in UTC and keep timezone information for display.

### First release scope

Include private rooms, invitation links, PDF uploads, persistent shared annotations, live cursors, access control, reconnect recovery, unresolved questions that become assigned tasks, saved shared notes, and session replay. Make studying one uploaded document together the first complete experience.

Defer meeting polls, learning goals, live note co-editing, the larger canvas, built-in video calls, public group discovery, AI features, calendar integrations and native Office document editing.

### 8-week development plan

This schedule assumes one developer working about 15 to 20 hours a week. Each week ends with a goal that can be demonstrated or tested. If a week overruns, cut scope from weeks 7 and 8 rather than skipping the tests in weeks 3 to 5.

| Week | Focus | Goal (exit criteria) |
| --- | --- | --- |
| 1 | Foundations | `docker compose up` starts the full stack locally, and CI builds and tests both apps. |
| 2 | Annotation prototype | Two browsers draw on the same PDF and see each other's strokes and cursors in real time. |
| 3 | Accounts, rooms and permissions | A nonmember or viewer is rejected on both REST and WebSocket, covered by integration tests. |
| 4 | Uploads and persistence | Annotations survive a refresh, a replayed operation changes nothing, and uploaded PDFs show thumbnails. |
| 5 | Reconnect recovery and reliability | Killing and restarting the server mid-session loses or duplicates zero annotations. |
| 6 | AWS deployment | Two people can annotate together at a public HTTPS URL, and the monthly cost is known and capped. |
| 7 | Study workflow and scaling | Broadcast works across two or more realtime instances, and p50/p95/p99 latency is measured. |
| 8 | Session replay, polish and launch | The project is demo-ready, and the pilot starts the following week. |

**Week 1: Foundations**
- Set up the repository with `web/` (Next.js), `server/` (Spring Boot) and `infra/` (Terraform).
- Write a Docker Compose file with Postgres, Redis and LocalStack.
- Create the Spring Boot skeleton with Flyway, Actuator, a health endpoint and the API, realtime and worker profiles.
- Create the Next.js skeleton with shadcn/ui and the editor layout shell.
- Add a GitHub Actions pipeline that builds and tests both apps.

**Week 2: Annotation prototype**
- Render PDF pages with pdfjs-dist and add an SVG annotation overlay that uses page-relative coordinates.
- Build pen and highlighter tools with perfect-freehand.
- Write a Spring `WebSocketHandler` that broadcasts in memory, plus live cursors.
- Draft the message protocol (create and delete events, operation IDs) and validate it with Zod on the client.

**Week 3: Accounts, rooms and permissions**
- Add Cognito sign-up and sign-in to the frontend, and JWT validation through the Spring OAuth2 Resource Server.
- Build rooms, memberships and expiring invite links with owner, editor and viewer roles.
- Authenticate the WebSocket handshake, check the role on every operation, and close sockets when a member is removed.
- Write Testcontainers tests for nonmember and viewer access.

**Week 4: Uploads and persistence**
- Implement presigned S3 uploads, a finalize endpoint and document versions.
- Build the SQS worker: PDFBox page count, thumbnails and text extraction.
- Save annotations with server-assigned revisions and idempotent operation IDs.
- Add the transactional outbox and a publisher that sends committed events to Redis pub/sub.

**Week 5: Reconnect recovery and reliability**
- Add snapshot plus catch-up from the last revision, with gap detection on the client.
- Show connection and saving status in the interface.
- Write Playwright two-browser tests covering simultaneous drawing, duplicate delivery and nonmember access.
- Write a chaos test that kills the realtime server mid-session, restarts it and checks the result.

**Week 6: AWS deployment**
- Use Terraform to create the VPC, RDS, ElastiCache, S3, SQS with a dead-letter queue, Cognito, ECR, ECS Fargate services and an ALB (WSS routing, a longer idle timeout, health checks).
- Host the frontend on Amplify, with a domain and TLS through Route 53 and ACM.
- Deploy from GitHub Actions to ECR and ECS on merge to main.
- Set up AWS Budgets alerts and CloudWatch logs and alarms.

**Week 7: Study workflow and scaling**
- Let students flag unresolved questions on a page or annotation and turn them into assigned tasks.
- Add saved shared notes with Tiptap, linked to materials.
- Run two or more realtime instances and confirm cross-instance broadcast through Redis.
- Run a k6 load test (for example, 100 clients across rooms) and record broadcast latency.

**Week 8: Session replay, polish and launch**
- Build a session replay timeline scrubber driven by the revision log.
- Add OpenTelemetry traces and a small metrics dashboard.
- Write a README with the architecture diagram, permission rules, load-test numbers and ADRs.
- Record a 60 to 90 second demo: two browsers, a server kill and recovery, and replay.
- Recruit five study groups for the pilot.

**After week 8:** Run a two-week pilot with about five study groups preparing for an exam. Stretch goals, in order: a confusion heatmap that shows which pages a group struggles with, then grounded AI practice questions generated from the group's unresolved questions, with citations.

### Validation and operating priorities

Run the two-week pilot. Look for contributions from multiple members, completed study sessions, and repeat visits without reminders. Ask what students still do elsewhere and why.

Track these engineering targets and publish them in the README:
- Zero lost or duplicated annotations in the chaos and duplicate-delivery tests.
- Broadcast latency at p50, p95 and p99 under the k6 load test.
- Rejection of nonmember and viewer writes on REST, S3 links and WebSocket.

Set upload and room-size limits. Monitor collaboration usage, storage, downloads and AWS spend against the budget alert. For a backend portfolio, document the permission rules, the database consistency decisions, the reliability tests, and measured performance or pilot results.

### Technical references

- [Next.js documentation](https://nextjs.org/docs/app)
- [Spring Boot documentation](https://docs.spring.io/spring-boot/index.html)
- [Spring Framework WebSocket support](https://docs.spring.io/spring-framework/reference/web/websocket.html)
- [Spring Security OAuth2 Resource Server (JWT)](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html)
- [Spring Cloud AWS](https://awspring.io/)
- [Amazon Cognito documentation](https://docs.aws.amazon.com/cognito/)
- [Amazon S3 presigned URLs](https://docs.aws.amazon.com/AmazonS3/latest/userguide/using-presigned-url.html)
- [Amazon ECS on AWS Fargate](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/AWS_Fargate.html)
- [Application Load Balancer and WebSockets](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/introduction.html)
- [Testcontainers for Java](https://java.testcontainers.org/)
- [k6 WebSocket testing](https://grafana.com/docs/k6/latest/using-k6/protocols/websockets/)
- [WebSocket API documentation](https://developer.mozilla.org/en-US/docs/Web/API/WebSockets_API)
- [PDF.js documentation](https://mozilla.github.io/pdf.js/getting_started/)
- [tldraw PDF editor example](https://tldraw.dev/examples/pdf-editor)
- [tldraw licensing](https://tldraw.dev/community/license)
