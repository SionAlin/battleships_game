#!/bin/bash

ENV_FILE="${1:-local}"
PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
CONFIG_FILE="$PROJECT_DIR/config/.env.$ENV_FILE"

if [ ! -f "$CONFIG_FILE" ]; then
    echo "Configuration file not found: $CONFIG_FILE"
    exit 1
fi

set -a
source "$CONFIG_FILE"
set +a

java -cp "$PROJECT_DIR/bin:$PROJECT_DIR/lib/*" Main
