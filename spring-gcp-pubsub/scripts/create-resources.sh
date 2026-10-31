#!/usr/bin/env bash
set -euo pipefail
project="${GCP_PROJECT_ID:-pubsub-local}"
topic="${PUBSUB_TOPIC:-demo-topic}"
subscription="${PUBSUB_SUBSCRIPTION:-demo-subscription}"
if [[ -n "${PUBSUB_EMULATOR_HOST:-}" ]]; then
  base="http://${PUBSUB_EMULATOR_HOST}/v1/projects/${project}"
  curl --fail-with-body -sS -X PUT "${base}/topics/${topic}" -H 'Content-Type: application/json' -d '{}'
  printf '\n'
  curl --fail-with-body -sS -X PUT "${base}/subscriptions/${subscription}" -H 'Content-Type: application/json' -d "{\"topic\":\"projects/${project}/topics/${topic}\"}"
  printf '\n'
else
  : "${GCP_PROJECT_ID:?Defina GCP_PROJECT_ID para usar a GCP}"
  gcloud pubsub topics create "$topic" --project="$project"
  gcloud pubsub subscriptions create "$subscription" --topic="$topic" --project="$project"
fi
