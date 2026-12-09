# Imbas – QR, Docs & Notes (Android, Kotlin)

*Imbas* is Malay for "scan". App ID: `com.henzljw.imbas` (debug builds: `com.henzljw.imbas.debug`).

Scan QR codes, scan paper documents to PDF/PNG, and snap handwritten notes into clean, editable notes.
Built with Jetpack Compose + Material 3, CameraX and ML Kit. Everything runs on the phone; the app has no INTERNET permission.

## Open and run

1. Open this folder in Android Studio (Ladybug or newer). It will set up the Gradle wrapper and download dependencies.
2. Run on a physical phone with Google Play services (the document scanner needs it; emulators can't read real QR codes or paper well).

Min Android 8.0 (API 26) · target Android 16 (API 36), as Google Play requires.

## Features

**Scan QR** (bottom tab)
- Live camera, viewfinder, 1×/2× zoom, flashlight, scan from photo
- Detection animation: frame snaps in, flash, tick, "Link found" label, then the result sheet
- Results: link (open/copy/share), Wi-Fi (connect/copy password), contact (add), text (copy/share)
- History with search, filters, delete, clear all · Quick Settings "Scan QR" tile

**Scan document** (bottom tab)
- "Scan document" uses Google's ML Kit document scanner (automatic page edges, multi-page, Play services)
- "Import photos" picks existing pictures
- Editor: turn left/right, Full scope (whole image) ↔ restore borders, drag 4 corner + 4 edge handles, delete/add pages. Edits are saved separately from the photo, so they can be changed later
- Save and share as PDF (all pages) or PNG (one per page): Android share sheet, WhatsApp, save to a folder you pick, print

**Camera notice** (Scan document and Snap notes)
- Google's document scanner uses Google Play services' own camera access, so Android shows no permission prompt for these. The first time each is used, a short notice explains this (Continue / Cancel); it isn't shown again

**Snap notes** (bottom tab)
- Snap a page → photo is cleaned up (shadows evened out, white paper, dark ink) and the writing is read on-device (ML Kit text recognition)
- Review: original vs cleaned, editable title, folder, words the reader wasn't sure about are highlighted
- View: Text tab (tick boxes work) and Handwriting tab; search and folder filters in the list
- Edit: headings, bullets, tick boxes, undo/redo, compare with original
- Save & share: Google Keep, any notes app, PDF, PNG (typed text or handwriting image), share, print

**Home screen widgets** (`widget/ScanWidgets.kt`, `res/layout/widget_*.xml`)
- Three entries in the widget picker: Quick scan – small (2×1), medium (4×1), large (4×2). Each is resizable and switches to the layout that fits (Android 12+ responsive layouts; size-based choice on 8–11)
- Buttons: Scan QR (opens the camera scanner), Scan document (starts Google's document scanner straight away), Snap notes (opens the note camera). Without Play services the last two open their screen with the usual note
- Small widget: the outer buttons' corners run parallel to the widget's corners (button radius = widget radius − padding); on Android 12+ the launcher's own widget radii are used
- Light/dark follows the phone; Material You colours on Android 12+

**Favourites and layouts** (QR history, Scan document, Snap notes)
- The scan result sheet has a star next to Close, so a code can be made a favourite right after scanning (shown when the scan is saved to history)
- Star any scan, document or note (star button, long-press menu, or the star at the top of a document/note). History can star several at once in selection mode
- Favourites appear in their own section at the top; the full list follows (Today/Earlier, All documents, All notes)
- View button in the top bar: Grid (default), Large, List, Small, Icon or Compact. Each screen remembers its own choice
- Database version 2: favourites are added by a migration, so existing scans, documents and notes are kept

**Saving** (Settings, all on by default)
- Turning any of the three Save switches off asks first (Turn off / Keep on); turning them on needs no confirmation
- Save scan history (QR codes), Save scanned documents, Save snapped notes
- When one is off, its list shows a remark with a Turn on button. QR scans aren't recorded; new documents/notes are deleted once the user leaves them (anything left over is cleaned up on the next app start)

**About** (Settings → About Imbas)
- App and version, with rows to What's New (changes in this version) and Legal and copyright (privacy, ML Kit terms, licences, copyright)

**Settings layout**
- Main page: Widgets (Quick Settings tile and the small, medium or large home screen widget), Appearance, QR codes scanning, Documents, Notes, About
- Each section except Quick Settings opens its own page; the rows show the current theme and whether saving is on

**Appearance** (Settings)
- Theme: System / Light / Dark, Pure black (AMOLED), Dynamic colour (Material You, Android 12+)

### Performance (budget phones)
- Thumbnails are cached in memory (`imaging/ImageCache.kt`), decoded at most two at a time, in 16-bit colour, and handed back when Android runs short of memory
- Images are scaled to the exact size asked for (no more 2× oversized decodes), and in-between bitmaps are freed straight away
- On low-memory phones (`util/Perf.kt`: Android's low-RAM flag or ≤ 192 MB app limit) scanned pages are kept at 2200 px (3000 px otherwise) and notes are processed at 1800 px (2400 px)
- `profileinstaller` installs the startup profiles bundled with Compose for faster first launches and smoother scrolling
- Release builds use R8 shrinking and resource shrinking; the camera analyses small frames and drops old ones

### Accessibility and languages
- Every screen works with TalkBack; a found QR code is announced aloud ("Link found: example.com")
- Page borders can be moved without dragging: **Adjust borders** → pick a corner → arrow buttons (1% steps, or ½% with Small steps); the position is read out after each move
- Buttons and labels grow with large font sizes instead of being cut off; all touch targets are at least 48 dp
- All text lives in `res/values/strings.xml` (with plurals). To translate, copy it to `res/values-ms/strings.xml` (Malay), `values-zh/` (Chinese), etc. and translate the text, keeping `%1$s`/`%d` placeholders. New languages appear automatically in Android 13+'s per-app language setting
- Layouts use start/end, so they mirror correctly for right-to-left languages; web addresses always stay left-to-right

### Limits worth knowing
- Handwriting reading is offline; neat printed handwriting works best, joined-up writing will need corrections.
- Google Keep and other notes apps don't accept direct saves from other apps; the app opens them with the note filled in and the user taps save.
- Pages from the ML Kit scanner arrive already cropped to the detected page, so "Full scope" there means the whole scanned page. To include more of the photo, widen the crop in the scanner's own crop step, or use Import photos.
- Bold text isn't supported in notes (headings, bullets and tick boxes are).

## Project layout

```
app/src/main/java/com/example/qrscanner/
├── MainActivity.kt              Theme, bottom navigation, routes, tile intents
├── data/                        History (Room), settings (DataStore)
├── data/library/                Documents, pages and notes (Room) + repositories
├── scan/                        QR parser + analyzer, ML Kit document scanner launcher
├── imaging/                     Page turn/crop (perspective), note clean-up, text reading
├── export/Exporter.kt           PDF/PNG building, share, WhatsApp, save, print
├── tile/ScanTileService.kt      Quick Settings tile
└── ui/                          scanner, result, history, settings, files, notes, theme, common
```

## Production build

1. **Create a signing key (once):** Android Studio → Build → Generate Signed App Bundle / APK → Android App Bundle → Create new… Save it as `imbas-release.jks` in the project folder. Back it up somewhere safe together with its passwords: Play updates must always be signed with the same key (or use Play App Signing).
2. **Optional, for one-command builds:** copy `keystore.properties.example` to `keystore.properties` and fill in the passwords. Both files are git-ignored.
3. **Build:**
   - Google Play: `./gradlew bundleRelease` → `app/build/outputs/bundle/release/app-release.aab`
   - Install directly (sideload / test on your phone): `./gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk`
   - Or use the Generate Signed App Bundle / APK wizard, which works without `keystore.properties`.
4. **Before each release:** raise `versionCode` (and `versionName`) in `app/build.gradle.kts`, test the release build on a real phone (it's minified, so it behaves differently from debug), then upload the .aab to an internal testing track first.
