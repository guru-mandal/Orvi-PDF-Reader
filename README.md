# Orvi PDF Reader

A clean, lightweight, **100% offline**, open-source PDF reader for Android built from scratch with **Kotlin**, **Jetpack Compose**, **Material 3**, and Android's native `PdfRenderer`.

Licensed under the **MIT License**. Zero ads, zero trackers, and no `INTERNET` permission.

## Features

- **Library & History**
  - Automatic page-1 cover thumbnail generation (cached locally)
  - Filter recent documents by name and sort by Recently Opened or Name
  - Automatic reading progress tracking with per-document progress bars
  - One-tap resume where you left off
- **Reading Experience**
  - **Vertical Scroll** and **Horizontal Paged** reading modes
  - **Pinch-to-zoom** (1x–4x), smooth panning when zoomed, and **double-tap zoom**
  - **Color Filters:** Normal, Night (Inverted), Sepia, and Grayscale
  - **Bookmarks:** Add, view, jump to, and remove bookmarks per PDF
  - **Jump to Page:** Slider scrubber and direct page number dialog
  - **Tap Zones:** Center tap toggles overlay controls; left/right edge taps turn pages in Horizontal mode
  - **Keep Screen On** and **Orientation Lock** (Auto / Portrait / Landscape)
- **Themes & System Integration**
  - System, Light, Dark, and **AMOLED Black** themes + Android 12+ Dynamic Colors
  - Opens `.pdf` files directly from any file manager via `ACTION_VIEW`
  - Built-in Share action for PDFs

## Tech Stack

- Kotlin + Jetpack Compose + Material 3
- Android `android.graphics.pdf.PdfRenderer` with mutex-synchronized rendering and LRU bitmap cache
- `kotlinx.serialization` + `SharedPreferences` for lightweight local persistence
- Storage Access Framework (`ACTION_OPEN_DOCUMENT`) with persistable read permissions

## Project Structure

```text
app/src/main/java/app/orvi/pdfreader/
├── MainActivity.kt              # Navigation, intent handling, window flags
├── data/
│   ├── Models.kt                # Data models & reader enums
│   └── LibraryRepository.kt     # Local JSON persistence & thumbnail paths
├── pdf/
│   └── PdfEngine.kt             # Thread-safe PdfRenderer wrapper & caching
└── ui/
    ├── theme/Theme.kt           # Material 3 & AMOLED color schemes
    ├── components/Formatters.kt # Size/date formatting & ColorMatrix filters
    └── screens/
        ├── LibraryScreen.kt     # Recent PDFs library & search
        ├── ReaderScreen.kt      # PDF canvas, zoom, modes, bookmarks
        └── SettingsScreen.kt    # Appearance, defaults & cache management
```

## Build

Open the project in Android Studio or build from the command line:

```bash
./gradlew assembleDebug
./gradlew assembleRelease
```

APKs are also built automatically by GitHub Actions on every push to `main`, pull request, and manual workflow trigger (see `.github/workflows/build.yml`).

## License

MIT License — see [LICENSE](LICENSE).
