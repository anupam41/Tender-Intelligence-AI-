#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
src=app/src/main/java/com/tenderintelligence/ai
javac -d "$classes" "$src/EquipmentKeywords.java" "$src/DocumentIdentity.java" tests/*Test.java
java -cp "$classes" com.tenderintelligence.ai.EquipmentCatalogueTest
java -cp "$classes" com.tenderintelligence.ai.DocumentIdentityTest
node --test tests/gem-scan.test.js
