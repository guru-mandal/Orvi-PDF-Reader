# Orvi PDF Reader (v2.0)

A professional, lightweight, **100% offline**, open-source PDF reader & toolkit for Android built with **Kotlin**, **Jetpack Compose**, **Material 3**, Android's native `PdfRenderer`, and **Apache PDFBox-Android** (Apache-2.0).

Licensed under the **MIT License**. Zero ads, zero trackers, and no `INTERNET` permission.

## Features

### Library, Favorites & Collections
- Bottom navigation shell: **Library**, **Favorites**, **Tools**, **Settings**
- **Reading Stats Dashboard** (pages read, reading time, finished count, bookmarks)
- **Custom Collections** (Books, Study, Work, plus create/remove your own)
- **Favorites (Star)** toggle and dedicated Favorites tab
- Automatic page-1 cover thumbnails (cached locally), search filter, and sort (Recent / Name / Progress)
- Quick actions: Print, Share, Move to Collection, Details, Remove

### Pro PDF Reader
- **3 Reading Modes:** Continuous Vertical Scroll, Horizontal Pages, and **Text Reflow Mode** (adjustable font size & Serif/Sans/Mono)
- **Dual-Page Spread** in landscape mode
- **Full-Text Search** across all pages with live progress & snippet previews
- **Navigation Sheet:** Bookmarks (with custom labels), **Table of Contents (PDF Outline)**, and Sticky Notes
- **Thumbnail Grid Overview** to visually jump to any page
- **Annotations & Drawing:** Freehand Pen, Highlighter (multiple colors), Sticky Notes, Undo, Clear page, and **Export Annotated PDF**
- **Read Aloud (TTS):** Built-in text-to-speech with speed control (`0.75x–2.0x`) and automatic page advancement
- **Password-Protected PDF Unlocking** right inside the reader
- **Auto Margin Crop** (trims blank white margins automatically)
- **Pinch-to-Zoom (1x–4x)**, double-tap zoom, tap zones, **Auto-Scroll**, **Brightness Slider**, **Volume-Key Page Turn**, **Orientation Lock**, **Keep Screen On**, **Print PDF**, and **Share**
- **Color Filters:** Normal, Night (Inverted), Sepia, and Grayscale

### Offline PDF Tools
- **Merge PDFs** (combine 2+ PDFs)
- **Split / Extract Pages** (supports page ranges like `1-4, 7, 10-12`)
- **Rotate Pages** (90°, 180°, 270°)
- **Unlock Protected PDF** (save unencrypted copy with known password)
- **PDF to Images (PNG)** (export selected pages to a folder)
- **Images to PDF** (combine photos/scans into an A4 PDF)

## Build

```bash
./gradlew assembleDebug
./gradlew assembleRelease
```

APKs are built automatically via GitHub Actions (`.github/workflows/build.yml`).

## Licenses

- Project code: [MIT License](LICENSE)
- Third-party libraries: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)
