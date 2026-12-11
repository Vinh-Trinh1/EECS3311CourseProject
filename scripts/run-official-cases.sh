#!/usr/bin/env bash
# Runs N official KUMA Cases (one per docker run) from the repository root.
# Usage: scripts/run-official-cases.sh [count]   (default 10)
# Needs: image java-agent-eval:course built, OPENAI_API_KEY exported.
set -euo pipefail
count="${1:-10}"
case "$count" in
  ''|*[!0-9]*) echo "Case count must be an integer from 1 to 10." >&2; exit 2 ;;
esac
if [ "$count" -lt 1 ] || [ "$count" -gt 10 ]; then
  echo "Case count must be between 1 and 10." >&2
  exit 2
fi
: "${OPENAI_API_KEY:?Export OPENAI_API_KEY first (real model, not the offline fallback)}"
had_kuma_key="${KUMA_API_KEY+x}"
original_kuma_key="${KUMA_API_KEY-}"
restore_kuma_key() {
  if [ -n "$had_kuma_key" ]; then
    export KUMA_API_KEY="$original_kuma_key"
  else
    unset KUMA_API_KEY
  fi
}
trap restore_kuma_key EXIT
if [ -z "${KUMA_API_KEY:-}" ]; then
  read -rsp 'KUMA API key: ' KUMA_API_KEY; echo; export KUMA_API_KEY
fi
export EVAL_REQUIRE_OPENAI=1 KUMA_MAX_STEPS="${KUMA_MAX_STEPS:-3}"
mkdir -p results
before="$(find results -maxdepth 1 -type f -name 'run_*.json' ! -name '*-case.json' | wc -l)"
for i in $(seq 1 "$count"); do
  echo "=== Case $i of $count ==="
  docker run --rm -e KUMA_API_KEY -e OPENAI_API_KEY -e EVAL_REQUIRE_OPENAI -e KUMA_MAX_STEPS \
    --mount "type=bind,source=$PWD/results,target=/results" java-agent-eval:course \
    | tee "results/console-case-$i.txt"
done
after="$(find results -maxdepth 1 -type f -name 'run_*.json' ! -name '*-case.json' | wc -l)"
completed="$((after - before))"
echo "Reports created by this batch: $completed"
if [ "$completed" -ne "$count" ]; then
  echo "Expected $count reports; inspect the run outputs." >&2
  exit 1
fi
