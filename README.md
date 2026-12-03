# MATCHDAY — Local Tournament Manager

MATCHDAY is an Android app for organizing football and FIFA tournaments. Create teams and matches, track scores and standings, and find real football clubs through the OpenLigaDB API.

Room stores tournaments, teams, matches, scores, and saved clubs with notes in a local database (`saved_clubs.db`). Preferences DataStore saves the sort order in My Clubs. Both persist across app restarts.

## Team

- **Yessenbay (P1)** set up the architecture, Koin, navigation, and OpenLigaDB integration. Added tournament renaming and deletion, match deletion with confirmation, tournament progress, the standings leader highlight, and the app icon.
- **Dulat (P2)** built score entry, standings calculation, and local storage for saved clubs. Moved tournaments, teams, and matches to Room, added a migration that preserves existing clubs, and wrote tests for restoring data.
- **Elvina (P3)** built the Teams and My Clubs screens, club notes, and persistent sorting with Preferences DataStore. Added the CSV export action, Android's file picker, and export states in `StandingsExportViewModel`.
- **Nazerke (P4)** built tournament screens, the Material 3 theme, club search states, and badge loading. Implemented CSV formatting, file writing on `Dispatchers.IO`, and export error handling.

## Features

- **Tournaments and matches.** Create, rename, and delete tournaments. Add teams manually or from My Clubs, schedule and delete matches, and enter or edit scores from 0 to 99. Tournament names can have 1–60 characters and team names 1–40 characters. Team names must be unique within a tournament, regardless of case.
- **Progress and standings.** Track completed matches and see the current leader. The app recalculates standings from completed matches and awards three points for a win, one for a draw, and zero for a loss. Ties are broken by goal difference, then goals scored, then team name.
- **Club search.** Search for clubs from the Premier League, Bundesliga, Champions League, and Europa League through OpenLigaDB. The search displays club badges and provides loading, empty, and error states, with a retry action after a failed request.
- **My Clubs.** Save clubs, edit notes, remove entries, and add saved clubs to a tournament. The list updates through `Flow`, and the selected A–Z or Z–A sort order persists across restarts.
- **CSV export.** On the Standings screen, select **Export CSV**, confirm, and use Android's file picker to choose the file name and location. The CSV includes positions, teams, match statistics, goals, and points. The app writes the file on `Dispatchers.IO` and reports the outcome on screen.

## Screenshots

<img src="docs/screenshots/tournament.png" alt="Matchday Cup with tournament progress" width="240"> <img src="docs/screenshots/standings.png" alt="Tournament standings with the leader highlighted" width="240"> <img src="docs/screenshots/csv-export.png" alt="CSV export confirmation on the Standings screen" width="240">

The exported `Matchday_Cup_standings.csv` displayed as a table.

![Contents of the exported Matchday Cup CSV file](docs/screenshots/csv-result.png)

## Architecture

The app uses Clean Architecture and MVVM.

```text
Compose → ViewModel (StateFlow) → Use Case → Repository
  Tournament data and saved clubs → Room
  Club search → Retrofit / OpenLigaDB
  My Clubs sort order → Preferences DataStore
  Standings export → ContentResolver / CSV
```

### Main packages

Packages are under `app/src/main/java/com/example/matchday/`.

- `domain/` contains models, repository interfaces, and use cases for tournaments, standings, club search, and saved clubs.
- `data/remote/` contains `ClubSearchApi` and `ClubDto` for the OpenLigaDB integration.
- `data/local/` contains Room entities and DAOs, `SavedClubsDatabase`, and the migration from version 1 to 2.
- `data/repository/` implements tournament storage, club search, saved clubs, sort preferences, and CSV export.
- `data/mapper/` maps DTOs and Room entities to domain models.
- `data/extension/` and `presentation/extension/` contain shared Kotlin extensions.
- `di/` configures Koin in `AppModules.kt` and `MatchdayApplication.kt`.
- `presentation/` contains type-safe routes, `AppNavGraph`, ViewModels, and Compose screens, including the CSV export flow.

## Technologies

- Kotlin, coroutines, `Flow`, and `StateFlow`
- Jetpack Compose, Material 3, and type-safe Navigation Compose
- Clean Architecture, MVVM, and Koin
- Retrofit 3, Kotlinx Serialization, and the OpenLigaDB REST API
- Coil 3 for club badges
- Room 2.8.5 with KSP and Preferences DataStore 1.1.7
- JUnit 4, Kotlin coroutines test library, Compose UI tests, and Android instrumented tests

## Club data source

MATCHDAY loads the 2026/27 Premier League, Bundesliga, and Europa League club catalogs and the 2025/26 Champions League catalog. It deduplicates clubs by `teamId` and matches search queries regardless of case or diacritics. The catalogs are available without registration. [OpenLigaDB API](https://api.openligadb.de/index.html) · [OpenLigaDB ODbL 1.0 license](https://www.openligadb.de/en/license)

## Build and test

1. Open the project in Android Studio and wait for Gradle sync to finish.
2. Run the `app` configuration on an Android emulator or a physical device.

On Windows, run the following commands in PowerShell.

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:connectedDebugAndroidTest
```

The last command requires a running emulator or a connected Android device. On macOS and Linux, use `./gradlew`.
