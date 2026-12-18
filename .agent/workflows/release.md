---
description: Erhöht Versionen, baut die Release-APK, erstellt das GitHub-Release und aktualisiert Firestore.
---

Führe nach den Code-Änderungen den kompletten Release-Prozess ohne Rückfragen aus:
1. Prüfe In-App-Updater-Logik und letztes Git-Tag für kompatibles Tag-Format und APK-Namen.
2. Erhöhe `versionCode` (+1) und `versionName` in `build.gradle(.kts)` sowie überall sonst im Projekt.
3. Baue die signierte Release-APK (`./gradlew assembleRelease`).
4. Committe und pushe alle Änderungen auf GitHub (falls ein lokales Git-Repo eingerichtet ist, sonst überspringen).
5. Veröffentliche per `gh release create` ein neues GitHub-Release mit passendem Tag, knappen Release-Notes und der signierten APK als Asset.
6. Aktualisiere im Anschluss automatisch das Firestore-Dokument `households/shared_household/config/app_release` auf die neue Version inkl. neuem `versionCode` und Download-URL, damit der In-App-Updater das Update sofort findet.
