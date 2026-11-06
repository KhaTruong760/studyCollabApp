# server

Spring Boot 3 (Java 21) modular monolith. One codebase and one build; the Spring profile decides which role a process runs:

| Profile | Role |
| --- | --- |
| `api` | REST API: rooms, invites, materials, questions, tasks, notes |
| `realtime` | WebSocket endpoint: annotation ops, presence, revisions, catch-up |
| `worker` | SQS consumers: PDF processing, invite emails, log compaction |

## Package layout

Packages are organized by feature module. Modules talk to each other through their public service classes, never through another module's repositories.

```
src/main/java/com/studycollab/
├── common/
│   ├── config/        Shared Spring configuration, profiles, AWS clients
│   ├── security/      JWT resource server config, current-user resolution, role checks
│   ├── error/         Error model and global exception handling
│   └── web/           Shared web concerns (pagination, request IDs, rate limiting)
├── identity/          Profiles linked to Cognito user IDs
├── rooms/             Study rooms, memberships, roles, expiring invites
├── materials/         Materials, document versions, presigned uploads, finalize step
├── annotations/       Annotations, annotation changes, revision assignment, snapshots
├── realtime/          WebSocket handler, message protocol, sessions, presence, Redis fan-out
├── outbox/            Outbox events and the publisher that sends committed events to Redis
├── questions/         Unresolved questions linked to pages and annotations
├── tasks/             Tasks assigned to room members, linked to questions
├── notes/             Shared notes linked to materials
└── worker/            SQS listeners, PDFBox processing, email jobs

src/main/resources/
└── db/migration/      Flyway migrations (V1__init.sql, ...)

src/test/java/com/studycollab/
└── integration/       Testcontainers tests against real Postgres and Redis
```

Inside a module, use sub-packages only when it grows: `api` (controllers, DTOs), `domain` (entities, services) and `infra` (repositories, adapters).
