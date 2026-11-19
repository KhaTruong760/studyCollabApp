# Study Collab

A real-time collaborative PDF annotation workspace for student study groups.
Next.js frontend, Spring Boot backend, deployed on AWS.

Product and architecture plan: [`docs/adr/Collaborative_Study_App_Plan.md`](docs/adr/Collaborative_Study_App_Plan.md)

## Repository layout

```
studyCollabApp/
├── .github/workflows/     CI/CD pipelines (build, test, deploy to ECR/ECS)
├── docs/
│   ├── adr/               Architecture decision records
│   └── diagrams/          Architecture and sequence diagrams
├── server/                Spring Boot modular monolith (API, realtime, worker profiles)
├── web/                   Next.js frontend (UI only)
├── infra/
│   ├── terraform/         AWS infrastructure as code
│   └── localstack/        Init scripts for local S3/SQS
├── load-tests/            k6 WebSocket and API load tests
└── outputs/               Planning documents
```

Each top-level folder has its own README describing its internal structure.

## Planned local setup (week 1)

- `docker compose up` starts Postgres, Redis and LocalStack.
- `server/` runs with the `api`, `realtime` or `worker` Spring profile.
- `web/` runs with `npm run dev`.
