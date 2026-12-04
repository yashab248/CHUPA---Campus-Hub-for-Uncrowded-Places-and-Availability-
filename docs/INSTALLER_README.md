# CHUPA standalone app (no IntelliJ, Gradle or separate server needed)

`CHUPA.exe` starts the Java backend and the desktop window together. Closing the window shuts
everything down.

## Build it (once, on any Windows PC with a JDK 17+ — 21 recommended)

1. Double-click **`BUILD_EXE_WINDOWS.bat`** (first run downloads Gradle, needs internet).
2. When it finishes:
   * `build\jpackage\app\CHUPA\CHUPA.exe` — run it right away.
   * `build\distributions\CHUPA-portable.zip` — send this to anyone.
   * `build\jpackage\installer\CHUPA-1.0.0.exe` — a Setup installer with Start-menu and desktop
     shortcuts. Only produced if the free WiX Toolset 3.x is installed.

No Windows machine handy? Push the repo to GitHub, open **Actions → Build Windows app → Run
workflow**, and download the `CHUPA-windows` artifact.

## Run it (what your audience does)

Unzip `CHUPA-portable.zip` completely (right-click → Extract All, don't run it from inside the
zip) and double-click `CHUPA\CHUPA.exe`. No Java install needed: the app carries its own runtime.
Windows may say "Windows protected your PC" because the app isn't code-signed: **More info → Run anyway**.

## What changed in the code

* `ChupaLauncher` (new) — single entry point: seeds data, starts `StudySpotServer`, opens the window.
* `ChupaStorage` (new) — per-user data folder and first-run data copy.
* `StudySpotServer.setLoopbackOnly(true)` — the installed app only listens on 127.0.0.1, so there is
  no Windows Firewall prompt and nothing is exposed to the network. Default behaviour is unchanged.
* `ChupaEmbeddedDesktop.onClosed(...)` — lets the launcher stop the server when the window closes.
* `build.gradle` — `runApp`, `stageApp`, `packageApp`, `zipApp`, `packageInstaller` tasks.

## Where the installed app keeps its files

`%LOCALAPPDATA%\CHUPA\` — `data\` (community reports, ratings, uploaded photos) and `chupa.log`
(look here first if something goes wrong). The catalog (`study_spaces.json`) is refreshed from the
app on every launch; user-made data is never overwritten. Delete the folder for a fresh start.

## Developing

`gradlew runApp` runs the same launcher from source using the project's own `data/` folder.
The old `runServer` + `runDesktop` workflow still works.
