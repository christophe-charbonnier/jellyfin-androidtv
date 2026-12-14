#!/usr/bin/env bash
# Install the release APK built by GitHub Actions on an Android TV over ADB.
#
# Usage: scripts/install-tv.sh [-a path/to/app.apk] [-b branch] [tv-ip[:port]]
#   tv-ip      TV address (or TV_IP env var); remembered in ~/.config/jellyfin-tv-ip
#   -a APK     install this local APK instead of downloading the latest build
#   -b BRANCH  branch whose latest successful "App / Build" run is used (default: master)
set -euo pipefail

REPO="christophe-charbonnier/jellyfin-androidtv"
WORKFLOW="app-build.yaml"
PACKAGE="cc.froges.jellyfin.androidtv"
IP_FILE="${JELLYFIN_TV_IP_FILE:-${HOME}/.config/jellyfin-tv-ip}"

apk=""
branch="master"
while getopts "a:b:h" opt; do
	case "${opt}" in
		a) apk="${OPTARG}" ;;
		b) branch="${OPTARG}" ;;
		*) sed -n '2,7p' "$0"; exit 1 ;;
	esac
done
shift $((OPTIND - 1))

die() { echo "Error: $*" >&2; exit 1; }

command -v adb >/dev/null || die "adb missing: brew install android-platform-tools"

tv="${1:-${TV_IP:-}}"
if [[ -z "${tv}" && -f "${IP_FILE}" ]]; then tv="$(cat "${IP_FILE}")"; fi
[[ -n "${tv}" ]] || die "TV address required: $0 <tv-ip>"
[[ "${tv}" == *:* ]] || tv="${tv}:5555"
mkdir -p "$(dirname "${IP_FILE}")"
echo "${tv}" > "${IP_FILE}"

tmp=""
trap '[[ -n "$tmp" ]] && rm -rf "$tmp"' EXIT

if [[ -z "${apk}" ]]; then
	command -v gh >/dev/null || die "gh missing: brew install gh"
	sha="$(gh api "repos/${REPO}/commits/${branch}" -q .sha)"
	run_id="$(gh run list -R "${REPO}" -w "${WORKFLOW}" -c "${sha}" --json databaseId,conclusion -q 'map(select(.conclusion == "success"))[0].databaseId // empty')"
	[[ -n "${run_id}" ]] || die "no successful build yet for ${branch} (${sha:0:9}), check: gh run list -R ${REPO} -w ${WORKFLOW}"
	echo "Downloading APK from run ${run_id} (${branch} ${sha:0:9})..."
	tmp="$(mktemp -d)"
	gh run download "${run_id}" -R "${REPO}" -n build-artifacts -D "${tmp}"
	apk="$(find "${tmp}" -name '*-release.apk' | head -n 1)"
	[[ -n "${apk}" ]] || die "no release APK in artifact"
fi
[[ -f "${apk}" ]] || die "APK not found: ${apk}"

echo "Connecting to ${tv} (accept the prompt on the TV the first time)..."
adb connect "${tv}" >/dev/null || true
state=""
for _ in {1..30}; do
	state="$(adb -s "${tv}" get-state 2>/dev/null || true)"
	[[ "${state}" == "device" ]] && break
	sleep 1
done
[[ "${state}" == "device" ]] || die "TV not ready (${tv}). Enable ADB debugging and accept the authorization prompt."

echo "Installing $(basename "${apk}")..."
output="$(adb -s "${tv}" install -r "${apk}" 2>&1)" || true
if [[ "${output}" != *Success* && "${output}" != *INSTALL_FAILED_* ]]; then
	# Wi-Fi ADB sessions to the TV drop now and then: reconnect and try once more
	echo "${output}"
	echo "ADB connection lost, reconnecting..."
	adb disconnect "${tv}" >/dev/null 2>&1 || true
	adb connect "${tv}" >/dev/null 2>&1 || true
	adb -s "${tv}" wait-for-device
	output="$(adb -s "${tv}" install -r "${apk}" 2>&1)" || true
fi
if [[ "${output}" != *Success* ]]; then
	echo "${output}"
	[[ "${output}" == *INSTALL_FAILED_UPDATE_INCOMPATIBLE* ]] || die "install failed"
	echo "The installed app is signed with another key and must be uninstalled first."
	read -r -p "Uninstall ${PACKAGE} (app data such as server login will be lost)? [y/N] " answer
	[[ "${answer}" == [yYoO]* ]] || die "install aborted"
	adb -s "${tv}" uninstall "${PACKAGE}"
	adb -s "${tv}" install "${apk}"
else
	echo "${output}"
fi

echo "Launching Jellyfin..."
adb -s "${tv}" shell monkey -p "${PACKAGE}" -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1
echo "Done."
