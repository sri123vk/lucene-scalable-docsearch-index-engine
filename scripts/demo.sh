#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"
PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DOC_PATH="$PROJECT_ROOT/sample-docs/compliance"

echo "Generating compliance corpus"
python3 "$PROJECT_ROOT/scripts/generate_compliance_docs.py"

echo
echo "Submitting partitioned batch indexing job"
curl -s -X POST "$BASE_URL/api/index/local-partitioned?path=$DOC_PATH&partitions=8"

echo
echo
echo "Waiting for workers"
sleep 2

echo
echo "Indexing jobs"
curl -s "$BASE_URL/api/index/jobs"

echo
echo
echo "Shard statistics"
curl -s "$BASE_URL/api/stats/index"

echo
echo
echo "Metadata summary"
curl -s "$BASE_URL/api/metadata/summary"

echo
echo
echo "Search results"
curl -s "$BASE_URL/api/search?q=policy%20requirement&limit=3"

echo
