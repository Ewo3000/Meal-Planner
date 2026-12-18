#!/usr/bin/env bash
set -euo pipefail

if [ $# -lt 1 ] || [ -z "${1:-}" ]; then
  echo "Fehler: Bitte gib einen neuen versionName als ersten Parameter an." >&2
  echo "Verwendung: $0 <versionName> [releaseNotes]" >&2
  echo "Beispiel:   $0 1.0.2 \"Bugfixes und Performance-Optimierungen\"" >&2
  exit 1
fi

VERSION_NAME="$1"
RELEASE_NOTES="${2:-Verbesserungen und Fehlerbehebungen}"
REPO="Ewo3000/Meal-Planner"

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
cd "$PROJECT_ROOT"

GRADLE_FILE="app/build.gradle.kts"
APK_PATH="app/build/outputs/apk/release/app-release.apk"

if [ ! -f "$GRADLE_FILE" ]; then
  echo "Fehler: $GRADLE_FILE nicht gefunden." >&2
  exit 1
fi

if ! command -v gh >/dev/null 2>&1; then
  echo "Fehler: GitHub CLI ('gh') ist nicht installiert oder nicht im PATH." >&2
  exit 1
fi

if [ -z "${JAVA_HOME:-}" ] && [ -d "/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home" ]; then
  export JAVA_HOME="/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home"
fi

CURRENT_VERSION_CODE="$(sed -nE 's/^[[:space:]]*versionCode[[:space:]]*=[[:space:]]*([0-9]+).*/\1/p' "$GRADLE_FILE" | head -n 1)"
if [ -z "$CURRENT_VERSION_CODE" ]; then
  echo "Fehler: Konnte aktuellen versionCode in $GRADLE_FILE nicht auslesen." >&2
  exit 1
fi

NEW_VERSION_CODE=$((CURRENT_VERSION_CODE + 1))

echo "Aktualisiere $GRADLE_FILE: versionCode $CURRENT_VERSION_CODE -> $NEW_VERSION_CODE, versionName -> \"$VERSION_NAME\""

NEW_VERSION_CODE="$NEW_VERSION_CODE" VERSION_NAME="$VERSION_NAME" perl -i -pe '
  s/^(\s*versionCode\s*=\s*)\d+/${1}$ENV{NEW_VERSION_CODE}/;
  s/^(\s*versionName\s*=\s*)"[^"]*"/${1}"$ENV{VERSION_NAME}"/;
' "$GRADLE_FILE"

UPDATED_VERSION_CODE="$(sed -nE 's/^[[:space:]]*versionCode[[:space:]]*=[[:space:]]*([0-9]+).*/\1/p' "$GRADLE_FILE" | head -n 1)"
UPDATED_VERSION_NAME="$(sed -nE 's/^[[:space:]]*versionName[[:space:]]*=[[:space:]]*"([^"]*)".*/\1/p' "$GRADLE_FILE" | head -n 1)"

if [ "$UPDATED_VERSION_CODE" != "$NEW_VERSION_CODE" ] || [ "$UPDATED_VERSION_NAME" != "$VERSION_NAME" ]; then
  echo "Fehler: Aktualisierung von versionCode/versionName in $GRADLE_FILE fehlgeschlagen." >&2
  exit 1
fi

echo "Starte Release-Build (./gradlew assembleRelease)..."
./gradlew assembleRelease

if [ ! -f "$APK_PATH" ]; then
  echo "Fehler: Signierte Release-APK wurde nicht unter $APK_PATH gefunden." >&2
  echo "Hinweis: Prüfe keystore.properties, ob ein gültiges Keystore-Passwort hinterlegt ist." >&2
  exit 1
fi

echo "Erstelle GitHub Release v${VERSION_NAME} in ${REPO}..."
gh release create "v${VERSION_NAME}" "$APK_PATH" \
  --repo "$REPO" \
  --title "v${VERSION_NAME}" \
  --notes "$RELEASE_NOTES"

DOWNLOAD_URL="https://github.com/${REPO}/releases/download/v${VERSION_NAME}/app-release.apk"

echo ""
echo "=================================================="
echo " GitHub Release v${VERSION_NAME} veröffentlicht!"
echo "=================================================="
echo " Tag         : v${VERSION_NAME} (versionCode ${NEW_VERSION_CODE})"
echo " APK-URL     : ${DOWNLOAD_URL}"
echo " Hinweis     : Der In-App-Updater lädt das Release"
echo "               automatisch über GitHub Releases."
echo "=================================================="
