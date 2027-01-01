#!/usr/bin/env bash
set -euo pipefail

# Local image rollback for the existing SmartOlive Compose project.
# Each service branch tags its current image as :previous before building :latest.
# This intentionally never runs `docker compose down`, so databases and brokers stay up.

ACTION="${1:-}"
MARKER_DIR="${2:-}"
SERVICES=(
  discovery-service api-gateway auth-service plant-image-service
  disease-diagnosis-service agronomist-review-service plant-health-alert-service
  notification-service dataset-service disease-inference-worker web-frontend
)

case "$ACTION" in
  rollback)
    RESTORE_SERVICES=()
    if [[ -z "$MARKER_DIR" || ! -d "$MARKER_DIR" ]]; then
      echo "[ROLLBACK] Missing deployment marker directory."
      exit 1
    fi
    for marker in "$MARKER_DIR"/*; do
      [[ -f "$marker" ]] || continue
      service="${marker##*/}"
      if [[ ! " ${SERVICES[*]} " == *" ${service} "* ]]; then
        echo "[ROLLBACK] Ignoring unknown service marker: ${service}"
        continue
      fi
      image="app-${service}:previous"
      if docker image inspect "$image" >/dev/null 2>&1; then
        docker tag "$image" "app-${service}:latest"
        RESTORE_SERVICES+=("$service")
      else
        echo "[ROLLBACK] No saved previous image for ${service}; leaving it unchanged."
      fi
    done

    if [[ ${#RESTORE_SERVICES[@]} -eq 0 ]]; then
      echo "[ROLLBACK] No previous service images are available."
      exit 1
    fi

    echo "[ROLLBACK] Restoring local services in Compose project smartolive."
    docker compose -p smartolive up -d --no-build --no-deps "${RESTORE_SERVICES[@]}"
    echo "[ROLLBACK] Complete. Infrastructure containers were left running."
    ;;

  *)
    echo "Usage: $0 rollback <deployment-marker-directory>"
    exit 2
    ;;
esac
