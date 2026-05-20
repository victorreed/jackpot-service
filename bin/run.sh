#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT_DIR"

if ! command -v docker >/dev/null 2>&1; then
  echo "Docker is not installed or not on PATH."
  echo "Starting no-Docker local mode with mock Kafka instead."
  exec "$ROOT_DIR/bin/run-local.sh"
fi

docker compose up --build
