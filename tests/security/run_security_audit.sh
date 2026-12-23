#!/usr/bin/env bash
set -euo pipefail

# Security Verification Script (Sprint 4 — ENF01, ENF02, ENF03)
# Runs:
#   1. Git secret-leak hygiene check (.env not tracked, no private keys)
#   2. Trivy filesystem & container vulnerability scan (if Trivy is installed)

CI_MODE="${1:-}"
echo "=== OLV-2 Security Audit ==="

# 1. Verify no .env or private keys are tracked in Git
if git ls-files | grep -E '(^\.env$|\.pem$|\.key$|\.p12$|\.jks$)' >/dev/null 2>&1; then
  echo "[FAIL] Sensitive secret/key file is tracked in Git!"
  exit 1
fi
echo "[OK] No .env or private key files tracked in Git"

# 2. Verify all Spring Boot Dockerfiles run as non-root user
for df in backend/*/Dockerfile ai-worker/Dockerfile; do
  if ! grep -q '^USER ' "$df"; then
    echo "[FAIL] Dockerfile missing non-root USER directive: $df"
    exit 1
  fi
done
echo "[OK] All 10 Dockerfiles run as non-root users"

# 3. Trivy vulnerability scan (when trivy binary is installed)
if command -v trivy >/dev/null 2>&1; then
  echo "[INFO] Running Trivy filesystem scan (CRITICAL,HIGH)..."
  trivy fs --severity CRITICAL,HIGH --exit-code 1 --scanners vuln,secret,misconfig .
else
  echo "[WARN] Trivy is not installed locally; run in CI or via: docker run --rm -v \"\$PWD:/src\" aquasec/trivy fs /src"
fi

echo "=== Security Audit Complete ==="
