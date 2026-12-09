# KoLauncher Android — plan (.record, pick up where the last one left off)
written: 2026-12-04 09:05 Rome, Claude (Opus 5.5). Any LLM (Claude, Gemini, local) continues from the first unchecked step.

## Goal (Masih, 2026-12-04, verbatim gist)
One APK that becomes his launcher: Reader (KOReader) and screenCam inside it, can link to devices,
fire intents to run other apps, has Claude in its menu, a menu button, full launcher functionality.

## Done in v0.1 (this commit)
- [x] Android module `android/` (Kotlin, no deps, minSdk 26), HOME intent filter -> can be default launcher
- [x] KOReader-style black/white: search + list; pinned section + all apps; Home clears search, Back does nothing
- [x] Pins in `launcher.csv` (Android/data/io.github.themasihzn.kolauncher/files/), format `label,package,action,data,class`; editable in-app (☰ > Edit pins) without rebuild
- [x] Default pins: Reader (org.koreader.launcher), screenCam, Claude (com.anthropic.claude), Gemini, Send to device, Drive Desktop
- [x] ☰ menu: set default launcher, edit pins, send to device, reload, settings
- [x] Long-press: app info / pin / unpin
- [x] "Send to device" = Android share chooser (KDE/Zorin Connect, Quick Share, Telegram)
- [x] Missing screenCam -> opens its latest GitHub release
- [x] CI: .github/workflows/android.yml -> release tag `latest` with KoLauncher-debug.apk

## Next (in order)
- [ ] 1. Masih: install APK from https://github.com/TheMasihZn/KoLauncher/releases/tag/latest, ☰ > Set as default launcher, report what breaks
- [ ] 2. Embed screenCam controls (start/stop record) as a pinned intent once screenCam exposes an exported action
  - waiting on screenCam: once it exports an action, add a launcher.csv row `Record,io.github.themasihzn.screencam,<action>,,<class>` (no code change needed)
- [x] 3. Device mesh: direct send over LAN to eventsServer.py (POST /add) on the Zorin laptop — 2026-12-09, Claude
  - ☰ > Device server sets the base URL (e.g. http://192.168.x.x:8000); Send to device then POSTs JSON {"text","from","device"} to <url>/add
  - empty URL, a non-2xx answer or no connection -> falls back to the share chooser; "share…" button is always there
  - ASSUMPTION: eventsServer.py's /add accepts a JSON body with a "text" field. If it wants another shape, change postToServer() in MainActivity.kt
- [ ] 4. Open .record files from the launcher (browse parts) — on hold until Masih says go
- [x] 5. Kindle side stays in mine/koreader/plugins/launcher.koplugin (Lua) (a rule, not a task)
