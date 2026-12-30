# MyDay

Android app for tracking moods, habits and goals as a "year in pixels". Kotlin, Jetpack Compose, Room, Glance.
All data stays on the phone; the app has no internet permission. Backups are ZIP files the user exports.

## Build

    ./gradlew installDebug                                  # build and install on a connected device
    ./gradlew testDebugUnitTest lintDebug assembleDebug     # local checks
    ./gradlew connectedDebugAndroidTest                     # database and backup tests (uninstalls the app afterwards)

Needs the Android SDK with platform 36. Library versions in `gradle/libs.versions.toml` are the newest that
still support compileSdk 36.

## Layout

- `domain/` calendar grid, statistics, goals and templates (plain Kotlin, unit tested)
- `data/` Room database, repository, photos, settings, backup
- `ui/` screens and hand-drawn charts
- `widget/`, `reminder/` home screen widgets and the daily notification

Font: Nunito Sans, SIL Open Font License (`licenses/`).
