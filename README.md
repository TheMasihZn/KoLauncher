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

What is in here
- `mine/koreader/plugins/` — KOReader plugins, deployed to the Kindle with `inject.bat` / `inject_single.bat`.
- `android/` — the KoLauncher Android launcher app (Kotlin, no dependencies). Plan and status: `android/PLAN.record.md`.
- `mine/Desktop/alpine/` — Alpine Linux on Kindle scripts (deploy, kterm, GUI).
- `mine/sh/VNC/` — Kindle VNC viewer and Xvnc start script (GPL-2.0, see its `COPYING`).
- `mine/py/TelegramBotServer/` — Telegram bot (see its own README; secrets go in `api.env`, which is git-ignored).
- `docs/blochLab.html` — single-file Bloch sphere lab.
- `tests/` — checks run by CI (`.github/workflows/checks.yml`).
- `ORCHESTRATION.record.md` — work queue for other LLMs.

KOReader plugins (`mine/koreader/plugins/`)
| Plugin | What it does |
|---|---|
| AndroidInputBridge | Use a nearby Android device as input device |
| cheatsheet | Cheat sheets (circuits, MDA concepts) |
| estekhareh | Offline estekhareh: `rand.sh` picks an entry from `source.csv` |
| kualrunner | Run KUAL-style search bar codes (e.g. `;un`) from KOReader |
| launcher | Create and run user shell scripts from KOReader |
| replace | Plugin template to copy when starting a new plugin |
| usbauto | Enter USB Mass Storage automatically when a cable is connected |
| gestures, projecttitle | Third-party plugins kept here with local changes; they keep their own licenses |

Deploy plugins to the Kindle (Windows)
KOReader itself is not stored in this repo; install it on the Kindle normally. The scripts only deploy plugins:
- `inject.bat [ip]` — mirrors every plugin in `mine/koreader/plugins` to `.compiled/koreader/plugins` (git-ignored, `data` folders skipped), then `scp`s it to `/mnt/us/koreader/plugins` on the Kindle over SSH (default `root@192.168.218.78:2222`).
- `inject_single.bat <plugin_folder> [ip]` — same for one plugin, e.g. `inject_single.bat estekhareh.koplugin`.
- Needs the Kindle's SSH server (port 2222) and Windows OpenSSH (`scp`, `ssh`). Use an SSH key to skip the password prompt (tip in the scripts).

estekhareh `rand.sh`
- `rand.sh` — random odd index in 1..603, prints the index then each column of that entry, one per line.
- `rand.sh 5` — entry 5 (odd, 1..603).
- `rand.sh path/to.csv` or `CSV_FILE=path/to.csv rand.sh` — other CSV; default is `source.csv` next to the script.
- Exit codes: 0 ok, 1 CSV not found, 2 bad index or entry missing.
- Needs bash, awk, head, tr, cut (BusyBox on the Kindle is fine).

Android launcher (`android/`)
- CI (`.github/workflows/android.yml`) builds the debug APK on every push to master and publishes it to the `latest` release; pull requests touching `android/` only build it.
- Pins live in `Android/data/io.github.themasihzn.kolauncher/files/launcher.csv` (`label,package,action,data,class`), editable from ☰ > Edit pins.
- Send to device: set ☰ > Laptop address to the laptop's `eventsServer.py` (e.g. `http://192.168.1.20:8000`); text is POSTed as JSON `{"text": ..., "source": "KoLauncher"}` to `<address>/add`. With no address, or if the laptop doesn't answer, it falls back to the Android share chooser.

Tests
`.github/workflows/checks.yml` runs on every push to master and every pull request:
- `lua5.1 tests/check_lua.lua <files>` — every Lua file parses as Lua 5.1 (KOReader's dialect) and every `_meta.lua` returns `name`, `fullname`, `description`.
- `shellcheck -S error` on all shell scripts under `mine/` and `tests/`.
- `bash tests/test_rand.sh` — `rand.sh` behaviour (index selection, column trimming, error codes, random range).

Run them locally (Linux/WSL):
```
lua5.1 tests/check_lua.lua $(git ls-files 'mine/*.lua' 'main.lua')
shellcheck -S error $(git ls-files 'mine/*.sh' 'tests/*.sh')
bash tests/test_rand.sh
```

License
Code written for this repo is under the GNU AGPL-3.0-or-later (`LICENSE`), the same license as KOReader, which the plugins run inside.
Third-party code keeps its own license: `gestures.koplugin` (KOReader, AGPL-3.0), `projecttitle.koplugin` (its upstream license), `mine/sh/VNC` (GPL-2.0, `COPYING`).
