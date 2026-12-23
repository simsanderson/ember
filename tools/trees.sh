#!/usr/bin/env bash
# Prints image counts per folder for candidate repos (GitHub git tree API).
for r in "$@"; do
  echo "== $r"
  gh api "repos/$r/git/trees/HEAD?recursive=1" --jq '[.truncated, (.tree|length)]|@tsv' 2>&1 | head -1
  gh api "repos/$r/git/trees/HEAD?recursive=1" --jq '.tree[]|select(.type=="blob")|select(.path|test("\\.(jpe?g|png|webp)$";"i"))|(.path|sub("/[^/]*$";""))' 2>/dev/null | sort | uniq -c | sort -rn | head -12
done
