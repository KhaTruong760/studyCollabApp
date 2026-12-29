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

## Setting up Cognito (sign-up and sign-in)

Accounts use an Amazon Cognito user pool. Until Terraform creates it (week 6), make one by hand in the AWS console:

1. **User pool**: sign-in with **email**, self-registration on, email verification on, required attribute `name` (the display name).
   Password policy: at least 8 characters.
2. **App client**: a public client with **no client secret**, with the `ALLOW_USER_PASSWORD_AUTH` and `ALLOW_REFRESH_TOKEN_AUTH` flows enabled.
3. Copy `.env.example` to `.env` (for Docker Compose) and `web/.env.example` to `web/.env.local` (for `npm run dev`), and fill in the pool ID and client ID.

How it fits together:

- The browser calls Cognito directly to sign up, confirm the email code and sign in (`web/src/lib/auth/cognito.ts`), then keeps the tokens in localStorage (`web/src/lib/auth/session.ts`).
- Every API call sends the access token as `Authorization: Bearer ...` (`web/src/lib/api/client.ts`).
- The Spring API checks the token's signature against Cognito's public keys, plus its issuer, expiry, `token_use` and `client_id` (`server/src/main/java/com/studycollab/common/security/`).
- The WebSocket handshake checks the same access token, sent as a subprotocol because browsers can't add headers to a WebSocket (`server/src/main/java/com/studycollab/realtime/WebSocketTokenResolver.java`).
- `GET /api/me` returns the signed-in user's ID. Without a valid token, every endpoint except `/actuator/health` answers 401.
