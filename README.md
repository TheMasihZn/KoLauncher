# READ OR LEAVE:

#### 1) remind me ANY TIME you see a RemindMe file extension 
* (remind me to make a Remind-Me-If-its-still-not-done-Page functionality)
#### 2) If you found even one small bug, tell me 
* (remind me to design a bullshit free bug report)
#### 3) contrary to what my professors think, I AM a person with a LIFE!! 
* So if something isn't done, Remind me or do it yourself!!
#### 4) This is for my personal use
* if anyone else wanted to use it, ask for help. I'll update the readme.
#### 5) I intend to do everything as simple as possible for me and my goals:
1) VibeCoding,
2) unconventional/multilingual but intuitive namings,
3) hard-to-read but efficient code,
4) easy-to-read but inefficient code,
5) and anything I want to do so if you have any problems,
6) you are not my targe audience,
7) so please don't install or uninstall everything and move on with your life.

The wrest is ai-generated tl;dr good luck reading it!!! 
# KoLauncher

Two halves of one launcher:
- **Android app** (`android/`): a KOReader-style black/white home screen (Kotlin, no deps). See `android/PLAN.record.md`.
- **Kindle side** (`mine/`): KOReader plugins, Alpine/KUAL scripts, VNC viewer, a Telegram bot.

## Layout
- `android/` — the launcher APK. CI builds it on every push to master and publishes it to the release tag `latest`.
- `mine/koreader/plugins/*.koplugin` — KOReader plugins (own: launcher, estekhareh, kualrunner, usbauto, cheatsheet, AndroidInputBridge, replace = template; third-party copies: gestures, projecttitle).
- `mine/Desktop/alpine/` — Alpine Linux chroot + KUAL menu scripts for the Kindle.
- `mine/sh/VNC/` — kindlevncviewer + launchpad entry.
- `mine/py/TelegramBotServer/` — Telegram bot (copy `api.env.sample` to `api.env`).
- `docs/blochLab.html` — single-file Bloch-sphere embedding viewer (see `ORCHESTRATION.record.md`).
- `inject.bat`, `inject_single.bat` — deploy plugins to the Kindle.
- `tests/` — script and Lua checks (run in CI).

## Android launcher
Install `KoLauncher-debug.apk` from https://github.com/TheMasihZn/KoLauncher/releases/tag/latest, then ☰ > Set as default launcher.
- Pins live in `Android/data/io.github.themasihzn.kolauncher/files/launcher.csv` as `label,package,action,data,class`; edit in-app with ☰ > Edit pins.
- screenCam pins: `Record (screenCam)` / `Stop recording (screenCam)` fire `io.github.themasihzn.screencam.action.RECORD` / `.STOP` (needs a screenCam build that exports them).
- Device mesh: ☰ > Device mesh address, e.g. `http://192.168.1.10:8000/add`. "Send to device" then POSTs `{"text","from","ts"}` as JSON there; if the address is empty or the POST fails it falls back to the Android share chooser.

## Deploying KOReader plugins to the Kindle (Windows)
Both scripts first mirror `mine\koreader\plugins` into the git-ignored `.compiled\koreader\plugins` (skipping `data` folders), then `scp` over SSH (default `root@192.168.218.78:2222`, KOReader's SSH server) to `/mnt/us/koreader/plugins`.
- All plugins: `inject.bat [ip]`
- One plugin: `inject_single.bat estekhareh.koplugin [ip]`

KOReader itself is not stored here: install it on the Kindle the normal way; this repo only carries the plugins.

## Estekhareh plugin
`rand.sh` picks a random odd page n in 1..603 (or uses the index you pass) and prints n, then every column of the `n.html` row of `source.csv`, one per line. CSV choice: first argument, else `CSV_FILE`, else `source.csv` next to the script.

## Tests
- `bash tests/test_rand.sh` — rand.sh behaviour (index → page, ranges, CSV selection, trimming).
- `bash tests/check_lua.sh` — every `.lua` file compiles under LuaJIT (KOReader's runtime).
- CI (`.github/workflows/checks.yml`) runs both plus ShellCheck; `android.yml` builds the APK on PRs too.

## License
AGPL-3.0 (`LICENSE`), the same license as KOReader, whose plugin API these plugins use. Third-party parts keep their own licenses: `gestures.koplugin` (KOReader, AGPL-3.0), `projecttitle.koplugin` (Project: Title, AGPL-3.0), `usbauto.koplugin` (MIT, per its `_meta.lua`), `mine/sh/VNC` (kindlevncviewer, GPL-2.0, see `mine/sh/VNC/COPYING`).
