#!/usr/bin/env bash
# Builds on the private Mac behind Zokaper/nuvioz-mac-builds and fetches the result (minutes instead of the wait for one of
# GitHub's Macs). Shared by nuvio-z and NuvioZDesktop.
#   scripts/build-on-private-mac.sh <workflow file> <artifact name> <commit> <output folder>
# Writes built=true or built=false to GITHUB_OUTPUT and always exits 0: on false the caller uses GitHub's Mac instead.
# Needs GH_TOKEN (MAC_BUILDS_TOKEN: that one repository, Actions and Secrets). PROPERTIES and TMDB_KEY are the app keys; they
# are copied there first, without the Android signing entries, which must never reach that Mac.
set -uo pipefail
repo=Zokaper/nuvioz-mac-builds
workflow="$1" artifact="$2" commit="$3" output="$4"
properties_secret="${PROPERTIES_SECRET:?name of the properties secret}"
start_minutes=4 queue_minutes=30 build_minutes=60

give_up() {
    echo "::warning::Not built on the private Mac: $1 Using GitHub's Mac."
    if [[ -n "${run:-}" ]]; then gh run cancel "$run" -R "$repo" >/dev/null 2>&1 || true; fi
    echo "built=false" >> "$GITHUB_OUTPUT"
    exit 0
}

[[ -n "${GH_TOKEN:-}" ]] || give_up "MAC_BUILDS_TOKEN is not set."
[[ -n "${PROPERTIES:-}" && -n "${TMDB_KEY:-}" ]] || give_up "the app keys are missing."

if printf '%s' "$PROPERTIES" | grep -Eq '^[A-Za-z_][A-Za-z0-9_]*=.*[:.]'; then
    plain="$PROPERTIES"
else
    plain="$(printf '%s' "$PROPERTIES" | tr '_-' '/+' | LC_ALL=C tr -cd 'A-Za-z0-9+/=' | base64 --decode 2>/dev/null)" || give_up "the properties secret does not decode."
fi
plain="$(printf '%s\n' "$plain" | tr -d '\r' | grep -Ev '^[[:space:]]*(sdk\.dir|NUVIO_RELEASE_[A-Z_]*|NUVIO_MACOS_[A-Z_]*)[[:space:]]*=')"
printf '%s\n' "$plain" | grep -Eq '^[A-Za-z_][A-Za-z0-9_]*=.' || give_up "the properties secret holds no properties."
printf '%s\n' "$plain" | base64 -w0 | gh secret set "$properties_secret" -R "$repo" >/dev/null || give_up "the app keys could not be copied."
printf '%s' "$TMDB_KEY" | gh secret set TMDB_API_KEY -R "$repo" >/dev/null || give_up "the TMDB key could not be copied."

# --ref: this token may not look up the default branch.
request="${GITHUB_REPOSITORY##*/}-${GITHUB_RUN_ID}-${GITHUB_RUN_ATTEMPT}"
gh workflow run "$workflow" -R "$repo" --ref main -f ref="$commit" -f request="$request" -f upload=true >/dev/null || give_up "the build could not be started."
run=""
for _ in $(seq 1 20); do
    sleep 3
    run="$(gh api "repos/$repo/actions/workflows/$workflow/runs?per_page=10" -q ".workflow_runs[] | select(.display_title | endswith(\"$request\")) | .id" 2>/dev/null | head -1)"
    [[ -n "$run" ]] && break
done
[[ -n "$run" ]] || give_up "the build did not appear."

# Not picked up in a few minutes: the Mac is asleep or off. Behind another build of ours: worth a longer wait.
began=$SECONDS idle=$SECONDS started=""
while :; do
    state="$(gh api "repos/$repo/actions/runs/$run" -q '.status + " " + (.conclusion // "")' 2>/dev/null)" || state=""
    case "$state" in completed*) break ;; esac
    if [[ -z "$started" ]]; then
        job="$(gh api "repos/$repo/actions/runs/$run/jobs" -q '.jobs[0].status // ""' 2>/dev/null)" || job=""
        if [[ "$job" == in_progress ]]; then
            started=$SECONDS; echo "The Mac started after $((started - began)) s."
        else
            others="$(gh api "repos/$repo/actions/runs?status=in_progress&per_page=5" -q "[.workflow_runs[] | select(.id != $run)] | length" 2>/dev/null)" || others=0
            [[ "${others:-0}" -gt 0 ]] && idle=$SECONDS
            (( SECONDS - idle < start_minutes * 60 )) || give_up "it did not pick up the build in $start_minutes minutes."
            (( SECONDS - began < queue_minutes * 60 )) || give_up "it was busy for $queue_minutes minutes."
        fi
    elif (( SECONDS - started > build_minutes * 60 )); then
        give_up "the build took more than $build_minutes minutes."
    fi
    sleep 15
done
[[ "$state" == "completed success" ]] || { finished="$run"; run=""; give_up "run $finished ended as '${state#completed }'."; }
echo "Built in $(( SECONDS - ${started:-$began} )) s."

mkdir -p "$output"
gh run download "$run" -R "$repo" -n "$artifact" -D "$output" || { run=""; give_up "the result could not be fetched."; }
# Private storage is small, and nobody needs the copy once it is here.
gh api "repos/$repo/actions/runs/$run/artifacts" -q '.artifacts[].id' 2>/dev/null | while read -r id; do gh api -X DELETE "repos/$repo/actions/artifacts/$id" >/dev/null 2>&1 || true; done
ls -l "$output"
echo "built=true" >> "$GITHUB_OUTPUT"
