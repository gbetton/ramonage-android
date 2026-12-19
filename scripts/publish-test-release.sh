#!/usr/bin/env bash
# Publishes the staging APK already built as the only APK of the GitHub pre-release "test", where "Ramonage test"
# finds its updates. Run by CI after each merge into main, with GH_TOKEN.
#
# Usage:
#   ./gradlew :app:assembleStaging && scripts/publish-test-release.sh
set -euo pipefail

cd "$(git rev-parse --show-toplevel)"

tag=test
outputs=app/build/outputs/apk/staging
version=$(jq -er '.elements[0].versionName' "$outputs/output-metadata.json")
# The app reads the version in the name of the APK (feature/update/UpdatesRepository.kt).
apk="ramonage-$version.apk"
directory=$(mktemp -d)
trap 'rm -rf "$directory"' EXIT
cp "$outputs/$(jq -er '.elements[0].outputFile' "$outputs/output-metadata.json")" "$directory/$apk"

if ! gh release view "$tag" > /dev/null 2>&1; then
  gh release create "$tag" --prerelease --target "$(git rev-parse HEAD)" --title "Ramonage test" \
    --notes "The test app, of the last commit of main. Replaced after each merge."
fi

# The new APK first, then the old ones: there is always one to download.
gh release upload "$tag" "$directory/$apk" --clobber
gh release view "$tag" --json assets --jq '.assets[].name' | while read -r name; do
  if [[ $name != "$apk" ]]; then
    gh release delete-asset "$tag" "$name" --yes
  fi
done

# The tag follows the commit of the APK.
gh api --silent -X PATCH "repos/{owner}/{repo}/git/refs/tags/$tag" -f sha="$(git rev-parse HEAD)" -F force=true
echo "Published $apk"
