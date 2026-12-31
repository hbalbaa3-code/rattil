#!/usr/bin/env bash
# The next build's number, as "number=N": one above the highest build-N tag, never under 225.
# Needs GH_TOKEN and GITHUB_REPOSITORY. No tags read is an error, never a low number.
set -euo pipefail
last=$(gh api --paginate "repos/$GITHUB_REPOSITORY/git/matching-refs/tags/build-" --jq '.[].ref' \
  | sed -n 's#^refs/tags/build-\([0-9][0-9]*\)$#\1#p' | sort -n | tail -1)
[ -n "$last" ] || { echo "::error::no build-N tag could be read" >&2; exit 1; }
n=$((last + 1))
[ "$n" -ge 225 ] || n=225
echo "number=$n"
