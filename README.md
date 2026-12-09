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

Overview
- mine/koreader/plugins/ — custom KOReader plugins (Lua), deployed to a Kindle.
- android/ — KoLauncher Android launcher app (Kotlin, no deps). Plan: android/PLAN.record.md.
- docs/blochLab.html — single-file Bloch sphere / treemap viewer for embedding frames, exports OpenQASM and .rond.
- mine/sh, mine/Desktop, mine/py — Kindle shell tools (VNC, Alpine), and a Telegram bot.
- ORCHESTRATION.record.md — what is left to do, in order.

Project structure
- mine/koreader/plugins/<name>.koplugin — one folder per plugin (main.lua + _meta.lua):
  - launcher.koplugin — create and run user shell scripts from KOReader.
  - estekhareh.koplugin — runs rand.sh to pick a row from source.csv and shows it.
  - kualrunner.koplugin — run KUAL-style search bar codes (e.g. ;un).
  - usbauto.koplugin — enter USB mass storage automatically when a cable is plugged in.
  - AndroidInputBridge.koplugin — use a nearby Android device as input.
  - cheatsheet.koplugin, gestures.koplugin, projecttitle.koplugin (Project: Title), replace.koplugin (plugin template).
- .compiled/koreader/ — local staging copy made by inject.bat (git-ignored, never committed).
- inject.bat / inject_single.bat — Windows deploy scripts.
- tests/ — automated checks (see Testing).

Deploy plugins to the Kindle (Windows)
- inject.bat [ip] — mirrors every plugin from mine/koreader/plugins to .compiled/koreader/plugins (skips data/),
  then copies them with scp to root@<ip>:/mnt/us/koreader/plugins (default ip 192.168.218.78, port 2222).
- inject_single.bat <plugin_folder> [ip] — same for one plugin, e.g. inject_single.bat estekhareh.koplugin.
- Needs OpenSSH (scp/ssh) on Windows and an SSH server on the Kindle. Tip: add your SSH key to /root/.ssh/authorized_keys.
- Layout is settled: the scripts read from mine/ and stage into the ignored .compiled/, so no KOReader tree is kept in git.

estekhareh rand.sh
- Picks a pseudo-random odd row (1..603) of a CSV and prints each column on its own line.
- CSV choice: first argument, else $CSV_FILE, else source.csv next to rand.sh.
- Needs awk, head, tr, cut (BusyBox on Kindle has them). chmod +x rand.sh after copying.

Android launcher
- Built by .github/workflows/android.yml on every push to master; APK published at the `latest` release.

Testing
- tests/check_scripts.sh — compiles every plugin .lua with LuaJIT (KOReader's runtime) and runs bash -n + shellcheck on every .sh.
- tests/test_qasm.py — runs blochLab's real export code in Node and checks with Qiskit + Aer that
  (a) the QASM with and without Hadamard gives the same state, and the intended one, and
  (b) C + Σ ronds rebuilds every frame exactly.
  Run: pip install qiskit qiskit-aer pytest && pytest -q tests  (needs node)
  Or Docker: docker build -t blochlab-tests -f tests/Dockerfile . && docker run --rm blochlab-tests
- CI: .github/workflows/tests.yml runs both on every push and pull request.
- Plugin behaviour itself still needs a device: install, open KOReader, use the menu entry.

Known limitations
- Plugin UI code needs the KOReader runtime, so it is only syntax-checked, not unit-tested.
- rand.sh relies on awk, head, tr, cut on the device.

License
- GPL-3.0 for this repository's own code (see LICENSE).
- Third-party parts keep their own licenses: KOReader code and gestures.koplugin (AGPL-3.0),
  Project: Title (projecttitle.koplugin, its own license), mine/sh/VNC (see its COPYING), usbauto (MIT, per its _meta.lua).
