#!/usr/bin/env bash
# Publishes the version in gradle.properties to the "download" branch, where installed apps look for updates.
#
# Usage: scripts/publish-update.sh "What changed, in one or two short sentences"
#
# Before running it, raise app.versionCode and app.versionName in gradle.properties, and commit and push the code.
# It needs keystore.properties, because an update signed with another key can't be installed.
set -euo pipefail
cd "$(dirname "$0")/.."

notes=${1:?Give the release notes as the first argument}
property() { sed -n "s/^$1=//p" gradle.properties; }
code=$(property app.versionCode)
name=$(property app.versionName)

[ -f keystore.properties ] || { echo "keystore.properties is missing, so the app can't be signed" >&2; exit 1; }
[ -z "$(git status --porcelain)" ] || { echo "Commit your changes first" >&2; exit 1; }

./gradlew :core:test :app:testDirectReleaseUnitTest :app:assembleDirectRelease

folder=$(mktemp -d)
trap 'rm -rf "$folder"' EXIT
remote=$(git remote get-url origin)
git clone --quiet --depth 1 --branch download "$remote" "$folder"

published=$(python3 -c 'import json, sys; print(json.load(open(sys.argv[1]))["versionCode"])' "$folder/update.json" 2>/dev/null || echo 0)
[ "$code" -gt "$published" ] || { echo "Version code $code isn't higher than the published $published" >&2; exit 1; }

# Older versions stay in the branch's history. Only the newest is offered.
rm -f "$folder"/*.apk
apk="SpellingPractice-$name.apk"
cp app/build/outputs/apk/direct/release/app-direct-release.apk "$folder/$apk"
base=$(property app.updateUrl)
python3 - "$folder" "$code" "$name" "${base%/*}/$apk" "$notes" <<'PY'
import hashlib, json, pathlib, sys

folder, code, name, url, notes = sys.argv[1:]
apk = pathlib.Path(folder, url.rsplit("/", 1)[1])
info = {
    "versionCode": int(code),
    "versionName": name,
    "url": url,
    "sha256": hashlib.sha256(apk.read_bytes()).hexdigest(),
    "notes": notes,
}
pathlib.Path(folder, "update.json").write_text(json.dumps(info, indent=2) + "\n")
PY

git -C "$folder" config user.name "$(git log -1 --format=%an)"
git -C "$folder" config user.email "$(git log -1 --format=%ae)"
git -C "$folder" add -A
git -C "$folder" commit --quiet -m "Publish Spelling Practice $name"
git -C "$folder" push --quiet origin download
echo "Published $name. Apps can take a few minutes to see it."
