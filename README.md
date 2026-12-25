# SongBinder

SongBinder is a native Android digital gig bag built with Kotlin, Jetpack Compose, and Material 3 for managing songs, setlists, and performing live on stage.

## Key Features
- **Songs Library**: Search songs with tiered fuzzy matching, import `.txt`, `.docx`, or image/chord sheets (on-device ML Kit OCR), and create/manage songs offline.
- **Setlists Manager & Detail**: Create, duplicate, reorder, and export setlists as JSON or PDF tracklists/lyric binders using Android's `PdfDocument` API.
- **Song Editor**: Rich lyric editing with automatic section/smart-quote normalization, live stage preview, voice dictation, font controls, and optional AI songwriting assistance (requires `GEMINI_API_KEY`).
- **Performance Mode**: Full-screen wake-locked stage view with auto-scroll (configurable delay & speed), horizontal swipe and edge-tap song switching, jump-to-section anchors, insert-song-on-the-fly modal, standard/split layouts, and real-time audio/visual metronome.
- **Offline-First Storage & Backup**: Local Room database and DataStore preferences with tombstone/outbox tracking, NFKC-fingerprinted JSON backup export/import preview, and customizable Dark/Light/System/AMOLED themes with 7 accent colors.

## Optional Configuration (Secrets Panel)
The app works fully offline without any external keys. To enable optional cloud or AI features, add these keys in the **AI Studio Secrets** panel:
- `SUPABASE_URL` & `SUPABASE_ANON_KEY`: Optional Supabase project credentials for cloud sync readiness.
- `GEMINI_API_KEY`: Optional Gemini API key for the songwriting assistant in the Song Editor.

## Building
```bash
./gradlew :app:assembleDebug
```