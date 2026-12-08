#!/usr/bin/env bash
# Runs the local checks of README.md, as CI does.
#
# Usage:
#   scripts/check.sh [--format]   --format runs the formatter first
#
# Before each commit: scripts/check.sh --format
# Every commit of a branch, for example after a rebase: git rebase --exec 'scripts/check.sh' origin/main
set -euo pipefail

cd "$(git rev-parse --show-toplevel)"

run() {
  echo "==> $*"
  "$@"
}

if [[ ${1:-} == --format ]]; then
  run ./gradlew spotlessApply
fi

for test in scripts/*-test.sh; do
  run "$test"
done
run scripts/check-secrets.sh
# Gradle reuses the results of a commit already checked (build cache), so checking it again is fast.
run ./gradlew checkAll
