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
This repository holds two things that grow together:
- KOReader plugins for a Kindle (Lua + shell), under mine/koreader/plugins.
- An Android home-screen app (Kotlin, no dependencies), under android/, that works as Masih's launcher.
There is also blochLab (docs/blochLab.html), a single-file page that draws LLM state vectors on Bloch spheres.

KOReader itself is not stored here. The plugins are copied into an existing KOReader install on the device.


Project structure
- mine/koreader/plugins/*.koplugin — the KOReader plugins:
  - AndroidInputBridge — use an Android device nearby as an input device.
  - cheatsheet — cheat sheets (Data/, MDA/).
  - estekhareh — picks a row from source.csv with rand.sh and shows it.
  - gestures — gesture support (KOReader's own gestures plugin, kept here).
  - kualrunner — run KUAL-style search bar codes (e.g. ;un) from KOReader.
  - launcher — create and run user shell scripts from KOReader (the Kindle side of KoLauncher).
  - projecttitle — alternative file browser and history views.
  - replace — template for a new plugin (every field says REPLACE).
  - usbauto — enter USB Mass Storage automatically when a cable is connected.
- mine/Desktop/alpine — scripts to run an Alpine Linux chroot and kterm on the Kindle.
- android/ — the KoLauncher APK. Plan and progress: android/PLAN.record.md.
- docs/blochLab.html — blochLab. Tests in tests/blochlab.
- inject.bat — copy every plugin to .compiled/koreader/plugins, then scp them to the Kindle.
- inject_single.bat — the same for one plugin.
- ORCHESTRATION.record.md — work queue for any LLM that picks this up.


Deploy the plugins to the Kindle (Windows)
The Kindle needs an SSH server (port 2222, user root), as set in the scripts.
- All plugins:  inject.bat [kindle_ip]
- One plugin:   inject_single.bat <plugin_folder_name> [kindle_ip]
  Example:      inject_single.bat estekhareh.koplugin 192.168.218.78
Both scripts first mirror mine/koreader/plugins into .compiled/koreader/plugins (git-ignored, the plugin's data/ folder is skipped), then copy them to /mnt/us/koreader/plugins on the Kindle. The default IP is 192.168.218.78. Set up an SSH key once to skip the password prompt (see the comments in the scripts).

Without SSH: copy a plugin folder to <KindleDrive>\koreader\plugins\ over USB.


estekhareh plugin and rand.sh
- In KOReader, open the Est. menu entry and choose "Run rand.sh", or ask for a specific odd index.
- rand.sh picks an odd number N in 1..603 (or uses the one passed as the first argument) and prints N, then each column of data row (N+1)/2 of the CSV on its own line.
- CSV used: the first argument if it is not a number, else $CSV_FILE, else source.csv next to the script.
- It is POSIX sh (it runs under the Kindle's busybox sh) and needs awk, head, tr and cut.
- Exit codes: 0 ok, 1 CSV missing, 2 bad index or row not in the CSV.
  ./rand.sh            # random row
  ./rand.sh 5          # row for index 5
  CSV_FILE=other.csv ./rand.sh


Android launcher (android/)
- CI (.github/workflows/android.yml) builds a debug APK on every push to master and publishes it to the release tagged latest:
  https://github.com/TheMasihZn/KoLauncher/releases/tag/latest
- Pull requests get the same build, without the release.
- Pins live in launcher.csv (Android/data/io.github.themasihzn.kolauncher/files/), format label,package,action,data,class. Edit them in the app with ☰ > Edit pins.
- Send to device: set a LAN address with ☰ > Device address (e.g. http://192.168.1.20:8000/add). The text is then POSTed there directly; with no address, or if the POST fails, the Android share sheet opens instead.


Checks and tests
.github/workflows/checks.yml runs on every push and pull request:
- every .lua file is compiled with LuaJIT (syntax check, the same Lua KOReader runs),
- every .sh file is parsed with sh -n / bash -n,
- rand.sh is run against source.csv,
- the blochLab tests: tests/blochlab (pytest, Node, Qiskit Aer). They check that the OpenQASM export gives the same statevector with and without the Hadamard, and that C + Σ ronds rebuilds every frame.
Run the blochLab tests locally with
  pip install qiskit qiskit-aer pytest numpy && python -m pytest tests/blochlab
or with Docker:
  docker build -t blochlab-tests -f tests/blochlab/Dockerfile . && docker run --rm blochlab-tests


License
No license file yet. Third-party plugins kept here (gestures from KOReader, projecttitle) stay under their own licenses.
