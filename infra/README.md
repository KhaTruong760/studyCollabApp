# infra

## terraform/

```
terraform/
├── envs/
│   └── dev/           Root module for the dev environment (wires modules together, backend config)
└── modules/
    ├── network/       VPC, public subnets, security groups (no NAT Gateway)
    ├── database/      RDS PostgreSQL
    ├── cache/         ElastiCache Redis/Valkey
    ├── storage/       S3 bucket for PDFs and thumbnails, CORS for presigned uploads
    ├── queue/         SQS queues and dead-letter queues
    ├── auth/          Cognito user pool and app client
    ├── ecs/           ECR repositories, ECS cluster, api/realtime/worker services
    ├── alb/           Application Load Balancer, /api/* and /ws routing, TLS
    └── frontend/      Amplify Hosting for the Next.js app
```

## localstack/

Init scripts that create the S3 bucket and SQS queues when LocalStack starts in Docker Compose.
