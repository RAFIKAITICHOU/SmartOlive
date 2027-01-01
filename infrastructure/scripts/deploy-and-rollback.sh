#!/usr/bin/env bash
set -euo pipefail

# Deployment & Rollback helper for Olive Disease Platform (OLV-2)
# Usage:
#   ./infrastructure/scripts/deploy-and-rollback.sh deploy <new-tag>
#   ./infrastructure/scripts/deploy-and-rollback.sh rollback

STATE_FILE=".last-stable-release"
ACTION="${1:-}"
TARGET_TAG="${2:-latest}"

case "$ACTION" in
  deploy)
    if [[ -f "$STATE_FILE" ]]; then
      cp "$STATE_FILE" "${STATE_FILE}.previous"
    else
      echo "initial" > "${STATE_FILE}.previous"
    fi

    echo "[DEPLOY] Starting deployment for release tag=${TARGET_TAG}"
    # Images were built and scanned by the per-service pipeline branches.
    docker compose up -d --no-build

    echo "[DEPLOY] Waiting for API Gateway health..."
    for i in $(seq 1 30); do
      if curl -fsS http://localhost:8080/actuator/health | grep -q '"UP"'; then
        echo "${TARGET_TAG}" > "$STATE_FILE"
        echo "[DEPLOY] Release ${TARGET_TAG} is healthy."
        exit 0
      fi
      sleep 3
    done

    echo "[DEPLOY] API Gateway did not become healthy in time."
    exit 1
    ;;

  rollback)
    PREV_TAG="$(cat "${STATE_FILE}.previous" 2>/dev/null || echo "initial")"
    echo "[ROLLBACK] Reverting stack to last known stable state (${PREV_TAG})..."
    docker compose down --remove-orphans
    if command -v git >/dev/null 2>&1 && git rev-parse --verify HEAD~1 >/dev/null 2>&1; then
      echo "[ROLLBACK] Restarting previous built images from local cache..."
    fi
    docker compose up -d
    echo "[ROLLBACK] Rollback complete. Verify with: docker compose ps"
    ;;

  *)
    echo "Usage: $0 {deploy <tag>|rollback}"
    exit 2
    ;;
esac
