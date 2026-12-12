#!/bin/sh
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
BUILD_DIR="$SCRIPT_DIR/.build"

mkdir -p "$BUILD_DIR"
javac -d "$BUILD_DIR" \
  "$SCRIPT_DIR/ChronoClash/current/ChronoClash.java" \
  "$SCRIPT_DIR/ChronoClash/current/AccountClient.java" \
  "$SCRIPT_DIR/ChronoClash/current/AccountServer.java"

cd "$SCRIPT_DIR"
exec java -cp "$BUILD_DIR" ChronoClash.current.ChronoClash "$@"
