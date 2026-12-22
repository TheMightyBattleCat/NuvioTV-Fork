#!/usr/bin/env bash
# Works out whether this fork needs a new release, and merges the latest upstream release locally.
# Pushes nothing. Writes key=value lines to $GITHUB_OUTPUT (or stdout).
#
#   build=true|false   whether there is anything to release
#   upstream_tag, tag, version_code, base_sha
set -euo pipefail

: "${GH_REPO:?owner/name of this fork}"
UPSTREAM_REPO="${UPSTREAM_REPO:-ysosrs123/NuvioTV-Fork}"
UPSTREAM_URL="${UPSTREAM_URL:-https://github.com/${UPSTREAM_REPO}.git}"
TAG_SUFFIX="${TAG_SUFFIX:-tmbc}"
FORCE="${FORCE:-false}"
OUTPUT="${GITHUB_OUTPUT:-/dev/stdout}"

emit() { printf '%s=%s\n' "$1" "$2" >> "$OUTPUT"; }
stop() { echo "$1"; emit build false; exit 0; }

base_sha="$(git rev-parse HEAD)"
emit base_sha "$base_sha"

upstream_json="$(gh api "repos/${UPSTREAM_REPO}/releases/latest")"
upstream_tag="$(jq -r .tag_name <<< "$upstream_json")"
upstream_code="$(jq -r '.body // ""' <<< "$upstream_json" \
    | sed -nE 's/.*<!-- nuvio-fork-version-code: ([1-9][0-9]*) -->.*/\1/p' | head -n 1)"
if [[ ! "$upstream_tag" =~ ^[0-9]+\.[0-9]+\.[0-9]+(-[0-9A-Za-z.-]+)?$ || -z "$upstream_code" ]]; then
    echo "::error::Upstream release '${upstream_tag}' has an unexpected tag or no version code."
    exit 1
fi
emit upstream_tag "$upstream_tag"

# A failed attempt leaves a branch at the commit it tried, so the hourly run doesn't fail again until
# main changes. Running the workflow by hand always tries again.
failed_sha="$(git ls-remote origin "refs/heads/release-failed/${upstream_tag}" | cut -f1)"
if [[ "$FORCE" != "true" && "$failed_sha" == "$base_sha" ]]; then
    stop "Release for ${upstream_tag} already failed on this commit; waiting for main to change."
fi

git fetch --quiet --no-tags "$UPSTREAM_URL" "refs/tags/${upstream_tag}"
upstream_sha="$(git rev-parse 'FETCH_HEAD^{commit}')"

if ! git merge-base --is-ancestor "$upstream_sha" HEAD; then
    if ! git merge --no-ff -m "Merge upstream release ${upstream_tag}" "$upstream_sha"; then
        # The README is this fork's own; anything else needs a person.
        if git diff --name-only --diff-filter=U | grep -qx README.md; then
            git checkout --ours -- README.md
            git add README.md
        fi
        conflicts="$(git diff --name-only --diff-filter=U)"
        if [[ -n "$conflicts" ]]; then
            echo "::error::Upstream ${upstream_tag} conflicts with this fork in: ${conflicts//$'\n'/, }"
            git merge --abort
            exit 1
        fi
        git commit --quiet --no-edit
    fi
fi

released_tag="$(gh api "repos/${GH_REPO}/releases?per_page=100" \
    | jq -r --arg s "-${TAG_SUFFIX}." '[.[] | select(.draft | not) | .tag_name | select(contains($s))][0] // ""')"
if [[ "$FORCE" != "true" && -n "$released_tag" ]] \
    && git rev-parse --verify --quiet "refs/tags/${released_tag}^{commit}" > /dev/null \
    && git diff --quiet "refs/tags/${released_tag}" HEAD -- . ':(exclude)*.md' ':(exclude).github' ':(exclude)docs'; then
    stop "Nothing new since ${released_tag}."
fi

# Count up from the highest build number already used for this upstream release.
last="$(git tag --list "${upstream_tag}-${TAG_SUFFIX}.*" | sed -E 's/.*\.([0-9]+)$/\1/' | sort -n | tail -n 1)"
build_number=$(( ${last:-0} + 1 ))
if (( build_number > 99 )); then
    echo "::error::More than 99 builds of ${upstream_tag}; version codes would overlap."
    exit 1
fi

emit tag "${upstream_tag}-${TAG_SUFFIX}.${build_number}"
emit version_code "$(( upstream_code * 100 + build_number ))"
emit build true
