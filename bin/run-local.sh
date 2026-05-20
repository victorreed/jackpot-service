#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT_DIR"

mvn spring-boot:run -Dspring-boot.run.profiles=mock-kafka
