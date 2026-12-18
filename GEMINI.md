# MealPlanner Workspace-Regeln

- **Updates immer direkt verfügbar machen:** Bei jeder Erstellung eines Updates bzw. nach Code-Änderungen in MealPlanner immer ohne Rückfrage den kompletten Release-Prozess ausführen (siehe `.agent/workflows/release.md` und `scripts/release.sh`):
  1. `versionCode` (+1) und `versionName` in `app/build.gradle.kts` erhöhen.
  2. Signierte Release-APK bauen (`./gradlew assembleRelease`).
  3. GitHub-Release (`v<versionName>`) mit `app-release.apk` in `Ewo3000/Meal-Planner` via `gh release create` veröffentlichen.
  4. Firestore-Dokument `households/shared_household/config/app_release` im Projekt `meal-planner-android-app` direkt auf den neuen `latestVersionCode`, `versionName`, `apkUrl` und `releaseNotes` aktualisieren, damit der In-App-Updater das Update sofort findet.
