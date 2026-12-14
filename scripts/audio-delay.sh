#!/usr/bin/env bash
# Set the audio delay of a running Jellyfin Android TV client through the server API.
#
# Usage: JF_TOKEN=<api-key> scripts/audio-delay.sh <delay-ms>
#   delay-ms   positive delays the audio, negative advances it (clamped to ±2000 by the client)
#   JF_URL     server URL (default: https://jellyfin.froges.cc)
#   JF_TOKEN   API key (Dashboard > API Keys)
set -euo pipefail

JF_URL="${JF_URL:-https://jellyfin.froges.cc}"
delay="${1:-}"

[[ "${delay}" =~ ^-?[0-9]+$ ]] || { sed -n '2,7p' "$0"; exit 1; }
[[ -n "${JF_TOKEN:-}" ]] || { echo "Error: JF_TOKEN required" >&2; exit 1; }
command -v jq >/dev/null || { echo "Error: jq missing: brew install jq" >&2; exit 1; }

auth="Authorization: MediaBrowser Token=\"${JF_TOKEN}\""

# Prefer the Android TV session that is currently playing something
session="$(curl -fsS -H "${auth}" "${JF_URL}/Sessions?activeWithinSeconds=600" | jq -r '
	[.[] | select(.Client | startswith("Jellyfin for Android TV"))]
	| (map(select(.NowPlayingItem != null)) + .)
	| .[0].Id // empty')"
[[ -n "${session}" ]] || { echo "Error: no active Android TV session" >&2; exit 1; }

curl -fsS -X POST -H "${auth}" -H "Content-Type: application/json" \
	"${JF_URL}/Sessions/${session}/Command" \
	-d "{\"Name\":\"SendString\",\"Arguments\":{\"AudioDelay\":\"${delay}\"}}"
echo "Audio delay ${delay} ms sent to session ${session}"
