#!/usr/bin/bash
set -euo pipefail

: "${HARBOR_URL:?HARBOR_URL is required}"
: "${HARBOR_PROJECT:?HARBOR_PROJECT is required}"
IMAGE_NAME="position-ingestion"
IMAGE_TAG=${GITHUB_SHA:0:10}

podman build \
  --platform linux/amd64 \
  -t "$HARBOR_URL/$HARBOR_PROJECT/$IMAGE_NAME:$IMAGE_TAG" \
  -t "$HARBOR_URL/$HARBOR_PROJECT/$IMAGE_NAME:latest" \
  -f Containerfile \
  ../..

podman push "$HARBOR_URL/$HARBOR_PROJECT/$IMAGE_NAME:$IMAGE_TAG"
podman push "$HARBOR_URL/$HARBOR_PROJECT/$IMAGE_NAME:latest"
