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
# KoLauncher / KOReader Plugin Playground

Overview
This repository contains:
- KOReader plugins under mine/koreader/plugins (Lua, plus shell scripts), deployed to a Kindle over SSH.
- An Android launcher app under android/ (Kotlin, black/white, KOReader-style), built by CI into the `latest` release. See android/PLAN.record.md.
- Kindle side tools under mine/ (Alpine desktop scripts, VNC viewer, a Telegram bot server in Python).
- docs/blochLab.html, a single-file Bloch sphere viewer. See ORCHESTRATION.record.md.

Design goals: one layout and behavior on every device; mostly black pixels (cheap on Super AMOLED); no or minimal animation (Kindle E-ink refresh is slow).


Tech stack
- Languages: Lua (KOReader plugins, LuaJIT runtime), POSIX sh (BusyBox ash on Kindle), Kotlin (Android), Windows Batch (deployment).
- Target devices: Kindle with KOReader; Android phone (Fold 5) for the launcher.


Project structure
- mine/koreader/plugins/ — KOReader plugins (each *.koplugin has _meta.lua + main.lua):
  - estekhareh.koplugin — picks a row from source.csv with rand.sh and shows it.
  - launcher.koplugin — create and run user shell scripts from KOReader.
  - kualrunner.koplugin — run KUAL-style search bar codes (e.g. ;un).
  - usbauto.koplugin — enter USB Mass Storage automatically when a cable is connected.
  - AndroidInputBridge.koplugin — use a nearby Android device as an input device.
  - cheatsheet.koplugin, replace.koplugin, gestures.koplugin, projecttitle.koplugin.
- android/ — the KoLauncher Android app.
- inject.bat — deploys every plugin to the Kindle.
- inject_single.bat — deploys one plugin to the Kindle.
- tests/ — lint and shell tests (see Testing).
- .compiled/ — local staging copy made by the inject scripts (git-ignored).


Deploying plugins to the Kindle (Windows)
The Kindle needs an SSH server (e.g. USBNetwork / KOReader SSH) reachable over Wi-Fi; defaults are root@192.168.218.78 port 2222, remote path /mnt/us/koreader.

- All plugins: `inject.bat [KindleIP]`
  1. Mirrors mine\koreader\plugins into .compiled\koreader\plugins (skips each plugin's `data` folder).
  2. Copies .compiled\koreader\plugins to /mnt/us/koreader/plugins on the Kindle with scp.
  3. Optionally opens an SSH shell.
- One plugin: `inject_single.bat <plugin_folder_name> [KindleIP]`, e.g. `inject_single.bat estekhareh.koplugin`.

Use SSH keys to skip the password prompt (steps are in the comments of both scripts). Restart KOReader after deploying.


Estekhareh plugin and rand.sh
- KOReader runs `sh rand.sh` (BusyBox ash on Kindle), so rand.sh is POSIX sh, not bash.
- `rand.sh` picks a random odd number N in 1..603 and prints N, then each column of its CSV row on its own line.
- `rand.sh N` prints entry N (odd, 1..603). The plugin uses this when you ask for a specific number.
- CSV selection order: a non-numeric first argument (CSV path), then the CSV_FILE environment variable, then source.csv next to rand.sh.
- Exit codes: 0 printed, 1 CSV not found, 2 invalid index or row not in CSV.

Run it locally:
  sh mine/koreader/plugins/estekhareh.koplugin/rand.sh
  sh mine/koreader/plugins/estekhareh.koplugin/rand.sh 5
  CSV_FILE=path/to/your.csv sh mine/koreader/plugins/estekhareh.koplugin/rand.sh


Android launcher
CI (.github/workflows/android.yml) builds KoLauncher-debug.apk on every push to master and publishes it to the `latest` release. Install it, then ☰ > Set as default launcher. Plan and next steps: android/PLAN.record.md.


Testing
- `sh tests/lint.sh` — every Lua file compiles under LuaJIT, every shell script passes shellcheck (error level). Needs luajit and shellcheck.
- `sh tests/rand_sh_test.sh` — tests rand.sh (index pick, CSV override, trimming, bad input, random range). `SHELL_UNDER_TEST="busybox sh" sh tests/rand_sh_test.sh` runs it under BusyBox ash like the Kindle.
- CI (.github/workflows/checks.yml) runs both on every push and pull request.
- On device: deploy, open KOReader, run Estekhareh from the menu, try a random pick and a specific number.


Known limitations
- Plugins that need Kindle-only paths (/mnt/us, KUAL, USB mode) can only be tested on the device.
- rand.sh needs awk, head, tr, cut, sed and /dev/urandom; BusyBox on Kindle provides them.


License
No license: this is personal-use code, all rights reserved. Third-party parts keep their own licenses and notices: gestures.koplugin and projecttitle.koplugin derive from KOReader (AGPL-3.0), and mine/sh/VNC ships its own COPYING (GPL).
