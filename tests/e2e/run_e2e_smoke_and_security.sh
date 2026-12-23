#!/usr/bin/env bash
set -euo pipefail

# End-to-End Smoke & Security Verification Script (OLV-2: R01 - R06)
# Usage: bash tests/e2e/run_e2e_smoke_and_security.sh [http://localhost:8080]

BASE_URL="${1:-http://localhost:8080}"
RUN_ID="$(date +%s)"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT

echo "=== OLV-2 End-to-End Verification against ${BASE_URL} (run=${RUN_ID}) ==="

# 0. Gateway Health
curl -fsS "${BASE_URL}/actuator/health" | grep -q '"UP"'
echo "[OK] Gateway health is UP"

# R01: Unauthenticated request rejected with 401
UNAUTH_CODE=$(curl -sS -o /dev/null -w "%{http_code}" "${BASE_URL}/api/alerts")
[[ "$UNAUTH_CODE" == "401" ]] || { echo "[FAIL] Expected 401 unauthenticated, got ${UNAUTH_CODE}"; exit 1; }
echo "[OK] R01: Unauthenticated access blocked (401)"

# R01: Admin login & provision Agronomist
ADMIN_TOKEN=$(curl -fsS -X POST "${BASE_URL}/api/auth/login" \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@olive-platform.ma","password":"Admin@2026!"}' \
  | python3 -c "import sys,json; print(json.load(sys.stdin)['accessToken'])")

AGRO_EMAIL="agro.${RUN_ID}@olive-platform.ma"
curl -fsS -X POST "${BASE_URL}/api/auth/admin/users" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer ${ADMIN_TOKEN}" \
  -d "{\"fullName\":\"Dr. E2E Agronome\",\"email\":\"${AGRO_EMAIL}\",\"password\":\"AgroPass2026!\",\"role\":\"ROLE_AGRONOMIST\"}" >/dev/null

AGRO_TOKEN=$(curl -fsS -X POST "${BASE_URL}/api/auth/login" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"${AGRO_EMAIL}\",\"password\":\"AgroPass2026!\"}" \
  | python3 -c "import sys,json; print(json.load(sys.stdin)['accessToken'])")

# Register Farmer A & Farmer B
FARMER_A_EMAIL="farmerA.${RUN_ID}@olive-platform.ma"
FARMER_B_EMAIL="farmerB.${RUN_ID}@olive-platform.ma"

FARMER_A_TOKEN=$(curl -fsS -X POST "${BASE_URL}/api/auth/register" \
  -H "Content-Type: application/json" \
  -d "{\"fullName\":\"Agriculteur A\",\"email\":\"${FARMER_A_EMAIL}\",\"password\":\"FarmerPass2026!\"}" \
  | python3 -c "import sys,json; print(json.load(sys.stdin)['accessToken'])")

FARMER_B_TOKEN=$(curl -fsS -X POST "${BASE_URL}/api/auth/register" \
  -H "Content-Type: application/json" \
  -d "{\"fullName\":\"Agriculteur B\",\"email\":\"${FARMER_B_EMAIL}\",\"password\":\"FarmerPass2026!\"}" \
  | python3 -c "import sys,json; print(json.load(sys.stdin)['accessToken'])")

# R01: Farmer cannot access Admin or Agronomist endpoints (403)
ADMIN_FORBID=$(curl -sS -o /dev/null -w "%{http_code}" -H "Authorization: Bearer ${FARMER_A_TOKEN}" "${BASE_URL}/api/auth/admin/users")
AGRO_FORBID=$(curl -sS -o /dev/null -w "%{http_code}" -H "Authorization: Bearer ${FARMER_A_TOKEN}" "${BASE_URL}/api/agronomist-reviews/queue")
[[ "$ADMIN_FORBID" == "403" && "$AGRO_FORBID" == "403" ]] || { echo "[FAIL] Expected 403 RBAC, got admin=${ADMIN_FORBID}, agro=${AGRO_FORBID}"; exit 1; }
echo "[OK] R01: RBAC roles enforced (403 for farmer on admin & agronomist routes)"

# Farmer A creates parcel; Farmer B cannot view it
PARCEL_ID=$(curl -fsS -X POST "${BASE_URL}/api/parcels" \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer ${FARMER_A_TOKEN}" \
  -d '{"name":"Parcelle E2E","region":"Marrakech","oliveVariety":"Picholine","areaHectares":2.5}' \
  | python3 -c "import sys,json; print(json.load(sys.stdin)['id'])")

PARCEL_FORBID=$(curl -sS -o /dev/null -w "%{http_code}" -H "Authorization: Bearer ${FARMER_B_TOKEN}" "${BASE_URL}/api/parcels/${PARCEL_ID}")
[[ "$PARCEL_FORBID" == "403" ]] || { echo "[FAIL] Expected 403 cross-farmer parcel isolation, got ${PARCEL_FORBID}"; exit 1; }
echo "[OK] R01/RG04: Cross-farmer parcel isolation verified (403)"

# R02: Upload invalid/spoofed image -> marked INVALID_IMAGE
echo "not a valid png" > "${TMP_DIR}/fake.png"
INVALID_STATUS=$(curl -fsS -X POST "${BASE_URL}/api/plant-images" \
  -H "Authorization: Bearer ${FARMER_A_TOKEN}" \
  -F "parcelId=${PARCEL_ID}" \
  -F "organType=LEAF" \
  -F "file=@${TMP_DIR}/fake.png;type=image/png" \
  | python3 -c "import sys,json; print(json.load(sys.stdin)['qualityStatus'])")
[[ "$INVALID_STATUS" == "INVALID_IMAGE" ]] || { echo "[FAIL] Expected INVALID_IMAGE, got ${INVALID_STATUS}"; exit 1; }
echo "[OK] R02/RG01: Invalid spoofed image rejected as INVALID_IMAGE"

# R03: Generate sharp 320x320 PNG and upload -> VALID -> MinIO -> RabbitMQ -> gRPC AI Worker
python3 - <<PY
import struct, zlib
w, h = 320, 320
rows = []
for y in range(h):
    row = bytearray([0])
    for x in range(w):
        if ((x // 8) + (y // 8)) % 2 == 0:
            row.extend((65, 145, 60))
        else:
            row.extend((190, 205, 105))
    rows.append(bytes(row))
def chunk(tag, data):
    return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xffffffff)
png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(b"".join(rows))) + chunk(b"IEND", b"")
open("${TMP_DIR}/olive_leaf.png", "wb").write(png)
PY

UPLOAD_JSON=$(curl -fsS -X POST "${BASE_URL}/api/plant-images" \
  -H "Authorization: Bearer ${FARMER_A_TOKEN}" \
  -F "parcelId=${PARCEL_ID}" \
  -F "organType=LEAF" \
  -F "file=@${TMP_DIR}/olive_leaf.png;type=image/png")

IMAGE_ID=$(echo "$UPLOAD_JSON" | python3 -c "import sys,json; d=json.load(sys.stdin); assert d['qualityStatus']=='VALID', d; print(d['id'])")
echo "[OK] R03: Valid sharp PNG accepted and stored in MinIO (imageId=${IMAGE_ID})"

# Wait for image.uploaded RabbitMQ consumer then request diagnosis (202 Accepted)
DIAG_ID=""
for _ in $(seq 1 15); do
  RESP_FILE="${TMP_DIR}/diag_req.json"
  HTTP_CODE=$(curl -sS -o "${RESP_FILE}" -w "%{http_code}" -X POST "${BASE_URL}/api/disease-diagnoses" \
    -H "Content-Type: application/json" \
    -H "Authorization: Bearer ${FARMER_A_TOKEN}" \
    -H "Idempotency-Key: e2e-${RUN_ID}" \
    -d "{\"imageId\":\"${IMAGE_ID}\"}")
  if [[ "$HTTP_CODE" == "202" || "$HTTP_CODE" == "200" ]]; then
    DIAG_ID=$(python3 -c "import sys,json; print(json.load(open('${RESP_FILE}'))['id'])")
    break
  fi
  sleep 1
done
[[ -n "$DIAG_ID" ]] || { echo "[FAIL] Failed to create diagnosis after waiting for image.uploaded (last HTTP=${HTTP_CODE})"; cat "${TMP_DIR}/diag_req.json" || true; exit 1; }

# Poll diagnosis until AI worker finishes via gRPC
DIAG_STATUS="PENDING"
MODEL_VER=""
for _ in $(seq 1 20); do
  sleep 1
  DIAG_JSON=$(curl -fsS -H "Authorization: Bearer ${FARMER_A_TOKEN}" "${BASE_URL}/api/disease-diagnoses/${DIAG_ID}")
  DIAG_STATUS=$(echo "$DIAG_JSON" | python3 -c "import sys,json; print(json.load(sys.stdin)['status'])")
  MODEL_VER=$(echo "$DIAG_JSON" | python3 -c "import sys,json; print(json.load(sys.stdin).get('modelVersion') or '')")
  if [[ "$DIAG_STATUS" == "COMPLETED" || "$DIAG_STATUS" == "ABSTAINED" ]]; then
    break
  fi
done
[[ "$DIAG_STATUS" == "COMPLETED" || "$DIAG_STATUS" == "ABSTAINED" ]] || { echo "[FAIL] Diagnosis did not complete: ${DIAG_STATUS}"; exit 1; }
[[ -n "$MODEL_VER" ]] || { echo "[FAIL] Missing modelVersion on diagnosis"; exit 1; }
echo "[OK] R03: AI diagnosis finished via RabbitMQ + gRPC (status=${DIAG_STATUS}, model=${MODEL_VER})"

# RG03: Before human validation, farmer has 0 alerts
ALERTS_BEFORE=$(curl -fsS -H "Authorization: Bearer ${FARMER_A_TOKEN}" "${BASE_URL}/api/alerts" | python3 -c "import sys,json; print(len(json.load(sys.stdin)))")
[[ "$ALERTS_BEFORE" == "0" ]] || { echo "[FAIL] RG03 violated! Alert existed before agronomist confirmation"; exit 1; }
echo "[OK] RG03: Zero alerts exist prior to human agronomist confirmation"

# R05: Wait for review queue propagation, then agronomist validates & corrects diagnosis
REVIEW_OK="0"
for _ in $(seq 1 15); do
  REVIEW_CODE=$(curl -sS -o /dev/null -w "%{http_code}" -X POST "${BASE_URL}/api/agronomist-reviews/${DIAG_ID}/decision" \
    -H "Content-Type: application/json" \
    -H "Authorization: Bearer ${AGRO_TOKEN}" \
    -d '{"decision":"CORRECTED","correctedDisease":"anthracnose","severityLevel":"HIGH","affectedAreaPct":45.0,"comment":"E2E confirmed"}')
  if [[ "$REVIEW_CODE" == "200" || "$REVIEW_CODE" == "201" ]]; then
    REVIEW_OK="1"
    break
  fi
  sleep 1
done
[[ "$REVIEW_OK" == "1" ]] || { echo "[FAIL] Agronomist review decision failed (last HTTP=${REVIEW_CODE})"; exit 1; }
echo "[OK] R05: Agronomist decision recorded (CORRECTED -> anthracnose)"

# Poll async RabbitMQ fanout (review.confirmed + review.corrected -> alert.created -> notification)
FINAL_STATUS=""
DATASET_COUNT="0"
ALERTS_AFTER="0"
NOTIFS_AFTER="0"
for _ in $(seq 1 15); do
  sleep 1
  FINAL_STATUS=$(curl -fsS -H "Authorization: Bearer ${FARMER_A_TOKEN}" "${BASE_URL}/api/disease-diagnoses/${DIAG_ID}" \
    | python3 -c "import sys,json; print(json.load(sys.stdin)['status'])")
  DATASET_COUNT=$(curl -fsS -H "Authorization: Bearer ${AGRO_TOKEN}" "${BASE_URL}/api/dataset/samples?label=anthracnose" \
    | python3 -c "import sys,json; print(len(json.load(sys.stdin)))")
  ALERTS_AFTER=$(curl -fsS -H "Authorization: Bearer ${FARMER_A_TOKEN}" "${BASE_URL}/api/alerts" \
    | python3 -c "import sys,json; print(len(json.load(sys.stdin)))")
  NOTIFS_AFTER=$(curl -fsS -H "Authorization: Bearer ${FARMER_A_TOKEN}" "${BASE_URL}/api/notifications" \
    | python3 -c "import sys,json; print(len(json.load(sys.stdin)))")
  if [[ "$FINAL_STATUS" == "CONFIRMED" && "$DATASET_COUNT" -ge 1 && "$ALERTS_AFTER" == "1" && "$NOTIFS_AFTER" -ge 1 ]]; then
    break
  fi
done

[[ "$FINAL_STATUS" == "CONFIRMED" ]] || { echo "[FAIL] Expected diagnosis CONFIRMED, got ${FINAL_STATUS}"; exit 1; }
[[ "$DATASET_COUNT" -ge 1 ]] || { echo "[FAIL] Expected curated annotation in dataset-service"; exit 1; }
[[ "$ALERTS_AFTER" == "1" ]] || { echo "[FAIL] Expected 1 alert after confirmation, got ${ALERTS_AFTER}"; exit 1; }
[[ "$NOTIFS_AFTER" -ge 1 ]] || { echo "[FAIL] Expected >= 1 notification, got ${NOTIFS_AFTER}"; exit 1; }

echo "[OK] R05/R06: Diagnosis CONFIRMED, dataset annotation saved, 1 alert created, ${NOTIFS_AFTER} notifications delivered!"
echo "=== ALL E2E & SECURITY CHECKS PASSED ==="
