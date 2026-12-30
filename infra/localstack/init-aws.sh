#!/bin/bash
# Creates the local S3 bucket and SQS queues. LocalStack runs this once it is ready (see docker-compose.yml).
# Every command is safe to re-run: creating a bucket or queue that already exists is a no-op.
set -euo pipefail

BUCKET=study-collab-materials
# One queue per job type, so a flood of one kind of job can't delay the others.
QUEUES=(document-processing invite-emails log-compaction)
# A message that fails this many times moves to the queue's dead-letter queue instead of retrying forever.
MAX_RECEIVES=3

awslocal s3 mb "s3://${BUCKET}" 2>/dev/null || true

# Lets the web app upload to and read from the bucket straight from the browser (CORS).
awslocal s3api put-bucket-cors --bucket "${BUCKET}" --cors-configuration '{
  "CORSRules": [{
    "AllowedOrigins": ["http://localhost:3000"],
    "AllowedMethods": ["GET", "PUT"],
    "AllowedHeaders": ["*"]
  }]
}'

for queue in "${QUEUES[@]}"; do
  dlq_url=$(awslocal sqs create-queue --queue-name "${queue}-dlq" --query QueueUrl --output text)
  dlq_arn=$(awslocal sqs get-queue-attributes --queue-url "${dlq_url}" \
    --attribute-names QueueArn --query Attributes.QueueArn --output text)

  awslocal sqs create-queue --queue-name "${queue}" --attributes "{
    \"RedrivePolicy\": \"{\\\"deadLetterTargetArn\\\":\\\"${dlq_arn}\\\",\\\"maxReceiveCount\\\":\\\"${MAX_RECEIVES}\\\"}\"
  }" >/dev/null
done

echo "LocalStack ready: bucket ${BUCKET}, queues ${QUEUES[*]} (each with a -dlq)"
