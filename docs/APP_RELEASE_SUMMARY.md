# MealPlanner – Technische Gesamtdokumentation (Release-Stand v1.3.0)

Diese Dokumentation beschreibt ausschließlich die im aktuellen Release-Stand (`versionName = "1.3.0"`, `versionCode = 8`) aktiv vorhandenen, funktionsfähigen Features, Datenflüsse, Datenmodelle und UI-Komponenten der nativen Android-App **MealPlanner**. Unfertige Ansätze, Legacy-Felder, ungenutzte Symbole und TODOs sind strikt in Abschnitt 6 abgetrennt.

---

## 1. Release- & Tech-Stack-Steckbrief

### Release-Stand & Versionsverwaltung
- **`versionName`:** `"1.3.0"` (`app/build.gradle.kts`)
- **`versionCode`:** `8` (`app/build.gradle.kts`)
- **`applicationId` / Namespace:** `"com.mealplanner.app"`
- **Git-/Tag-Status:** Im Workspace `/Users/mr.robot/Documents/antigravity/MealPlanner` existiert **kein lokales `.git`-Repository** (`git status` liefert `not a git repository`).
- **Release-Workflow (`scripts/release.sh`, `.agent/workflows/release.md`):**
  1. `versionCode` in `app/build.gradle.kts` um `+1` erhöhen und `versionName` setzen.
  2. Release-APK via `./gradlew assembleRelease` bauen (`app/build/outputs/apk/release/app-release.apk`).
  3. GitHub-Release im Repository `Ewo3000/Meal-Planner` mit Tag-Format `v<versionName>` und Asset `app-release.apk` via `gh release create` anlegen.
  4. Firestore-Dokument `households/shared_household/config/app_release` manuell/extern auf den neuen `latestVersionCode`, `versionName`, `apkUrl` (`https://github.com/Ewo3000/Meal-Planner/releases/download/v<versionName>/app-release.apk`) und `releaseNotes` aktualisieren, damit der In-App-Updater die neue Version erkennt.

### SDK, Compiler & Gradle-Build-Konfiguration
- **SDK-Level:** `minSdk = 26` (Android 8.0), `compileSdk = 37`, `targetSdk = 37`
- **Toolchain & Plugins (`gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties`):**
  - Gradle Wrapper: `9.3.1`
  - Android Gradle Plugin (AGP): `9.1.0`
  - Kotlin: `2.3.20` (JVM Toolchain 17, `JavaVersion.VERSION_17`)
  - Compose Compiler Plugin: `2.3.20`
  - Google Services Plugin: `4.6.0` (`app/google-services.json` vorhanden)
  - Kotlin Serialization Plugin: `2.3.20`
- **`buildFeatures` (`app/build.gradle.kts`):** `compose = true`, `buildConfig = true`, `aidl = false`, `shaders = false`
- **Gradle-Optionen (`gradle.properties`):** `org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8`, `org.gradle.caching=true`, `org.gradle.configuration-cache=true`, `android.useAndroidX=true`, `kotlin.code.style=official`, `android.nonTransitiveRClass=true`
- **Release-Optimierung & Signing (`app/build.gradle.kts`, `app/proguard-rules.pro`):**
  - `isMinifyEnabled = true`, `isShrinkResources = true` mit `proguard-android-optimize.txt` und `app/proguard-rules.pro`.
  - ProGuard/R8 Keep-Regeln erhalten generische Signaturen, `@Keep`-Klassen/Member, alle Klassen in `com.mealplanner.app.domain.model.**`, `data.local.**`, `data.firestore.**`, `data.media.**`, `kotlinx.serialization`-Serializer (`$$serializer`, `Companion`), Firebase, Android Credential Manager, Google ID, Jetpack Glance, `com.mealplanner.app.widget.**`, `GlanceAppWidgetReceiver`, `CoroutineWorker` und transientes `com.google.gson.**`.
  - Release-Signing über `keystore.properties` im Projekt-Root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Fehlt ein gültiges Passwort oder steht dort der Platzhalter `"DEIN_PASSWORT"`, fällt der Build laut `app/build.gradle.kts` auf ein unsigniertes Release-APK mit R8 zurück.

### Manifest & Systemintegration (`app/src/main/AndroidManifest.xml`)
- **Berechtigungen:** `INTERNET`, `REQUEST_INSTALL_PACKAGES` (OTA-APK-Installation), `POST_NOTIFICATIONS` (tägliche Erinnerungen ab Android 13), `com.android.alarm.permission.SET_ALARM` (System-Uhr-Timer im Kochmodus).
- **Hardware-Features:** `android.hardware.camera` mit `required="false"`.
- **Application-Attribute:** `android:name=".MealPlannerApplication"`, `android:allowBackup="true"`, `android:enableOnBackInvokedCallback="true"`, `android:supportsRtl="true"`, `android:theme="@style/Theme.MealPlanner"` (`android:Theme.Material.Light.NoActionBar`).
- **Activity (`MainActivity`):** `launchMode="singleTop"`, `windowSoftInputMode="adjustResize"`, Intent-Filter für `MAIN`/`LAUNCHER` sowie `ACTION_SEND` (`mimeType="text/plain"` für geteilte Rezept-URLs).
- **`FileProvider` (`${applicationId}.fileprovider`):** Konfiguriert in `app/src/main/res/xml/file_paths.xml` für `cacheDir/updates/` (APK-Downloads) und `cacheDir/camera/` (Kamera-Temp-Fotos).
- **Widget-Receiver:** `MealPlannerWidgetReceiver`, `WeeklyOverviewWidgetReceiver`, `ShoppingListWidgetReceiver`.

### Verwendete Technologien & Libraries (`gradle/libs.versions.toml`)
| Bereich | Bibliothek / Modul | Version |
|---|---|---|
| Core & Activity | `androidx.core:core-ktx` / `androidx.activity:activity-compose` | `1.18.0` / `1.13.0` |
| Lifecycle | `androidx.lifecycle:lifecycle-{runtime-ktx,runtime-compose,viewmodel-compose}` | `2.10.0` |
| UI (Compose) | `androidx.compose:compose-bom` (`foundation`, `ui`, `ui-tooling-preview`, `material3` inkl. `ExperimentalMaterial3ExpressiveApi` / `MaterialExpressiveTheme`, `material-icons-extended`) | `2026.11.01` |
| Coroutines | `org.jetbrains.kotlinx:kotlinx-coroutines-{play-services,test}` | `1.10.2` |
| Firebase | `com.google.firebase:firebase-bom` (`firebase-auth`, `firebase-firestore`) | `35.2.0` |
| Google Sign-In | `androidx.credentials:credentials`, `credentials-play-services-auth` / `googleid` | `1.6.0` / `1.1.1` |
| Persistenz & JSON | `androidx.datastore:datastore-preferences` / `kotlinx-serialization-json` | `1.2.1` / `1.10.0` |
| Widgets & Background | `androidx.glance:glance-{appwidget,material3}` / `androidx.work:work-runtime-ktx` | `1.2.0` / `2.12.0` |
| Tests | `junit:junit`, `androidx.test:*`, `espresso-core`, `compose-ui-test-junit4` | JUnit `4.13.2` (14 Unit-Tests aktiv, 0 Instrumented Tests) |

**Bewusst nicht verwendet:** Kein DI-Framework (manuelle DI via `AppContainer`), kein `navigation-compose` (Enum-State-Routing), kein Retrofit/OkHttp (`java.net.HttpURLConnection` direkt), kein Coil/Glide/Room (Bilder als Base64-WebP in Firestore + `LruCache<String, ImageBitmap>(48)` in `DishImageProcessor`).

---

## 2. Architektur, Datenmodell & Sync-Logik

### Schichtenarchitektur & Dependency Injection
Die Codebasis gliedert sich in folgende Pakete unter `com.mealplanner.app`:
- **`di/AppContainer`:** Wird einmalig in `MealPlannerApplication.onCreate()` instanziiert. Hält Singletons (`LocalMealCache`, `FirebaseFirestore`, `FirebaseAuthRepository`, `FirestoreMealRepository`, `DataStoreSettingsRepository`, `AppUpdateManager`), alle Domain-UseCases (`SwapDayPlansUseCase`, `AggregateShoppingListUseCase`, `FilterSortDishesUseCase`, `GenerateMagicWeekUseCase`, `FridgeMatchUseCase`) sowie einen geteilten Wochen-State `selectedWeekStart: MutableStateFlow<LocalDate>` (initial `LocalDate.now().startOfWeekMonday()`). Dadurch teilen sich Planer, Einkaufsliste und Gerichte-Einplanen-Sheet dieselbe ausgewählte Kalenderwoche.
- **`domain/`:** Plattformunabhängige Kotlin-Modelle (`model/`), drei Repository-Schnittstellen (`AuthRepository`, `MealRepository`, `SettingsRepository`) und neun UseCases/Domänen-Helfer (`AggregateShoppingListUseCase`, `FilterSortDishesUseCase`, `FridgeMatchUseCase`, `GenerateMagicWeekUseCase`, `SwapDayPlansUseCase`, `IngredientParser`, `IngredientNameNormalizer`, `IngredientAmountUtils`, `IngredientCategoryMapper`, `IngredientIconMapper`, `ShoppingListFormatter`).
- **`data/`:**
  - `auth/FirebaseAuthRepository`: Firebase Auth + Credential Manager (`GetGoogleIdOption` mit Fallback auf `GetSignInWithGoogleOption`).
  - `firestore/FirestoreMealRepository` & `FirestoreMappers`: Reaktive `callbackFlow`-Listener auf Firestore und Batch-/Merge-Schreiboperationen.
  - `local/LocalMealCache` & `LocalCacheDto`: Jetpack DataStore (`meal_planner_cache`) + Datei-Cache für Widget-Thumbnails (`filesDir/widget_thumbs/*.webp`).
  - `settings/DataStoreSettingsRepository`: Jetpack DataStore (`meal_planner_settings`) für lokale Geräteeinstellungen.
  - `media/`: `DishImageProcessor` (Skalierung & WebP-Base64-Kompression), `AiDishImageGenerator` (Pollinations.ai HTTP-Download), `RecipeUrlImporter` (HTML JSON-LD `Recipe`-Parser).
  - `update/AppUpdateManager`: Firestore-Versionsprüfung, HTTP-APK-Download mit Fortschritt, `FileProvider`-Installer-Launch.
  - `mock/MockSeedData`: Statisches Starterpaket mit 10 Beispielgerichten und Initial-Wochenplan.
- **`ui/`:** Jetpack-Compose-Screens und 6 ViewModels (`AuthViewModel`, `PlannerViewModel`, `ShoppingViewModel`, `DishesViewModel`, `SettingsViewModel`, `AppUpdateViewModel`).
  - Alle ViewModels kombinieren Repository-/Lokale `Flow`s via `kotlinx.coroutines.flow.combine` in ein `StateFlow<*UiState>` mit `SharingStarted.WhileSubscribed(5_000)` (Ausnahme `AppUpdateViewModel` nutzt `MutableStateFlow` direkt).
  - Einmal-Events (Snackbars mit Undo, Hinweistexte) laufen über `MutableSharedFlow` (`PlannerViewModel.events`, `ShoppingViewModel.events`, `SettingsViewModel.messages`).
- **`widget/` & `reminder/`:** Drei Jetpack-Glance-Widgets (`MealPlannerWidget`, `WeeklyOverviewWidget`, `ShoppingListWidget`), `WidgetSyncHelper`, `WidgetUpdateScheduler`, `MidnightWidgetUpdateWorker`, `PeriodicWidgetSyncWorker`, `MealReminderScheduler`, `MealReminderWorker`.

### Offline-Caching & Persistenz
1. **Cloud Firestore Offline Persistence:** In `AppContainer` explizit über `PersistentCacheSettings.newBuilder().setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED).build()` aktiviert. Lese- und Schreiboperationen funktionieren offline gegen den lokalen Firestore-Cache und synchronisieren sich bei Netzwerkrückkehr.
2. **DataStore Widget- & Snapshot-Mirror (`LocalMealCache`):** Im `init`-Block von `FirestoreMealRepository` läuft ein permanenter Collector im `appScope` (`SupervisorJob() + Dispatchers.IO`) über `combine(authRepository.currentUser, dishesState, dayPlansState, shoppingState)`. Sobald der Nutzer angemeldet und `SyncAccessStatus.ACTIVE` ist, ruft er `localMealCache.mirrorFromFirestore(...)` auf und triggert `WidgetUpdateScheduler.updateAllWidgets(appContext)`.
   - Schreibt in DataStore `meal_planner_cache` den kompakten `WidgetCacheSnapshotDto` (`widget_meal_snapshot_json`), den vollständigen `MealCacheSnapshotDto` (`meal_cache_snapshot_json`, aktuell ungenutzt) und extrahiert Base64-Gerichtfotos als `{dishId}.webp` nach `context.filesDir/widget_thumbs/` (inkl. Löschung verwaister Dateien).
   - Beim Abmelden (`AuthViewModel.signOut` und `SettingsViewModel.signOut`) wird `localMealCache.clearCache()` aufgerufen und alle Widgets neu gerendert.
3. **Lokale App-Präferenzen (`DataStoreSettingsRepository`):** `meal_planner_settings` speichert rein gerätebezogen Theme, Dynamic Color, Vorrat-Ausblenden, „Ab heute“-Filter, Supermarkt-Kategorie-Reihenfolge und Erinnerungszeitpunkt. Diese Werte werden **nicht** in Firestore synchronisiert.

### Datenmodelle & Cloud-Firestore-Schema

Alle Haushaltsdaten liegen unter dem fest codierten Dokumentpfad **`households/shared_household`**:

#### 1. `households/shared_household/dishes/{dishId}`
- `id: String` (Dokument-ID, bei Neuanlage `"dish-${UUID.randomUUID()}"`)
- `name: String`
- `ingredients: List<Map>` – je Element:
  - `name: String`
  - `amount: String`
  - `unit: String`
  - `isBasic: Boolean` (Vorrat)
  - `category: String` (`IngredientCategory`: `OBST_GEMUESE`, `KUEHLREGAL`, `TROCKENSORTIMENT`, `TIEFKUEHL`, `SONSTIGES`)
- `tags: List<String>` (Presets in `DefaultDishTags`: `"Schnell"`, `"High-Protein"`, `"Meal-Prep"`, `"Vegetarisch"`, `"One-Pot"`, `"Wochenende"`, `"Low-Carb"`)
- `lastEatenDate: String?` (ISO-8601 `YYYY-MM-DD`)
- `imageBase64: String?` (WebP-Base64, auf max. `34.500` Zeichen/Bytes komprimiert)
- `fallbackCategory: String` (`DishCategory`: `PASTA`, `BOWL`, `CURRY`, `SALAT`, `SUPPE`, `PFANNE`, `FRUEHSTUECK`, `DEFAULT`)
- `prepTimeMinutes: Int?`, `kcal: Int?`, `proteinGrams: Int?`
- `recipeUrl: String?`, `instructions: String`
- `cravedBy: Map<String, String>` (`uid -> initials`)
- `updatedAt: Long`, `updatedBy: String` (E-Mail, sonst UID)

#### 2. `households/shared_household/meal_plans/{YYYY-MM-DD}`
- Dokument-ID entspricht dem ISO-Datum (`date.toString()`). Wenn alle Slots eines Tages entfernt werden, wird das Dokument gelöscht.
- `date: String` (`YYYY-MM-DD`)
- `slots: Map<String, String>` (`MealSlotType.name` [`BREAKFAST` | `LUNCH` | `DINNER`] `-> dishId`, zur Abwärtskompatibilität mitgeschrieben)
- `slotMeta: Map<String, Map>` (`MealSlotType.name ->` `{ dishId: String, isLeftover: Boolean, updatedByUserId: String?, updatedByInitials: String?, updatedAt: Long, portionMultiplier: Double }`)
- `updatedAt: Long`, `updatedBy: String`

#### 3. `households/shared_household/shopping_state/current`
- `checkedKeys: List<String>` (Legacy-Feld, wird bei Änderungen der aktuellen Woche synchron gehalten)
- `checkedKeysByWeek: Map<String, List<String>>` (`weekStartMondayIso -> List<canonicalKey>`)
- `pantryKeys: List<String>` (normalisierte Keys von Zutaten, die „Zuhause vorhanden“ sind)
- `manualItems: List<Map>` – je Element: `{ id: String, name: String, amount: String, isChecked: Boolean, category: String }`
- `recentManualExtras: List<String>` (zuletzt manuell hinzugefügte Artikelnamen, max. `12`)
- `updatedAt: Long`, `updatedBy: String`

#### 4. `households/shared_household/config/app_release`
- `latestVersionCode: Number` (`Long`)
- `versionName: String`
- `apkUrl: String`
- `releaseNotes: String` (optional)

#### 5. Lokale Widget- & Settings-Modelle
- **`WidgetCacheSnapshotDto`:** `updatedAt: Long`, `days: Map<String, WidgetDayPlanDto>`, `shoppingWeekStartIso: String`, `shoppingOpenCount: Int`, `shoppingItems: List<WidgetShoppingItemDto>` (auf max. 15 offene Artikel gekürzt).
- **`AppPreferences`:** `themeMode: AppThemeMode` (`SYSTEM`, `LIGHT`, `DARK_OLED`), `useDynamicColor: Boolean` (`true`), `hidePantryItems: Boolean` (`true`), `shoppingFromTodayOnly: Boolean` (`false`), `categoryOrder: List<IngredientCategory>`, `remindersEnabled: Boolean` (`false`), `dailyReminderHour: Int` (`16`), `dailyReminderMinute: Int` (`30`).

### Echtzeit-Sync zwischen Geräten/Nutzern & Hintergrund-Sync
- **Aktive Listener (`FirestoreMealRepository`):** Drei permanente `addSnapshotListener`-Flows (`observeDishes`, `observeDayPlans`, `observeShoppingState`) werden über `authAndRetryTrigger` (`combine(authRepository.currentUser, _retryTrigger)`) mit `SharingStarted.Eagerly` im `appScope` betrieben.
- **Whitelist-Prüfung:** Tritt bei einem Listener oder Schreibvorgang `FirebaseFirestoreException.Code.PERMISSION_DENIED` auf, setzt `handleFirestoreError` `syncStatus` auf `SyncAccessStatus.PERMISSION_DENIED`. `AuthViewModel` schaltet daraufhin sofort auf den `AccessDeniedScreen`.
- **Partner-Änderungserkennung (Delta-Flash):** Ab dem zweiten Snapshot in `observeDayPlans()` prüft das Repository `snapshot.documentChanges` (außer `REMOVED`). Stammt `updatedBy` nicht vom aktuellen Nutzer (`myTag`) und wurde ein Slot oder das Dokument von einem anderen Nutzer aktualisiert, trägt es das Datum in `partnerUpdatedDates: StateFlow<Map<LocalDate, Long>>` ein. Im `PlannerScreen` löst das ein 2,2 Sekunden langes visuelles Hervorheben (`rememberPartnerDeltaFlash`) der betroffenen Tageskarte aus; zudem zeigt jeder Slot die Initialen (`updatedByInitials`) des zuletzt bearbeitenden Haushaltsmitglieds.
- **Hintergrund-Widget-Sync (`WidgetSyncHelper` / `WorkManager`):**
  - `PeriodicWidgetSyncWorker`: Alle 30 Minuten (`Constraints.NetworkType.CONNECTED`), liest die drei Firestore-Collections/Dokumente einmalig per `.get().await()`, spiegelt in `LocalMealCache` und aktualisiert alle 3 Widgets.
  - `MidnightWidgetUpdateWorker`: Plant täglich um 00:05 Uhr eine `OneTimeWorkRequest` zum Tageswechsel-Refresh der Widgets.
  - `MainActivity.onStart()`: Aktualisiert alle Widgets bei Rückkehr in die App aus dem aktuellen `LocalMealCache`.

---

## 3. Funktionsumfang (Kern-Features & User-Flows)

### Workflow A: Authentifizierung & Haushalts-Gate
1. **Google Sign-In (`FirebaseAuthRepository`, `AuthViewModel`):**
   - *Auslöser:* App-Start ohne aktive Firebase-Session oder Klick auf „Mit Google anmelden“ im `LoginScreen`.
   - *Ablauf:* Startet Android Credential Manager (`GetGoogleIdOption` mit `filterByAuthorizedAccounts = false`, `autoSelectEnabled = false`, `default_web_client_id`). Bei `NoCredentialException` automatischer Fallback auf `GetSignInWithGoogleOption`. Das empfangene Google-ID-Token wird via `GoogleAuthProvider.getCredential` bei Firebase Auth eingeloggt; anschließend `mealRepository.retrySync()`.
   - *Fehlerverhalten:* Abbruch (`GetCredentialCancellationException`) setzt nur den Ladezustand zurück; andere Fehler werden als Banner unterhalb der Login-Karte angezeigt.
2. **Haushalts-Whitelist-Gate (`AccessDeniedScreen`):**
   - *Auslöser:* Firestore liefert `PERMISSION_DENIED` für das angemeldete Google-Konto.
   - *Ablauf:* Zeigt die aktive E-Mail/UID und bietet „Konto wechseln / Abmelden“ (ruft `FirebaseAuth.signOut` + `CredentialManager.clearCredentialState` + `localMealCache.clearCache()`) sowie „Erneut prüfen“ (`retrySync()`).

### Workflow B: Wochen- & Tagesplanung (`PlannerScreen`, `PlannerViewModel`)
1. **Wochennavigation & Ansichtenwechsel:**
   - *Auslöser:* Segmented Toggle „Woche“ / „Tag“ im farbigen Header; Pfeile `‹` / `›` in `WeekHeaderBar` (inkl. „Heute“-Chip bei abweichender Woche).
   - *Ablauf:* Werktags (Mo–Fr) existiert nur der Slot `DINNER`; am Wochenende (Sa–So) drei Slots (`BREAKFAST`, `LUNCH`, `DINNER`). Beim Wechsel in die Tagesansicht springt der Pager automatisch auf den heutigen Wochentag, sofern heute in der gewählten Woche liegt.
   - *Status-Metriken:* `WeekSummaryActionsRow` zeigt `X/7 Tage geplant` sowie die durchschnittliche Zubereitungszeit (`· Ø Xm`) aller in der Woche geplanten Gerichte mit hinterlegtem `prepTimeMinutes`.
2. **Inline-Accordion & Portionsskalierung:**
   - *Auslöser:* Tippen auf einen belegten Slot in der Wochenansicht (oder den Header-Titel/Chevron in der Tagesansicht).
   - *Ablauf:* Klappt `NestedIngredientsCard` aus. Zeigt „Zuletzt: …“, optionale Zeit/kcal/Protein-Zeile, klickbaren Domain-Chip bei `recipeUrl`, Portions-Pills (`1×`, `1,5×`, `2×` – direkt in Firestore auf Slot-Ebene gespeichert und live auf die Zutatenmengen sowie die Einkaufsliste skaliert), die skalierte Zutatenliste mit Emojis und Vorrat-Haus-Icon (`pantryKeys`) sowie Aktionen (`Kochen`, `Rezept`, `Ändern`, `Entfernen`).
3. **Smart-Add-Flow (`SmartAddBottomSheet`):**
   - *Auslöser:* Tippen auf leeren Slot, „Ändern“ im Accordion oder den Extended-FAB `+ Gericht` (wählt automatisch in der Tagesansicht den ersten freien Slot des Tages bzw. `DINNER`, in der Wochenansicht zuerst heute, sonst den ersten freien Slot der Woche, Fallback Montag/Heute `DINNER`).
   - *Ablauf & Automatismen:*
     - Suche (Name, Zutat, Tag), Multi-Tag-Filter-Chips, Sortier-Chip („Lange nicht gegessen“ vs. „A–Z“). Gerichte mit gesetztem `cravedBy` werden immer zuerst einsortiert (`craved + others`).
     - **Zufallswürfel:** Wählt zufällig aus den Top 5 am längsten nicht gegessenen gefilterten Gerichten (vermeidet direkte Wiederholung) und zeigt eine Vorschlagskarte mit „Neu“ und „Planen“.
     - **„Für 2 Tage kochen“:** Switch plant das Gericht am Folgetag automatisch als Reste-Slot (`isLeftover = true`, `portionMultiplier = 1.0`). Zielslot-Regel (`resolveNextDayLeftoverSlot`): Werktags `DINNER`, am Wochenende `LUNCH`, sofern frei, sonst `DINNER`.
     - **Portions-Auswahl:** `1×`, `1,5×`, `2×` für die Einkaufsliste.
     - **Inline-Neuanlage:** Button „„<Query>“ neu anlegen“ bzw. „Neu anlegen“ öffnet `DishFormFields` direkt im Sheet und speichert + plant in einem Schritt (mit Snackbar-Bestätigung).
   - *Automatismus `lastEatenDate`:* Beim Einplanen auf ein Datum `<= LocalDate.now()` wird `dish.lastEatenDate` automatisch aktualisiert, falls bisher `null` oder älter als das geplante Datum.
4. **2-Tap Day-Swap mit Undo:**
   - *Auslöser:* Swap-Icon (`SwapVert`) an einer Tageskarte oder in `DayPagerView`.
   - *Ablauf:* Erster Tap wählt den Quell-Tag und blendet `SwapModeBanner` ein; zweiter Tap auf anderen Tag tauscht (`SwapDayPlansUseCase`): Wochenende↔Wochenende tauscht alle 3 Slots, Werktag↔Werktag tauscht `DINNER`, Werktag↔Wochenende tauscht nur `DINNER` (Frühstück/Mittag am Wochenende bleiben erhalten). Haptisches Feedback + Snackbar mit Aktion „Rückgängig“ (`restoreDayPlans`).
5. **Slot entfernen mit Undo:**
   - *Auslöser:* „Entfernen“ in `NestedIngredientsCard`. Löscht den Slot (bzw. das DayPlan-Dokument bei letztem Slot) und bietet per Snackbar „Rückgängig“ (`restoreDayPlan`).
6. **Magic Week (`MagicWeekBottomSheet`, `GenerateMagicWeekUseCase`):**
   - *Auslöser:* „Magic“-Chip in `WeekSummaryActionsRow`.
   - *Ablauf & Heuristik:* Füllt ausschließlich leere Slots der aktuell gewählten Woche, ohne bereits in der Woche geplante Gerichte zu wiederholen (solange ungenutzte Gerichte existieren). Scoring berücksichtigt: Tage seit `lastEatenDate` (max. 45 Punkte; `null` = 35), Partner-Cravings (`+24 + 6 * size`), Frühstücks-Matching (`+45` / `-15` / `-25`), Werktags-Schnelligkeit (`Tag "Schnell"` oder `prepTimeMinutes <= 25` `+12`), Wochenend-Tag (`+14`), Kategorie-Abwechslung zum Vortages-Abendessen (`-12`) sowie Zufalls-Jitter (`0..10`), und wählt zufällig aus den Top 3.
   - Optionaler Switch **„Meal-Prep & Reste einplanen“**: Plant bis zu 2 Werktags-Abendessen mit Tag `Meal-Prep` oder `One-Pot` automatisch für 2 Tage vor (sofern Folgetag-Zielslot frei).
   - Einzelne Slots lassen sich per Refresh-Icon neu würfeln (`rerollSlot`), alle Vorschläge per „Neu würfeln“ regenerieren und per „Woche übernehmen (N)“ via Firestore-Batch einplanen.
7. **Woche kopieren:**
   - *Auslöser:* „Kopieren“-Chip → Dropdown „In nächste Woche kopieren“ oder „Aus Vorwoche übernehmen“.
   - *Ablauf:* Kopiert ausschließlich in **leere** Ziel-Slots der Zielwoche (unter Berücksichtigung von Werktag/Wochenende-Slot-Regeln) und meldet die Anzahl per Snackbar.

### Workflow C: Kochmodus (`CookingModeDialog`)
- *Auslöser:* „Kochen“-Button in `NestedIngredientsCard`, im Hero-Banner von `DayPagerView` oder Play-Icon auf einer `DishDatabaseCard`.
- *Ablauf & Automatismen:*
  - Aktiviert `WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON` über `DisposableEffect`, solange der Dialog offen ist.
  - Bietet lokale Portionsskalierung (`0,5×`, `1×`, `1,5×`, `2×`), abhakbare Zutatenliste (lokaler Session-State, mit Food-Emojis), und abhakbare Zubereitungsschritte (Split per Leerzeilen oder Zeilenumbrüchen).
  - **Automatische Timer-Erkennung:** Parst `instructions` per Regex auf Minuten (`min`, `minute`, `minuten`) und Stunden (`std`, `stunde`, `stunden`) im Bereich 1–240 Min. bzw. 1–6 Std. und ergänzt `prepTimeMinutes`. Pro erkanntem Wert erscheinen zwei Buttons: In-App-Countdown-Timer (mit Play/Pause, Reset, Schließen und `LinearProgressIndicator`) sowie „Uhr (Xm)“ zum Starten eines System-Timers via `AlarmClock.ACTION_SET_TIMER`.
  - Top-Bar bietet bei gesetzter `recipeUrl` Browser-Öffnen (`OpenInNew`) und direktes Wechseln in den Rezept-Editor (`Edit`).

### Workflow D: Einkaufsliste (`ShoppingScreen`, `ShoppingViewModel`)
1. **Automatische Wochen-Aggregation (`AggregateShoppingListUseCase`):**
   - *Auslöser:* Jede Änderung an `dayPlans`, `dishes`, `selectedWeekStart`, `checkedKeysByWeek`, `pantryKeys`, `manualItems` oder Filter-Einstellungen.
   - *Ablauf:*
     - Iteriert über Mo–So der gewählten Woche (bei aktivem „Ab heute“ in der aktuellen Woche werden Tage `< today` übersprungen).
     - Überspringt Slots mit `isLeftover == true`, damit Reste-Tage keine doppelten Zutaten erzeugen.
     - Skaliert alle Mengen mit `mealSlot.portionMultiplier`.
     - Normalisiert Zutatennamen über `IngredientNameNormalizer` (ca. 40 deutsche Singular→Plural-Mappings wie `tomate -> tomaten`, `ei -> eier`) und fasst gleiche Zutaten zusammen (inkl. Quellenliste `sourceDishNames`).
     - Summiert konvertierbare Einheiten (`g`/`kg` ab 1000 g als `kg`, `ml`/`l` ab 1000 ml als `l`) sowie identische Einheiten inkl. Dezimal-/Bruch-Parsing (`0,5`, `1/2`), fällt bei nicht-numerischen Angaben auf `" + "`-Konkatenation zurück.
     - Ordnet jede Zutat einer von 5 Supermarkt-Kategorien (`IngredientCategoryMapper`) und einem von ~240 Food-Emojis (`IngredientIconMapper`) zu.
2. **Abhaken, Vorrat & manuelle Artikel:**
   - *1-Tap / Checkbox:* Toggelt den Abhak-Status pro Woche (`checkedKeysByWeek[weekStart]`) bzw. `isChecked` bei manuellen Artikeln (mit haptischem Feedback).
   - *Swipe-Gesten (`SwipeToDismissBox`):**
     - Zutat aus Gericht: Rechtswisch (`StartToEnd`) → Vorrat-Status (`isAtHome`) toggeln; Linkswisch (`EndToStart`) → abhaken.
     - Manueller Artikel: Rechtswisch → abhaken; Linkswisch → endgültig löschen.
   - *Vorrat-Verwaltung:* Haus-Icon auf jeder Rezeptzutat toggelt `pantryKeys` haushaltsweit; Filter-Chip „Vorrat ausgeblendet / anzeigen (N)“ steuert die Sektion „Zuhause vorhanden“.
   - *Manuelle Extras:* Smart-Paste-Textfeld parst kommagetrennte/mehrzeilige Eingaben inkl. Mengen/Einheiten (`IngredientParser`) und merkt sich bis zu 12 `recentManualExtras`. Darunter bis zu 8 `quickExtraSuggestions`-Chips (Kombination aus `recentManualExtras` + Defaults `Hafermilch, Bananen, Brot, Kaffee, Butter, Eier`, gefiltert gegen bereits offene Artikel).
   - *Erledigte zurücksetzen:* Button „Zurücksetzen“ löscht alle abgehakten Keys der aktuellen Woche und alle abgehakten manuellen Items; Snackbar bietet „Rückgängig“ (`restoreShoppingSnapshot`).
3. **Supermarkt-Reihenfolge & Teilen:**
   - Reorder-Icon öffnet `CategoryOrderBottomSheet` (Hoch/Runter-Pfeile pro Kategorie, „Standard“-Reset, lokal in DataStore gespeichert).
   - Share-Icon formatiert alle offenen Artikel (`ShoppingListFormatter.formatAsShareText`) mit Kategorie-Überschriften, Emojis und `☐`-Checkboxen für den Android Share-Sheet (`ACTION_SEND`).
   - Bottom-Navigation-Badge am „Einkauf“-Tab zeigt `shoppingState.openCount` an, solange `> 0`.

### Workflow E: Gerichte-Datenbank, Medien, URL-Import & Kühlschrank-Match (`DishesScreen`, `DishesViewModel`)
1. **Filtern, Sortieren & Craving:**
   - Freitextsuche über Name, Tags und Zutaten (`FilterSortDishesUseCase`), Multi-Tag-Filter (UND-verknüpft), Sortier-Toggle („Lange nicht gegessen“ mit `null` zuerst vs. „A–Z“ mit deutschem `Collator`).
   - Herz-Icon auf jeder Karte (`toggleDishCraving`) speichert/entfernt `uid -> initials` im Feld `cravedBy` für beide Haushaltsmitglieder.
2. **Kühlschrank-Match-Modus („Kühlschrank“-Chip):**
   - Blendet ein Panel ein mit Freitext-Zutateneingabe (komma-/semikolon-/zeilengetrennt), „Leeren“-Button, Toggle „Vorräte zählen“ (`includePantryInFridge`, Standard `true`) sowie bis zu 14 häufigsten Nicht-Basis-Zutaten aus der Datenbank als Schnell-Chips.
   - `FridgeMatchUseCase` berechnet Trefferquote (exakte Keys oder Substring-Match bei ≥ 3 Zeichen; ignoriert bei aktivem `includePantry` `isBasic`-Zutaten), sortiert nach `matchRatio` absteigend und zeigt pro passendem Gericht ein Badge (`"X/Y Zutaten da · Alles da!"` bzw. `"fehlt: ..."`).
3. **Gericht-Editor (`DishEditorBottomSheet` / `DishFormFields`):**
   - *Medien:* Foto aufnehmen (`ActivityResultContracts.TakePicture` via `FileProvider`), Galerie (`PickVisualMedia.ImageOnly`), oder **KI-Bild generieren** (`AiDishImageGenerator.generateDishImageBase64` über `https://image.pollinations.ai/prompt/...?width=384&height=384&nologo=true`, inkl. Übersetzung von 36 deutschen Zutaten-Keywords ins Englische). Alle Bilder werden in `DishImageProcessor` auf max. 320 px (Fallback 240 px) und WebP-Base64 ≤ 34,5 KB komprimiert. Ohne Foto wird eine von 8 `DishCategory`-Vektor-Gradient-Illustrationen angezeigt (automatisch abgeleitet oder manuell per Chip gewählt).
   - *Rezept-URL-Import (`RecipeUrlImporter`):* Funktioniert manuell über URL-Feld + „Import“-Button **sowie automatisch per Android Share-Intent (`ACTION_SEND` `text/plain`)** aus Browser/Apps, der direkt in den Tab `DISHES` springt und den Editor mit `initialImportUrl` öffnet. Lädt HTML herunter, extrahiert `<script type="application/ld+json">` mit `@type: "Recipe"` (auch verschachtelt in `@graph` oder Arrays), übernimmt Name, Zutaten (per `IngredientParser`), Schritte, Zeiten (`ISO-8601 Duration`), Kalorien, Protein und lädt/komprimiert das Rezeptbild. Fehlende/nicht-leere Felder des Nutzers werden dabei nicht überschrieben; Fehler erscheinen inline.
   - *Zutaten-Eingabe & Kategorisierung:* Smart-Paste oder Einzel-Eingabe (Name + optional Menge/Einheit + „Vorrat“-Checkbox). Tippen auf einen vorhandenen Zutaten-Chip öffnet ein Dropdown zur manuellen Änderung der `IngredientCategory`. Beim Speichern eines Gerichts mit `isBasic`-Zutaten werden diese automatisch in `shopping_state/current.pantryKeys` ergänzt (`FirestoreMealRepository.upsertDish`).
   - *Löschen:* Bei bestehenden Gerichten Button „Löschen“ mit `AlertDialog`-Bestätigung; löscht das Gericht und entfernt alle Referenzen daraus aus sämtlichen `meal_plans`-Dokumenten in einem Firestore-Batch.
4. **Direkt-Einplanen & Kochen aus der Datenbank:**
   - Play-Icon startet `CookingModeDialog`; „Einplanen“-Button öffnet `ScheduleDishBottomSheet` zur direkten Zuweisung auf einen beliebigen Slot der aktuell gewählten Woche (inkl. „Für 2 Tage kochen“ und Portionsfaktor).

### Workflow F: Einstellungen, Erinnerungen, Starterpaket & In-App-Updater
1. **Theme & Dynamic Color (`SettingsScreen`):** Drei Theme-Karten (`Systemstandard`, `Hell`, `Dunkel (OLED)`) und Dynamic-Color-Switch (nur ab Android 12 / API 31 aktiv).
2. **Tägliche Koch-Erinnerung (`MealReminderScheduler`, `MealReminderWorker`):**
   - Switch prüft ab Android 13 (`TIRAMISU`) die Laufzeitberechtigung `POST_NOTIFICATIONS` und fragt sie bei Bedarf an. Bei Aktivierung wählbare Zeit-Presets: `15:30`, `16:30` (Standard), `17:30`, `18:00` Uhr.
   - `MealReminderWorker` liest offline aus `LocalMealCache.widgetSnapshotFlow`: Sendet Notification `1001` („Heute Abend: …“ mit Zubereitungszeit und Top-Zutaten), falls heute ein Abendessen geplant ist, sowie sonntags Notification `1002` („Wochenplan für nächste Woche“), falls in der Folgewoche mindestens 3 Werktage ungeplant sind. Plant danach automatisch den nächsten Tag ein.
3. **Gerichte-Starterpaket:** Button „Beispielgerichte importieren“ + Bestätigungsdialog lädt bis zu 10 vordefinierte Gerichte (`MockSeedData`), deren Basis-Vorräte und – sofern `dayPlans` komplett leer ist – einen Beispiel-Wochenplan nach Firestore. Bereits vorhandene Gerichte (anhand ID) bleiben erhalten.
4. **OTA In-App-Updater (`AppUpdateViewModel`, `AppUpdateManager`):**
   - *Auslöser:* Einmalig pro Login-Session beim Wechsel auf `Authenticated`.
   - *Ablauf:* Liest Firestore `households/shared_household/config/app_release`. Ist `latestVersionCode > BuildConfig.VERSION_CODE`, erscheint im `PlannerScreen` ganz oben das `UpdateAvailableBanner`. Klick auf „Aktualisieren“ lädt das APK mit Prozent-Fortschritt in `cacheDir/updates/release.apk` und öffnet den Android-Paketinstaller via `FileProvider`. Alte `.apk`/`.part`-Dateien werden bei App-Start (`MealPlannerApplication.onCreate`) bereinigt.

### Workflow G: Jetpack-Glance-Homescreen-Widgets
1. **`MealPlannerWidget` („Wochenplan Heute“):** Zeigt werktags das Abendessen (mit Thumbnail-WebP, Zubereitungszeit, bis zu 3 Tags, bis zu 4 Nicht-Basis-Zutaten) und am Wochenende alle 3 Slots (`Frühstück`, `Mittag`, `Abend`). Enthält interaktive `‹` / `›`-Buttons zum Tageswechsel (`-7` bis `+14` Tage, gespeichert pro Widget im Glance-Preferences-State mit automatischem Tages-Reset über `ANCHOR_DATE_KEY`), Datums-Tap zum Sprung auf „Heute“, Refresh-Button (`RefreshWidgetsAction`) und Tippen auf den Inhalt zum Öffnen der App.
2. **`WeeklyOverviewWidget` („Wochenplan Übersicht“):** Kompakte 7-Tage-Ansicht (Mo–So) der aktuellen Kalenderwoche (`KW X`), hebt heutigen Tag mit `primaryContainer` hervor, zeigt werktags das Abendessen und am Wochenende alle geplanten Slots mit `·` getrennt. Refresh-Button + Tippen zum App-Start.
3. **`ShoppingListWidget` („Einkaufsliste“):** Zeigt `Einkauf (N)` und bis zu 15 offene, nicht im Vorrat befindliche Artikel der aktuellen Woche in einer `LazyColumn`. Tippen auf einen Artikel hakt ihn **optimistisch sofort** im lokalen `LocalMealCache` ab und persistiert anschließend in Firestore (inkl. Re-Sync). Enthält zudem `+`-Button (öffnet direkt Tab `SHOPPING` mit Fokus auf dem manuellen Eingabefeld) und Refresh-Button.

---

## 4. UI/UX- & Navigations-Inventar (Screen für Screen)

### Gesamte Navigationsstruktur
- **Top-Level Auth-Gate (`MainActivity`):**
  1. `AuthGateUiState.Loading` → Zentrierter `CircularProgressIndicator` auf `background`.
  2. `AuthGateUiState.SignedOut` → `LoginScreen`.
  3. `AuthGateUiState.AccessDenied` → `AccessDeniedScreen`.
  4. `AuthGateUiState.Authenticated` → `MealPlannerApp`.
- **App-Routing (`AppDestination`-Enum in `MealPlannerApp.kt`):**
  - **Startdestination:** `AppDestination.PLANNER` (`"Wochenplan"`).
  - **Bottom Navigation Bar (`NavigationBar`):** 3 primäre Tabs – `PLANNER` („Planer“), `SHOPPING` („Einkauf“ mit numerischem `Badge` bei `openCount > 0`), `DISHES` („Gerichte“). Wird auf `SETTINGS` ausgeblendet.
  - **Sekundär-Screen:** `AppDestination.SETTINGS` („Einstellungen“), erreichbar über das Zahnrad-Icon rechts im `ColoredAppHeader`. Rückkehr über Header-Zurück-Pfeil oder System-Back (`BackHandler` springt auf `lastPrimaryTab`).
  - **Header-Architektur:** `ColoredAppHeader` auf einer Edge-to-Edge-Fläche (`headerColor`), unterhalb davon eine `Surface` mit `RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)`. Im Tab `PLANNER` kollabiert der `ColoredAppHeader` inkl. `WeekHeaderBar` beim Scrollen dynamisch über `TopAppBarDefaults.enterAlwaysScrollBehavior` + `Modifier.collapsingHeader`.
  - **Eingehende Intents (`MainActivity.handleIncomingIntent`):**
    - `ACTION_SEND` (`text/plain`) mit URL → Tab `DISHES`, öffnet `DishEditorBottomSheet` und startet JSON-LD-Import.
    - `EXTRA_START_TAB` (`"SHOPPING"`, etc.) + optional `EXTRA_FOCUS_MANUAL_ADD` (`Boolean`) → wechselt zum Tab und fokussiert das manuelle Eingabefeld (genutzt vom `+`-Button des `ShoppingListWidget`).
- **Übersicht der Modal Bottom Sheets (5) & Dialoge (4):**
  - Bottom Sheets: `SmartAddBottomSheet`, `MagicWeekBottomSheet`, `CategoryOrderBottomSheet`, `DishEditorBottomSheet`, `ScheduleDishBottomSheet`.
  - Dialoge: `CookingModeDialog` (Fullscreen), `DishImageLightboxDialog`, Lösch-Bestätigungs-`AlertDialog` (in `DishEditorBottomSheet`), Starterpaket-Import-`AlertDialog` (in `SettingsScreen`).

---

### Screen 1: `LoginScreen` (`ui/auth/LoginScreen.kt`)
- **Zweck:** Authentifizierung via Google Credential Manager vor Zugriff auf Haushaltsdaten.
- **Layout & UI-Komponenten:** Zentrierte `Column` (`padding = 24.dp`) auf `background`: 84-dp-Kreis-Badge mit `RestaurantMenu`-Icon (`primaryContainer`), Titel „MealPlanner“ (`headlineMedium`), Untertitel (`bodyLarge`), abgerundete Karte (`surfaceContainerLow`, `24.dp`) mit Infotext und vollbreitem `Button` (`CircleShape`, `52.dp` hoch, „Mit Google anmelden“ bzw. Spinner + „Anmeldung läuft…“), darunter animierte Fehlerkarte (`errorContainer`).
- **Interaktionen:** Tap auf „Mit Google anmelden“ (`enabled = !isSigningIn`).

### Screen 2: `AccessDeniedScreen` (`ui/auth/AccessDeniedScreen.kt`)
- **Zweck:** Abweisung nicht gewhitelisteter Google-Konten nach Firestore `PERMISSION_DENIED`.
- **Layout & UI-Komponenten:** Zentrierte `Column`: 80-dp-Kreis mit `LockPerson`-Icon (`errorContainer`), Überschrift „Kein Zugriff auf den Haushalt“, Infokarte (`surfaceContainerLow`) mit Account-Chip (`email`/`displayName`/`uid`), Fehlermeldung und Whitelist-Hinweis, vollbreiter `Button` („Konto wechseln / Abmelden“, `50.dp`), `FilledTonalButton` („Erneut prüfen“, `48.dp`).
- **Interaktionen:** Konto-Wechsel/Abmelden; Erneut prüfen.

### Screen 3: `PlannerScreen` (`ui/planner/PlannerScreen.kt` & `DayPagerView.kt`)
- **Zweck:** Zentrale Wochen- und Tagesplanung inkl. Reste-Planung, Tages-Tausch, Magic-Week-Generator und OTA-Update-Banner.
- **Layout & UI-Komponenten:**
  - *ColoredAppHeader (in `MealPlannerApp`):* Titel „Wochenplan“, Zahnrad-Icon, `HeaderSegmentedToggle` („Woche“ / „Tag“).
  - *Banner-Bereich:* `AnimatedVisibility` für `UpdateAvailableBanner` (Fortschrittsbalken, Versionsnummer, Release Notes, „Aktualisieren“/„Installieren“/„Erneut“, Schließen) und `SwapModeBanner` („<Tag> gewählt — Ziel-Tag antippen“ + „Abbrechen“).
  - *Kollabierende Kopfzeile:* `WeekHeaderBar` (`‹`, `KW X · <Datum>`, optional „Heute“-Chip, `›`).
  - *Nur in Wochenansicht:* `WeekSummaryActionsRow` (`X/7 Tage geplant · Ø Xm`, „Magic“-Chip mit `AutoAwesome`-Icon, „Kopieren“-Chip mit Dropdown).
  - *Wochenansicht (`WeekOverviewContent`):* `LazyColumn` (Bottom-Padding `96.dp` wegen FAB) mit 7 Karten:
    - Werktags (`WeekdayCompactCard`, `24.dp`): `WeekdayPillBadge` (`42.dp`, Wochentag + Tagzahl), optional `DishThumbnail` (`64.dp`), Gerichtname (ggf. `"Reste: …"`), `DishStatusMiniIcons` (Meal-Prep-Box / Uhr `<= 20 Min.`), `PartnerInitialsPill`, bis zu 3 `PastelTagChip`s, `DishMetaBadgesRow` (`1,5×`, `⏱ Xm`, `Xg P`, Craving-Herz), Swap-Icon, Chevron bzw. `+`-Icon bei leerem Slot. Ausgeklappt: `NestedIngredientsCard` (Portionen `1×/1,5×/2×`, optional Link-Chip, Zutatenliste mit Emojis & Vorrat-Icon, Buttons `Kochen`, `Rezept`, `Ändern`, `Entfernen`). Vergangene Tage der aktuellen Woche haben `alpha = 0.6f`.
    - Wochenende (`WeekendMultiSlotCard`, `24.dp`): Links `WeekdayPillBadge` + Swap-Icon. Rechts: falls komplett ungeplant 3 nebeneinanderliegende Slot-Pills (`Frühstück` in `primaryContainer`, `Mittag` in `secondaryContainer`, `Abend` in `tertiaryContainer`); sobald mindestens 1 Slot geplant ist, 3 gestapelte `WeekendPlannedSlotPill`s (jeweils mit `40.dp`-Thumbnail, Slot-Chip, Mini-Icons, Partner-Initialen, 1-zeiligem Titel bzw. `+ Hinzufügen`, Chevron und `NestedIngredientsCard`).
  - *Tagesansicht (`DayPagerView`):* Obere 7-Tage-Wochentagsleiste (Mo–So-Pills), darunter `HorizontalPager` mit je einer `LazyColumn` pro Tag: Tages-Überschrift (`headlineMedium`), Untertitel (`Wochenende` / `Abendessen`), „Tauschen“-`FilledTonalButton`, gefolgt von `DaySlotDetailCard`s (Hero-Banner `164.dp` mit Gradient-Overlay, Slot-Badge, `PartnerInitialsPill`, „Kochen“-Pill, Titel + Chevron unten im Bild, Tags + `DishMetaBadgesRow` inkl. Kalorien, `NestedIngredientsCard` standardmäßig aufgeklappt). Leere Slots als kompakte Karte mit „Noch nichts geplant“ + „Planen“-Pill.
  - *Overlay:* `ExtendedFloatingActionButton` (`CircleShape`, „+ Gericht“) unten rechts.
  - *Sub-Modals:* `SmartAddBottomSheet` (Suche, Zufallswürfel, „Für 2 Tage kochen“-Switch, Portionen-Leiste, Sortier-/Tag-Filter, Vorschlags-Banner, Dish-Liste mit Craving-Herz, Inline-Neuanlage), `MagicWeekBottomSheet` (Reste-Switch, Vorschlags-Liste mit Einzel-Reroll, „Neu würfeln“, „Woche übernehmen“), `DishImageLightboxDialog` (1:1-Vollansicht des Fotos/Banners + Nährwert-/Zeit-Badges), `CookingModeDialog`, `DishEditorBottomSheet`.
- **Interaktionen & Gesten:** Horizontaler Wisch im `DayPagerView`-`HorizontalPager`, Tap auf Karten/Slots (Accordion auf/zu bzw. Smart-Add), 2-Tap Day-Swap mit Haptik, Tippen auf Hero-Bild öffnet Lightbox, Scrollen kollabiert den Header.

### Screen 4: `ShoppingScreen` (`ui/shopping/ShoppingScreen.kt`)
- **Zweck:** Automatisch aggregierte, kategorisierte Wochen-Einkaufsliste inkl. Vorrats- und Extra-Artikel-Verwaltung.
- **Layout & UI-Komponenten:**
  - *Einzige `LazyColumn` (`contentPadding` bottom `24.dp`):*
    1. **Header-Karte (`24.dp`, `surfaceContainer`):** Wochen-Switcher (`‹`, `KW X · …`, Zähler `X offen · Y/Z erledigt` bzw. `Alles eingekauft`, `›`), optional „Heute“-Chip, Reorder-Icon (`CategoryOrderBottomSheet`), Share-Icon, animierter `LinearProgressIndicator`, Filter-Chips („Ab heute“ in aktueller Woche, „Vorrat ausgeblendet/anzeigen (N)“).
    2. **Smart-Eingabe:** `OutlinedTextField` (`CircleShape`, „Extra z. B. 2 l Hafermilch, Bananen“) + `+`-`FilledTonalIconButton`, darunter `LazyRow` mit bis zu 8 Quick-Extra-Chips (`+ Hafermilch`, etc.).
    3. **Status-Karten / Einkaufs-Sektionen:**
       - *Empty State:* Wenn `open`, `checked` und `pantry` leer sind → Karte „Noch keine Zutaten für diese Woche“.
       - *All-Done State:* Wenn nur `openToBuyItems` leer → `primaryContainer`-Karte „Alle benötigten Zutaten sind erledigt oder zuhause vorhanden.“
       - *Offene Kategorien:* Einklappbare Kategorie-Header (Emoji + Label + Anzahl + Pfeil), darunter `SwipeableShoppingRow`s (`ShoppingItemRow`: `Checkbox`, `34.dp`-Emoji-Box, Name, Mengen-Badge-Chip, Quellgerichte, Vorrat-Haus-Icon bzw. `Close`-Icon bei manuellen Artikeln).
       - *Vorrat-Sektion (optional wenn `!hidePantryItems`):* Nicht-swipebare `ShoppingItemRow`s.
       - *Erledigt-Sektion:* Header „Erledigt (N)“ + „Zurücksetzen“-`TextButton`, darunter abgehakte `ShoppingItemRow`s mit durchgestrichenem Text.
  - *Sub-Modal:* `CategoryOrderBottomSheet` (Liste der 5 `IngredientCategory`-Einträge mit Hoch-/Runter-Pfeilen, „Standard“-Reset, „Reihenfolge speichern“).
- **Interaktionen & Gesten:** 1-Tap/Checkbox mit Haptik (`TextHandleMove`), Rechts-/Linkswisch über `SwipeToDismissBox` (mit farbigem Hintergrund `secondaryContainer` / `primaryContainer` / `errorContainer`), Kategorie-Header-Tap zum Ein-/Ausklappen, Tastatur-`ImeAction.Done` zum Hinzufügen.

### Screen 5: `DishesScreen` (`ui/dishes/DishesScreen.kt` & `DishEditorBottomSheet.kt`)
- **Zweck:** Durchsuchen, Filtern, Pflegen und Einplanen der gesamten Gerichte-Datenbank inkl. Kühlschrank-Suche.
- **Layout & UI-Komponenten:**
  - *Suchfeld (`CircleShape`):* „Gerichte, Zutaten oder Tags filtern…“ mit Löschen-`X`.
  - *Filter-`LazyRow`:* „Kühlschrank“-Chip (mit Zähler), Sortier-Chip („Lange nicht gegessen“ / „A–Z“), dynamische Tag-Chips (`availableTags`).
  - *Kühlschrank-Match-Panel (`AnimatedVisibility`):* Karte (`surfaceContainer`, `22.dp`) mit „Leeren“-Button, Zutaten-Input + `+`-Button, `FlowRow` aus „Vorräte zählen“-Chip + ausgewählten und Top-14-Zutaten-Chips.
  - *Gerichte-Liste (`LazyColumn`, bottom `96.dp`):* `DishDatabaseCard`s (`surfaceContainerLow`, `24.dp`) mit `64.dp`-Thumbnail, Name, Craving-Herz (`Favorite`/`FavoriteBorder`), „Zuletzt gegessen“-Pill, `PastelTagChip`s, `DishMetaBadgesRow` (inkl. Kalorien), optionalem Kühlschrank-Match-Badge (`X/Y Zutaten da · fehlt: ...`), 2-zeiliger Zutaten-Vorschau, Play-Icon (Kochmodus) und „Einplanen“-`TextButton`.
  - *Overlay:* `ExtendedFloatingActionButton` („+ Gericht“) unten rechts.
  - *Sub-Modals:* `DishEditorBottomSheet` (Foto/Galerie/KI-Bild + 8 Kategorie-Illustrationen, Name, Rezept-URL + Import-Button, Tag-Presets, Zeit/kcal/Protein, Zubereitung, Smart-Paste-Zutaten inkl. Kategorie-Dropdown & Vorrat-Checkbox, Löschen-Dialog), `ScheduleDishBottomSheet` (2-Tage-Switch, Portionen `1×/1,5×/2×`, 7 Tage der aktuellen Woche mit Slot-Chips), `CookingModeDialog`.
- **Interaktionen & Gesten:** Karten-Tap öffnet Editor; Herz-Tap toggelt Craving; Play-Tap startet Kochmodus; „Einplanen“ öffnet Slot-Auswahl. *(Hinweis: Kein eigener Empty-State in der `LazyColumn` bei 0 Treffern.)*

### Screen 6: `CookingModeDialog` (`ui/cooking/CookingModeSheet.kt`)
- **Zweck:** Ablenkungsfreier Fullscreen-Kochmodus mit aktivem Bildschirm (`FLAG_KEEP_SCREEN_ON`).
- **Layout & UI-Komponenten:** Fullscreen-`Dialog` (`usePlatformDefaultWidth = false`, `decorFitsSystemWindows = false`) mit Status-/NavBar-Padding:
  - *Top Bar:* `44.dp`-Thumbnail, Label „Kochmodus“ + Gerichtname, optional `OpenInNew`-Icon (Browser), `Edit`-Icon, `Close`-Icon.
  - *Animierte Timer-Leiste (`AnimatedVisibility`):* Countdown `MM:SS` bzw. „Timer abgelaufen!“, Play/Pause, Reset, Close, `LinearProgressIndicator`.
  - *`LazyColumn`:* `DishMetaBadgesRow` (inkl. Kalorien), Portions-Pills (`0,5×`, `1×`, `1,5×`, `2×`), optional „Schnell-Timer“-Karte (Buttons für In-App-Timer + System-Uhr-App pro erkannter Dauer), abhakbare Zutaten-Karten (`Checkbox` + Emoji + skalierte Menge), Zubereitungsschritte als abhakbare Karten (`CheckCircle`/`RadioButtonUnchecked`) bzw. Empty-Card mit Button „Schritte ergänzen“.

### Screen 7: `SettingsScreen` (`ui/settings/SettingsScreen.kt`)
- **Zweck:** Account-/Sync-Übersicht, Theme-Konfiguration, Erinnerungs-Steuerung und Starterpaket-Import.
- **Layout & UI-Komponenten:** `LazyColumn` mit 5 Sektionen:
  1. **Konto & Echtzeit-Sync:** Account-Karte mit `AccountCircle`, Name, E-Mail, Sync-Status (`CloudDone` + `modeLabel`), „Abmelden“-`FilledTonalButton`.
  2. **Design & Theme:** 3 Auswahlkarten mit `RadioButton` (`Systemstandard`, `Hell`, `Dunkel (OLED)`) + Karte „Material You Dynamic Color“ mit `Switch`.
  3. **Erinnerungen:** Karte „Tägliche Koch-Erinnerung“ mit `Switch`; im aktivierten Zustand 4 `PillFilterChip`-Zeit-Presets (`15:30`, `16:30`, `17:30`, `18:00 Uhr`).
  4. **Gerichte-Starterpaket:** Zeigt aktuelle Gericht-Anzahl und Button „Beispielgerichte importieren“ (öffnet Bestätigungs-`AlertDialog`).
  5. **Pixel Homescreen-Widgets:** Rein informative Statuskarte zu den 3 verfügbaren Glance-Widgets.

### Homescreen-Widgets (`widget/`)
1. **`MealPlannerWidget`** (`res/xml/meal_planner_widget_info.xml`: `minWidth = 250dp`, `minHeight = 110dp`, `4×2` Zellen, `horizontal|vertical` resizable):
   - Header: `‹`-Button, zentrierter Datums-Button („Heute/Morgen/Gestern · <Tag>“, Tap springt auf Heute), `›`-Button, Refresh-Icon-Button.
   - Body (Tap startet `MainActivity`): Werktags Karte mit optionalem `62.dp`/`48.dp`-Thumbnail (abhängig von `size.height >= 120.dp`), Gerichtname, Meta-Zeile (`⏱ Xm · Tags`), Top-4-Zutaten (bei `height >= 120.dp`). Am Wochenende 3 `WeekendSlotRow`s (`Frühstück`, `Mittag`, `Abend`, leer = `"Offen"`). Leerer Tag: `"Noch nichts geplant – tippen zum Planen"`.
2. **`WeeklyOverviewWidget`** (`weekly_overview_widget_info.xml`: `minWidth = 250dp`, `minHeight = 180dp`, `4×3` Zellen, `horizontal|vertical` resizable):
   - Header: `"Wochenplan · KW X"` + Refresh-Button.
   - Body: 7 `CompactWeekRow`s (Mo–So) mit 2-Buchstaben-Kürzel + komprimiertem Tagesgericht (`·`-getrennt am Wochenende, `"Offen"` wenn leer). Heutiger Tag in `primaryContainer`.
3. **`ShoppingListWidget`** (`shopping_widget_info.xml`: `minWidth = 220dp`, `minHeight = 160dp`, `4×3` Zellen, `horizontal|vertical` resizable):
   - Header: `"Einkauf (N)"` (öffnet Tab `SHOPPING`), `+`-Button (öffnet Tab `SHOPPING` mit Fokus auf Manual-Input), Refresh-Button.
   - Body: `LazyColumn` mit bis zu 15 `ShoppingWidgetItemRow`s (`☐`, Emoji + Name, Mengen-Badge). Tap hakt Artikel optimistisch ab. Leerzustand: `"Alles eingekauft ✓"`.

### Design-System (`ui/theme/`, `ui/common/DishVisuals.kt`)
- **Theme-Engine:** `MaterialExpressiveTheme` (`ExperimentalMaterial3ExpressiveApi`) mit `MotionScheme.expressive()`.
- **Modi:** `SYSTEM`, `LIGHT`, `DARK_OLED`. Ab Android 12 (`Build.VERSION_CODES.S`) wird bei `useDynamicColor = true` `dynamicLightColorScheme` / `dynamicDarkColorScheme` genutzt; im `DARK_OLED`-Modus werden darüber `oledDarkColorScheme`-Flächen gelegt (`background`/`surface`/`surfaceContainerLowest = #000000`, Karten `#141716`–`#262B29`).
- **Fallback-Paletten (`Color.kt`):**
  - Light (Salbei/Creme): `primary = #566B43`, `primaryContainer = #CBD8B6`, `secondary = #6B6D4E`, `tertiary = #6F5B7A`, `background = #FAF8F0`, `surfaceContainerLowest = #FFFFFF`, `surfaceContainerLow = #F0EFE4`, `surfaceContainer = #E8E6D8`.
  - Dark: `primary = #BDD4B0`, `primaryContainer = #2B3B2B`, `background = #0B0D0C`, `surfaceContainerLow = #141716`, `surfaceContainer = #191D1B`.
- **Header- & Pill-Farblogik (`Theme.kt`):**
  - `resolveAppHeaderColors()`: Bei aktivem Dynamic Color im Light-Mode `primary` / `onPrimary`, im Dark-Mode `surfaceContainerHigh` / `onSurface`; ohne Dynamic Color `FoodHeaderLight (#7CB342)` bzw. `FoodHeaderDarkOled (#1B3320)` mit `Color.White`. `MainActivity` passt Statusbar-Icon-Helligkeit dynamisch per `headerBg.luminance() < 0.5f` an.
  - `resolveDayPillColors()`: Nutzt `primary`/`primaryContainer` bei Dynamic Color bzw. `DayPillLight (#7CB342)` / `DayPillDark (#2E5A36)` bei statischem Theme.
- **Kategorie- & Tag-Farben (`DishVisuals.kt`):** 8 pastellige/dunkle Zweifarben-Gradienten für leere Gerichtbilder (`DishCategory`) sowie vordefinierte Pastell-Chips (`PastelTagChip`) für `"Schnell"`, `"High-Protein"`, `"Meal-Prep"`, `"Vegetarisch"`, `"One-Pot"`, `"Wochenende"`, `"Low-Carb"` und Fallback-Farben.
- **Typografie (`Type.kt`):** `FontFamily.Default`, angepasste Stufen von `headlineMedium` (`28.sp`, SemiBold) bis `labelSmall` (`11.sp`, Medium).
- **Shapes (`Shape.kt`):** `extraSmall = 8.dp`, `small = 14.dp`, `medium = 18.dp`, `large = 24.dp`, `extraLarge = 28.dp`; Chips, Buttons und FABs durchgängig in `CircleShape`.

---

## 5. Bekannte Limitierungen, Workarounds & Code-Auffälligkeiten

### Datensynchronisation, Concurrency & Fehlerbehandlung
1. **Lost-Update-Risiko bei Read-Modify-Write ohne Firestore-Transaktionen:**
   - `FirestoreMealRepository.updateShoppingState(...)` liest `shoppingState.value` aus dem lokalen StateFlow und überschreibt das gesamte Dokument `shopping_state/current` via `set(..., SetOptions.merge())` inklusive `checkedKeysByWeek`, `pantryKeys` und `manualItems` (Listen!). Wenn zwei Haushaltsmitglieder gleichzeitig (oder offline) abhaken/hinzufügen, überschreibt der spätere Write die Änderungen des anderen.
   - Gleiches gilt für `ShoppingListWidget` (`ToggleWidgetShoppingItemAction`), das per `get().await()` liest und per `set()` zurückschreibt, sowie `toggleDishCraving`, `assignDishToSlot`, `assignBatchSlots` und `swapDays` (arbeiten gegen `dayPlansState.value` statt per Firestore Transaction / Field-Update).
2. **Fire-and-Forget-Writes & verfrühte Success-Snackbars:**
   - Alle Schreibmethoden in `FirestoreMealRepository` hängen nur `.addOnFailureListener(::handleFirestoreError)` an, ohne `.await()`. Methoden wie `assignBatchSlots`, `copyWeekPlans`, `upsertDish`, `deleteDish`, `importSampleDishes` und `swapDays` kehren sofort zurück. Dadurch erscheinen Snackbars (z. B. `„X“ aktualisiert`, `N Slots kopiert`) bereits vor Abschluss bzw. auch bei Fehlschlag des Writes.
3. **`SyncAccessStatus.ERROR` wird nur in Settings angezeigt:**
   - Tritt ein anderer Firestore-Fehler als `PERMISSION_DENIED` auf, setzt `handleFirestoreError` `SyncAccessStatus.ERROR`. Im Haupt-UI (`MealPlannerApp`, `PlannerScreen`, `ShoppingScreen`, `DishesScreen`) gibt es jedoch keinen Fehler-Banner oder Retry-Button – der Status wird nur als Textzeile in `SettingsScreen` dargestellt.
4. **In-App-Updater-Einschränkungen:**
   - Prüft nur genau einmal pro Login-Session in `AppUpdateViewModel.init`; ein manueller „Nach Updates suchen“-Button fehlt.
   - `AppUpdateManager.checkForUpdate` verschluckt Netzwerk-/Firestore-Fehler via `.getOrNull()`.
   - Vor `launchInstaller(...)` fehlt eine Prüfung auf `packageManager.canRequestPackageInstalls()` (Android 8+ „Unbekannte Apps installieren“); ist die Erlaubnis nicht erteilt, führt der Intent lediglich in den System-Dialog ohne eigene Nutzerführung.

### Caching, Performance & Recomposition-Hotspots
5. **Redundante Serialisierung & Disk-I/O in `LocalMealCache.mirrorFromFirestore`:**
   - Bei **jeder** kleinsten Änderung (auch beim Abhaken einer einzelnen Einkaufszutat!) werden alle Gerichte inkl. aller Base64-Bilder (`imageBase64`) erneut in `MealCacheSnapshotDto` JSON-serialisiert (obwohl `snapshotFlow` im Release-Code nirgendwo konsumiert wird), alle Thumbnails auf File-Existenz/Länge geprüft, der Einkaufs-UseCase berechnet und **alle drei** Glance-Widgets neu gerendert.
6. **Synchrone Base64-Bilddekodierung auf dem UI-Thread (`DishImageProcessor`):**
   - `DishThumbnail`, `DishHeroBanner` und `DishImageLightboxDialog` rufen `DishImageProcessor.decodeBase64ToImageBitmap` direkt innerhalb von `remember(imageBase64)` auf dem Main-Thread auf. Bei Cache-Miss (`LruCache(48)`) läuft `Base64.decode` + `BitmapFactory.decodeByteArray` synchron im Frame. Der Cache-Key `"${base64.length}_${base64.hashCode()}"` hat theoretisches Kollisionsrisiko.
7. **Unmemorisierte Computed-Getters & wiederholte `Collator`-Instanziierung:**
   - `PlannerUiState.weekDates`, `PlannerUiState.availableTags`, `ShoppingUiState.openToBuyItems`, `openItemsByCategory`, `pantryItems`, `checkedItems` und `quickExtraSuggestions` sind Kotlin-Getter ohne Caching und werden bei jedem Zugriff/Recomposition neu berechnet.
   - `FilterSortDishesUseCase.invoke` und `AggregateShoppingListUseCase.invoke` instanziieren bei jedem Aufruf `Collator.getInstance(Locale.GERMAN)`.
   - `MealPlannerApp.kt` berechnet `filteredSmartAddDishes` über `remember(...)` im Composable statt im `PlannerViewModel`.

### Logik-, Edge-Case- & UX-Auffälligkeiten
8. **Hartcodierter Single-Household ohne Einladungs-/Whitelist-UI:**
   - `households/shared_household` ist überall hartcodiert (`FirestorePaths.SHARED_HOUSEHOLD_ID`, `AppUpdateManager`, `WidgetSyncHelper`, `AccessDeniedScreen`-Text). Es gibt keine In-App-Verwaltung für Haushaltsmitglieder oder Whitelist-E-Mails; die Whitelist existiert ausschließlich in externen Firestore Security Rules.
9. **Datumswechsel-Problem bei langlebiger App-Instanz (`LocalDate.now()`):**
   - `AppContainer.selectedWeekStart`, `PlannerUiState`, `ShoppingUiState`, `PlannerScreen`, `ShoppingScreen` und `WeeklyOverviewWidget` berechnen `LocalDate.now()` direkt beim Initialisieren bzw. Komponieren ohne Beobachtung von `TIME_TICK`/`DATE_CHANGED`. Bleibt die App über Mitternacht im Speicher, veraltet die „Heute“-Markierung und die aktive Woche bis zum Prozess-Neustart.
10. **`ShoppingListWidget` ignoriert Benutzerpräferenzen & kappt bei 15 Artikeln:**
    - `LocalMealCache.mirrorFromFirestore` berechnet `widgetSnapshot.shoppingItems` unabhängig von `DataStoreSettingsRepository`: `categoryOrder`, `shoppingFromTodayOnly` und `hidePantryItems` werden nicht berücksichtigt. Zudem schneidet `.take(15)` die Liste ohne Hinweis ab, sodass bei >15 Artikeln nur über `openCount` im Titel erkennbar ist, dass weitere Artikel existieren.
11. **`ShoppingListWidgetReceiver` ohne `onEnabled`-Scheduler:**
    - Im Gegensatz zu `MealPlannerWidgetReceiver` und `WeeklyOverviewWidgetReceiver` überschreibt `ShoppingListWidgetReceiver` `onEnabled` nicht. (Abgemildert, da `MealPlannerApplication.onCreate()` ebenfalls beide Worker plant.)
12. **Asymmetrie zwischen wochenbezogenen Check-Keys und globalen manuellen Einkaufsartikeln:**
    - `checkedKeysByWeek` trennt abgehakte Rezeptzutaten sauber je Kalenderwoche, `manualItems` hingegen gilt global über alle Wochen hinweg. „Erledigt zurücksetzen“ in Woche B löscht somit auch abgehakte manuelle Artikel, die in Woche A angelegt wurden.
13. **Stillschweigendes Überschreiben & fehlendes Undo beim Löschen von Gerichten:**
    - `cookForTwoDays` überschreibt am Folgetag stillschweigend einen eventuell bereits belegten Ziel-Slot (`put(targetNextSlot, leftoverMealSlot)`).
    - `ScheduleDishBottomSheet` überschreibt beim Auswählen eines bereits belegten Slots ohne Bestätigung; zudem erlaubt das Sheet nur Slots der aktuell gewählten `selectedWeekStart` ohne eigenen Wochenwechsler.
    - Das Löschen eines Gerichts in `DishEditorBottomSheet` entfernt das Gericht und alle zugehörigen Slot-Zuweisungen endgültig **ohne Undo-Snackbar**.
14. **Kochmodus-Timer-Limitierungen (`CookingModeDialog`):**
    - Der In-App-Timer läuft nur innerhalb der Compose-Coroutine des offenen Dialogs, spielt bei `00:00` keinen Ton/Vibration ab und stoppt sofort, wenn der Kochmodus geschlossen oder die App minimiert wird.
    - Änderungen am `portionMultiplier` im Kochmodus sind rein lokal und aktualisieren nicht den zugrundeliegenden `MealSlot`.
15. **UI/UX-Kleinigkeiten:**
    - `DishesScreen` besitzt keinen Empty-State (weder bei leerer Datenbank noch bei 0 Such-/Kühlschrank-Treffern – die `LazyColumn` bleibt leer).
    - `SmartAddBottomSheet` zeigt bei aktiver Suche ohne exakten Treffer sowohl über der Liste (`„<Query>“ neu anlegen`) als auch am Ende der Liste (`Neu anlegen`) einen Erstellen-Button.
    - `SettingsScreen` bietet für Erinnerungszeiten nur 4 feste Presets (`15:30`, `16:30`, `17:30`, `18:00`) statt eines freien `TimePicker`s. Zudem nutzt `MealReminderScheduler` `WorkManager` statt `AlarmManager`, wodurch Benachrichtigungen unter Android Doze zeitlich verzögert werden können.
    - `IngredientIconMapper`: 2-Zeichen-Keys (aktuell `"ei"`) matchen über `words.any { it == keyword || it.endsWith(keyword) }`, was bei deutschen Wörtern wie `"haferbrei"` oder `"allerlei"` fälschlich das Ei-Emoji liefert.
    - `AiDishImageGenerator` hängt ohne API-Key/SLA an `https://image.pollinations.ai/prompt/...`, sendet einen veralteten `User-Agent` `"MealPlanner-Android/1.1"` und übersetzt nur 36 deutsche Zutaten-Keywords.
    - `IngredientNameNormalizer` prüft nur auf exakte Strings einer statischen 40-Einträge-Map (`"tomate" -> "tomaten"`), keine generische Plural-Normalisierung oder Adjektiv-Bereinigung (z. B. `"frische tomaten"` vs. `"tomaten"`).

### Architektur- & Code-Qualitäts-Auffälligkeiten
16. **Schichtverletzung `domain -> ui`:** `domain/usecase/ShoppingListFormatter.kt` importiert `com.mealplanner.app.ui.common.DateFormatting`.
17. **Duplizierte Logik:**
    - Redirect-folgende `HttpURLConnection`-Implementierung ist dreifach dupliziert in `AppUpdateManager`, `RecipeUrlImporter` und `AiDishImageGenerator`.
    - Portions-Multiplikator-Leiste (`1×`, `1,5×`, `2×`) und „Für 2 Tage kochen“-Switch sind in `NestedIngredientsCard`, `SmartAddBottomSheet`, `ScheduleDishBottomSheet` und `CookingModeDialog` jeweils eigenständig implementiert.
    - `Dish` speichern/editieren/kochen ist redundant zwischen `PlannerViewModel` und `DishesViewModel` verdrahtet.
18. **Testabdeckung & veraltete Projekt-Doku:**
    - Alle 14 Tests sind reine Domain-/Parser-/Mapper-Unit-Tests (`app/src/test/...`); ViewModels, Repositories, WorkManager-Worker, Widgets und Compose-UI haben 0 automatisierte Tests (`androidTest` leer).
    - `ARCHITECTURE.md` im Projekt-Root ist veraltet (beschreibt noch Phase 2/3, kennt z. B. `slotMeta`, `MagicWeek`, `FridgeMatch`, `CookingMode`, `RecipeUrlImporter`, `AiDishImageGenerator`, `AppUpdateManager`, `WeeklyOverviewWidget` und `ShoppingListWidget` nicht).

---

## 6. Unfertige Ansätze / TODOs im Code

1. **Ungenutzter vollständiger DataStore-Snapshot (`LocalMealCache` / `LocalCacheDto`):**
   - `LocalMealCache.mirrorFromFirestore` serialisiert bei jedem Update den kompletten Haushaltszustand inklusive aller Base64-Bilder in `meal_cache_snapshot_json` (`MealCacheSnapshotDto`).
   - Das zugehörige Property `LocalMealCache.snapshotFlow` wird im produktiven Code **nirgends gelesen** (Offline-Betrieb läuft direkt über Firestore Persistent Cache, Widgets nutzen ausschließlich `widgetSnapshotFlow`).
2. **Legacy-Schema-Felder zur Abwärtskompatibilität:**
   - `MealRepository.checkedShoppingKeys: Flow<Set<String>>` existiert noch neben `checkedShoppingKeysByWeek`, wird aber von keinem ViewModel konsumiert; ebenso wird `checkedKeys` in `shopping_state/current` noch parallel mitgepflegt.
   - `DayPlanDto` / `FirestoreMappers.dayPlanToFirestoreMap` schreiben neben `slotMeta` noch die flache Map `slots: Map<String, String>` (`MealSlotType -> dishId`) mit.
   - `MockSeedData.createSeedSnapshot` setzt `schemaVersion = 1` und `householdId = "local-household"`, obwohl `MealCacheSnapshotDto` standardmäßig `schemaVersion = 2` und `householdId = "shared_household"` verwendet.
3. **Ungenutzte Felder, Methoden & Regex-Konstanten:**
   - `AuthUser.photoUrl` (`AuthModels.kt`, befüllt in `FirebaseAuthRepository.kt`): Wird nirgends in der UI (weder `SettingsScreen` noch `AccessDeniedScreen`) angezeigt.
   - `AuthViewModel.clearError()` (`AuthViewModel.kt:106`): Nie aufgerufen.
   - `AppContainer.setSelectedWeekStart(weekStart: LocalDate)` (`AppContainer.kt:74`): Nie aufgerufen (nur `shiftSelectedWeek` und `jumpToCurrentWeek`).
   - `DayPlan.dishIdFor(slotType: MealSlotType)` (`MealPlan.kt:47`): Nie aufgerufen.
   - `IngredientParser.leadingBulletRegex` (`IngredientParser.kt:8`): Private `Regex`-Konstante, unbenutzt (stattdessen wird `bulletPrefixOnlyRegex` verwendet).
   - `IngredientIconMapper.keywordCount` (`IngredientIconMapper.kt:295`): Nur in `IngredientIconMapperTest` genutzt, nicht im App-Code.
   - `WidgetDayPlanDto.dinnerFallbackCategory` (`LocalCacheDto.kt:100`) und `WidgetShoppingItemDto.categoryLabel` (`LocalCacheDto.kt:115`): Werden in `LocalMealCache.mirrorFromFirestore` befüllt, aber weder in `MealPlannerWidget` noch in `ShoppingListWidget` ausgelesen/gerendert.
4. **Unkonfigurierte Android-Backup-Templates:**
   - `app/src/main/res/xml/data_extraction_rules.xml` enthält das Standard-Android-Studio-`<!-- TODO: Use <include> and <exclude> to control what is backed up. ... -->`.
   - `app/src/main/res/xml/backup_rules.xml` ist vollständig auskommentiert.
   - Beide Dateien sind im `AndroidManifest.xml` nicht über `android:dataExtractionRules` / `android:fullBackupContent` verknüpft, obwohl `android:allowBackup="true"` aktiv ist.
5. **Veraltete Entwicklungs-Kommentare & leere Teststruktur:**
   - Kommentare in `SettingsScreen.kt` (`// Beispielgerichte importieren (Phase 2 Erststart-Hilfe)`, `// Widget Vorbereitung (Phase 3)`), `FirestoreMealRepository.kt` (`// ... for Phase 3 Glance Widget`) und `LocalMealCache.kt` (`Phase 3`).
   - Leeres Paketverzeichnis `app/src/androidTest/kotlin/com/mealplanner/app/ui/` ohne Testdateien.
