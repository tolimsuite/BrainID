#!/usr/bin/env bash
# Run the full test suite for all three BrainID SDKs.
set -euo pipefail
cd "$(dirname "$0")"

echo "==> Python SDK"
(cd oapi-sdk-python && python3 -m unittest discover -s tests -v)

echo "==> Java SDK"
(
  cd oapi-sdk-java
  if [ -x ./gradlew ]; then
    ./gradlew test
  else
    gradle test
  fi
)

echo "==> Rust SDK"
(cd oapi-sdk-rust && cargo test --all-features)

echo "All BrainID SDK tests passed."
