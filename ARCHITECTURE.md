# MealPlanner – Architektur- & Datenmodell-Plan

Dieses Dokument beschreibt die Architektur der nativen Android-App **MealPlanner** (Kotlin, Jetpack Compose, Material 3 Expressive, Edge-to-Edge) für 2 Personen auf Google Pixel Smartphones.

---

## 1. Schichtenarchitektur (MVVM + Repository + Offline-First Cache)

Die App trennt strikt zwischen UI, Domain-Logik und Cloud-Persistenz:

```text
ui/ (Jetpack Compose, M3 Expressive, StateFlow)
 ├── auth/         AuthViewModel, LoginScreen (Credential Manager), AccessDeniedScreen (Whitelist)
 ├── navigation/   MealPlannerApp, AppDestination (Planer, Einkauf, Gerichte, Einstellungen)
 ├── planner/      PlannerScreen (Wochen-/Tagesansicht, Inline-Accordion, 2-Tap-Swap, Smart-Add)
 ├── shopping/     ShoppingScreen (1-Tap Einkaufsliste, Vorräte-Toggle)
 ├── dishes/       DishesScreen (Gerichte-Datenbank, Editor-Sheet)
 ├── settings/     SettingsScreen (Account/Abmelden, Beispielgerichte-Import, 3 Themes)
 └── theme/        MaterialExpressiveTheme, MotionScheme.expressive(), Salbei/Creme + OLED-Schwarz

domain/ (Reines Kotlin, plattformunabhängig)
 ├── model/        Dish, IngredientItem, DayPlan, MealSlotType, AggregatedShoppingItem, AuthUser, SyncStatus
 ├── repository/   AuthRepository, MealRepository, SettingsRepository
 └── usecase/      AggregateShoppingListUseCase, FilterSortDishesUseCase, SwapDayPlansUseCase

data/ (Firebase Auth, Cloud Firestore & DataStore Mirror)
 ├── auth/         FirebaseAuthRepository (Android Credential Manager + Google ID Token)
 ├── firestore/    FirestoreMealRepository (callbackFlow + addSnapshotListener + Offline Persistence)
 │                 FirestoreMappers (Dokument-Serialisierung)
 ├── local/        LocalMealCache (DataStore-Mirror für vollständigen Snapshot & WidgetCacheSnapshotDto)
 ├── mock/         MockSeedData (10 Beispielgerichte für den einmaligen Import in Einstellungen)
 ├── settings/     DataStoreSettingsRepository
 └── di/           AppContainer (Manuelle Dependency Injection über MealPlannerApplication)
```

---

## 2. Cloud Firestore Datenmodell (Phase 2 aktiv)

Alle synchronisierten Haushaltsdaten liegen unter dem gemeinsamen Dokumentpfad **`households/shared_household`** (mit explizit aktivierter Firestore Offline Persistence):

- **`households/shared_household/dishes/{dishId}`**
  - `id`: String
  - `name`: String
  - `ingredients`: List\<`{ name: String, amount: String, unit: String, isBasic: Boolean }`\>
  - `tags`: List\<String\>
  - `lastEatenDate`: String? *(ISO-8601 `YYYY-MM-DD`)*
  - `updatedAt`: Long, `updatedBy`: String
- **`households/shared_household/meal_plans/{dateIso}`** *(Dokument-ID = `YYYY-MM-DD`)*
  - `date`: String *(`YYYY-MM-DD`)*
  - `slots`: Map\<`BREAKFAST | LUNCH | DINNER`, `dishId`\>
  - `updatedAt`: Long, `updatedBy`: String
- **`households/shared_household/shopping_state/current`**
  - `checkedKeys`: List\<String\> *(aktuell abgehakte Zutat-Keys)*
  - `pantryKeys`: List\<String\> *(„Zuhause vorhanden“ / Basics)*
  - `manualItems`: List\<`{ id: String, name: String, amount: String, isChecked: Boolean }`\>
  - `updatedAt`: Long, `updatedBy`: String

### Auth & Whitelist-Handling
- Login erfolgt per **Android Credential Manager API** (`GetGoogleIdOption` / `GetSignInWithGoogleOption` + `default_web_client_id` aus `google-services.json`).
- Nicht freigeschaltete Google-Konten liefern in Firestore `PERMISSION_DENIED`; der Listener fängt dies ab und blendet sauber den `AccessDeniedScreen` samt Konto-Wechsel ein.

---

## 3. Jetpack Glance Homescreen-Widget & Release-Build (Phase 3 aktiv)

- Bei jeder Echtzeit-Änderung aus Firestore spiegelt `FirestoreMealRepository` den aktuellen Zustand automatisch über `LocalMealCache.mirrorFromFirestore(...)` in Jetpack DataStore (`WidgetCacheSnapshotDto` inkl. Gerichtnamen, Tags und Top-Zutaten) und stößt direkt `WidgetUpdateScheduler.updateAllWidgets(...)` an.
- `MealPlannerWidget` (`GlanceAppWidget` + `GlanceTheme`) rendert Material-You-nativ direkt aus DataStore – werktags das heutige Abendessen, am Wochenende alle 3 Slots (Frühstück, Mittag, Abend), und im leeren Zustand den Hinweis zum Tippen.
- `MidnightWidgetUpdateWorker` (via `WorkManager`) plant automatisch einen täglichen Refresh kurz nach Mitternacht (00:05 Uhr), sodass der Tageswechsel zuverlässig greift.
- Signiertes Release-APK mit R8-Minifizierung (`isMinifyEnabled = true`, `isShrinkResources = true`), konfiguriert über `keystore.properties` (git-ignoriert) und [app/proguard-rules.pro](app/proguard-rules.pro).
