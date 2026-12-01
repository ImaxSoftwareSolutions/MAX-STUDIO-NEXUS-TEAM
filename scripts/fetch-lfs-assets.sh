#!/usr/bin/env bash
# The big asset files (android.jar.zip, dexs.zip, libs.zip, ...) are not committed. scripts/lfs-manifest.txt lists
# "path sha256 size" for each. Some asset files (android.jar.zip, dexs.zip, libs.zip, ...) are stored as Git LFS pointer files.
# This script replaces every pointer file in app/src/main with the real file, downloading it by
# its sha256 from the public LFS storage, and verifies the checksum. Run it before building.
set -uo pipefail

REPOS=(
  "Sketchware-Pro/sketchware-pro"
  "Sketchware-Pro/Sketchware-Pro"
  "ImaxSoftwareSolutions/Sketchware-Pro"
)
failed=0
count=0

while read -r f oid size; do
  [ -n "$f" ] && [ -n "$oid" ] && [ -n "$size" ] || continue
  [ -f "$f" ] && [ "$(sha256sum "$f" | cut -d' ' -f1)" = "$oid" ] && continue
  mkdir -p "$(dirname "$f")"
  echo ">> $f (size $size)"
  ok=0
  for repo in "${REPOS[@]}"; do
    resp=$(curl -sf -X POST \
      -H "Accept: application/vnd.git-lfs+json" -H "Content-Type: application/vnd.git-lfs+json" \
      -d "{\"operation\":\"download\",\"transfers\":[\"basic\"],\"objects\":[{\"oid\":\"$oid\",\"size\":$size}]}" \
      "https://github.com/$repo.git/info/lfs/objects/batch") || continue
    href=$(echo "$resp" | jq -r '.objects[0].actions.download.href // empty')
    [ -n "$href" ] || continue
    hdrs=()
    while IFS= read -r h; do [ -n "$h" ] && hdrs+=(-H "$h"); done < <(echo "$resp" | jq -r '.objects[0].actions.download.header // {} | to_entries[] | "\(.key): \(.value)"')
    if curl -sfL "${hdrs[@]}" -o "$f.tmp" "$href" && [ "$(sha256sum "$f.tmp" | cut -d' ' -f1)" = "$oid" ]; then
      mv "$f.tmp" "$f"; echo "   ok from $repo"; ok=1; count=$((count+1)); break
    fi
    rm -f "$f.tmp"
  done
  if [ $ok -eq 0 ]; then echo "   FAILED to fetch $f"; failed=1; fi
done < scripts/lfs-manifest.txt

echo "Replaced $count pointer file(s)."
exit $failed
