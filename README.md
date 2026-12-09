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
- KOReader plugins under mine/koreader/plugins (Lua, plus one Bash script).
- KoLauncher, an Android home-screen app under android/ (Kotlin, no dependencies), built by GitHub Actions.
- blochLab (docs/blochLab.html), a single-file page that draws embedding frames as Bloch spheres, with tests under tests/blochlab.
- Two Windows batch scripts (inject.bat, inject_single.bat) that copy the plugins to a Kindle over SSH.
- Assorted Kindle helpers under mine/ (VNC viewer, Alpine desktop scripts, a Telegram bot).

KOReader itself is not stored in this repository. Install KOReader on the device the usual way, then add these plugins.


Project structure
- mine/koreader/plugins/ — one folder per plugin; each is copied as-is to /mnt/us/koreader/plugins/ on the Kindle.
  - estekhareh.koplugin — "Estekhareh": runs rand.sh, which picks a row from source.csv and shows it.
  - launcher.koplugin — create and run your own shell scripts from KOReader.
  - kualrunner.koplugin — run KUAL-style search bar codes (e.g. ;un) from KOReader.
  - usbauto.koplugin — enter USB mass storage automatically when a cable is connected.
  - AndroidInputBridge.koplugin — use a nearby Android device as an input device.
  - cheatsheet.koplugin, replace.koplugin — work in progress.
  - gestures.koplugin — a modified copy of KOReader's own Gestures plugin.
  - projecttitle.koplugin — third-party "Project: Title" file browser (keeps its upstream license).
- android/ — KoLauncher app (see android/PLAN.record.md for its plan).
- docs/blochLab.html — blochLab (see ORCHESTRATION.record.md).
- tests/ — automated checks (see Testing).
- inject.bat — deploy every plugin. inject_single.bat — deploy one plugin.


Deploying the plugins (Windows)
Both scripts first mirror mine/koreader/plugins into a local, git-ignored .compiled/koreader/plugins folder (skipping each plugin's data/ folder so settings on the device are kept), then copy it to the Kindle with scp.
- Requirements: Windows with robocopy and the OpenSSH client (scp, ssh); a Kindle running an SSH server (e.g. USBNetwork) reachable on port 2222.
- inject.bat [KindleIP] — deploy all plugins. Default IP is 192.168.218.78.
- inject_single.bat <plugin_folder_name> [KindleIP] — deploy one plugin, e.g. inject_single.bat estekhareh.koplugin
- After copying rand.sh to the device for the first time, make it executable:
  chmod +x /mnt/us/koreader/plugins/estekhareh.koplugin/rand.sh


Estekhareh plugin and rand.sh
- main.lua registers the menu entries, finds its own folder, runs rand.sh and shows its output in an InfoMessage.
- rand.sh picks a pseudo-random odd number N in 1..603, prints N, then prints each column of the matching data row of source.csv on its own line.
- Usage (also works on Linux, macOS or WSL):
  ./rand.sh                 random row, from source.csv next to the script
  ./rand.sh 7               row for N=7 (N must be odd, 1..603)
  ./rand.sh path/to/file.csv
  CSV_FILE=path/to/file.csv ./rand.sh 7
- Exit codes: 0 printed, 1 CSV not found, 2 bad N or row missing.
- On the device it needs a shell with awk, head, tr and cut (KOReader on Kindle uses BusyBox, which has them).


KoLauncher (Android)
- Every push to master builds a debug APK and publishes it as the release tagged latest:
  https://github.com/TheMasihZn/KoLauncher/releases/tag/latest
- Pull requests are built too (without publishing), so a broken build shows on the PR.
- Pins live in launcher.csv (label,package,action,data,class) and can be edited in-app from ☰ > Edit pins.
- ☰ > Send to device sends text or a link straight to the laptop's eventsServer.py (POST <server>/add) when a server is set in ☰ > Device server; otherwise it opens the Android share sheet.


Testing
Run everything from the repository root:
- tests/run_all.sh — runs all of the checks below that your machine has the tools for.
- tests/rand_test.sh — rand.sh behaviour (fixed index, random index, CSV override, errors).
- tests/lua_syntax.sh — compiles every plugin .lua file with luajit (the Lua KOReader runs).
- shellcheck on rand.sh and tests/*.sh.
- tests/blochlab/ — blochLab export tests (QASM with and without Hadamard give the same state; C + Σ ronds rebuilds every frame). Run them with Docker:
  docker build -t blochlab-tests tests/blochlab && docker run --rm -v "$PWD:/repo" blochlab-tests
GitHub Actions runs the same checks on every push and pull request (.github/workflows/checks.yml).


License
This repository is licensed under the GNU Affero General Public License v3.0 or later (see LICENSE), the same license as KOReader, because it includes modified KOReader code (gestures.koplugin). projecttitle.koplugin keeps its upstream license.
