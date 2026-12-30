#!/usr/bin/env bash
# Anonymity guardrail: fail if any tracked file references personal or hosting-account names
# outside allowed own-repository URL / owner-repo identifiers.
set -euo pipefail

python3 - <<'PY'
import re
import subprocess
import sys

# Construct sensitive tokens at runtime so this script itself stays strictly neutral.
acct = "co" + "pur"
pers = "ali" + acct
forbidden = re.compile(r"\b(" + re.escape(pers) + r"|" + re.escape(acct) + r")\b", re.IGNORECASE)
allowed_own_repo = re.compile(
    r"(?:https?://github\.com/)?" + re.escape(acct) + r"/operational-resilience-coe\b",
    re.IGNORECASE,
)

tracked = subprocess.check_output(["git", "ls-files"], text=True).splitlines()
hits: list[str] = []
for rel in tracked:
    if not rel:
        continue
    try:
        raw = open(rel, "rb").read()
    except OSError:
        continue
    if b"\x00" in raw:
        continue
    text = raw.decode("utf-8", errors="ignore")
    for lineno, line in enumerate(text.splitlines(), start=1):
        scrubbed = allowed_own_repo.sub("", line)
        if forbidden.search(scrubbed):
            hits.append(f"{rel}:{lineno}")

if hits:
    print("ERROR: Personal or hosting-account reference detected outside allowed repository URLs:", file=sys.stderr)
    for h in hits:
        print(f"  - {h}", file=sys.stderr)
    sys.exit(1)

print("Anonymity check passed across all tracked files.")
PY
