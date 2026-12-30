#!/usr/bin/env bash
# Idempotent SemVer contract release publisher:
# 1) Verifies every contract manifest SHA-256 digest (and JAR verification unless COE_SKIP_JAR_VERIFY=true).
# 2) If tag or GitHub Release already exists, exits 0 without moving the tag or overwriting the release.
# 3) Otherwise creates annotated tag, pushes it, and publishes the GitHub Release in the SAME workflow run.
set -euo pipefail

ROOT_DIR="${1:-.}"
cd "$ROOT_DIR"

MANIFEST_FILE="contracts/v1.0.0/manifest.json"
if [ ! -f "$MANIFEST_FILE" ]; then
  echo "ERROR: Missing contract manifest: $MANIFEST_FILE" >&2
  exit 1
fi

readarray -t META < <(python3 - "$MANIFEST_FILE" <<'PY'
import hashlib
import json
import pathlib
import sys

manifest_path = pathlib.Path(sys.argv[1])
data = json.loads(manifest_path.read_text(encoding="utf-8"))
tag = data["tag"]
version = data["contractVersion"]
artifacts = data["artifacts"]
if not artifacts:
    raise SystemExit("ERROR: Manifest lists zero artifacts")

for item in artifacts:
    p = pathlib.Path(item["path"])
    if not p.is_file():
        raise SystemExit(f"ERROR: Missing manifest artifact: {p}")
    actual = hashlib.sha256(p.read_bytes()).hexdigest()
    expected = item["sha256"]
    if actual.lower() != expected.lower():
        raise SystemExit(f"ERROR: Digest mismatch for {p}: expected {expected}, got {actual}")

print(tag)
print(version)
for item in artifacts:
    print(item["path"])
PY
)

TAG="${META[0]}"
VERSION="${META[1]}"
ARTIFACTS=("${META[@]:2}")

JAR_FILE="${COE_JAR_FILE:-}"
if [ -z "$JAR_FILE" ]; then
  JAR_FILE="$(ls target/operational-resilience-coe-*.jar 2>/dev/null | grep -v '\.original$' | head -n 1 || true)"
fi
if [ -z "$JAR_FILE" ] || [ ! -f "$JAR_FILE" ]; then
  echo "ERROR: Packaged executable JAR not found." >&2
  exit 1
fi

if [ "${COE_SKIP_JAR_VERIFY:-false}" != "true" ]; then
  java -jar "$JAR_FILE" --cli --verify-manifest .
fi

EXISTING_TAG="$(git ls-remote --tags origin "refs/tags/${TAG}" || true)"
if [ -n "$EXISTING_TAG" ]; then
  echo "Tag ${TAG} already exists on origin; skipping tag creation and release overwrite."
  exit 0
fi

if gh release view "${TAG}" >/dev/null 2>&1; then
  echo "Release ${TAG} already exists; skipping overwrite."
  exit 0
fi

rm -rf dist
mkdir -p dist
for rel in "${ARTIFACTS[@]}"; do
  cp "$rel" dist/
done
cp "$MANIFEST_FILE" dist/
cp "$JAR_FILE" dist/
(cd dist && sha256sum * > SHA256SUMS.txt)

git config user.name "${COE_RELEASE_GIT_NAME:-github-actions[bot]}"
git config user.email "${COE_RELEASE_GIT_EMAIL:-41898282+github-actions[bot]@users.noreply.github.com}"
git tag -a "${TAG}" -m "Operational Resilience CoE contract ${VERSION} (${TAG})"
git push origin "${TAG}"

gh release create "${TAG}" dist/* \
  --title "Operational Resilience CoE ${TAG}" \
  --notes "Published SemVer contract ${TAG}: JSON Schemas, OpenAPI 3.1 spec, contract manifest, executable JAR, and SHA256SUMS." \
  --verify-tag

echo "Published contract release ${TAG} with verified digests."
