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

## Done in v0.2 (2026-12-09, Claude Opus 5.5)
- [x] 2. screenCam pins: `Record (screenCam)` / `Stop recording (screenCam)` fire `io.github.themasihzn.screencam.action.RECORD` / `.STOP`; screenCam's MainActivity exports both (screenCam PR, same branch name). Old launcher.csv files get the two rows added once.
- [x] 3. Device mesh: ☰ > Device mesh address (e.g. `http://<zorin-ip>:<port>/add`); Send to device POSTs JSON `{"text","from","ts"}` there, falls back to the share chooser. Body format is a guess: eventsServer.py is not in any repo Claude can see, so adjust whichever side differs.
- [x] CI: actions on Node 24 majors, APK also builds on pull requests (release only from master), new Checks workflow (Lua syntax, ShellCheck, rand.sh tests).

## Next (in order)
- [ ] 1. Masih: install APK from https://github.com/TheMasihZn/KoLauncher/releases/tag/latest, ☰ > Set as default launcher, report what breaks
- [ ] 4. Open .record files from the launcher (browse parts) — on hold until Masih says go
- [ ] 5. Kindle side stays in mine/koreader/plugins/launcher.koplugin (Lua)
