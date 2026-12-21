#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/../.." && pwd)"
OUT_DIR="${ROOT_DIR}/ai-worker/app/generated"

PYTHON_BIN="${PYTHON_BIN:-python3}"

mkdir -p "${OUT_DIR}"
"${PYTHON_BIN}" -m grpc_tools.protoc \
  -I"${ROOT_DIR}/proto" \
  --python_out="${OUT_DIR}" \
  --grpc_python_out="${OUT_DIR}" \
  "${ROOT_DIR}/proto/disease_inference.proto"

"${PYTHON_BIN}" -c "
from pathlib import Path
p = Path('${OUT_DIR}/disease_inference_pb2_grpc.py')
txt = p.read_text(encoding='utf-8')
txt = txt.replace('import disease_inference_pb2 as', 'from app.generated import disease_inference_pb2 as')
p.write_text(txt, encoding='utf-8')
"
echo "Generated Python gRPC stubs in ${OUT_DIR}"
