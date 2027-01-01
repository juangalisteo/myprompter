<p align="center">
  <img src="docs/banner.svg" alt="MyPrompter · Your script, next to the camera" width="100%">
</p>

<p align="center">
  <b>English</b> · <a href="README.es.md">Español</a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/version-2.1.0-FF6B57?style=flat-square&labelColor=121214" alt="Version 2.1.0">
  <img src="https://img.shields.io/badge/Android-8%2B-FF6B57?style=flat-square&labelColor=121214" alt="Android 8 or later">
  <img src="https://img.shields.io/badge/Kotlin-2.0-FF6B57?style=flat-square&labelColor=121214" alt="Kotlin 2.0">
  <img src="https://img.shields.io/badge/license-GPL--3.0-FF6B57?style=flat-square&labelColor=121214" alt="GPL-3.0 license">
</p>

<p align="center">
  <b>A teleprompter for Android that records you while you read.</b><br>
  Write your script and press <b>Grabar</b> (record).<br>
  The text scrolls on its own next to the camera and does not appear in the video.
</p>

<p align="center">
  <img src="docs/capturas/guiones.png" alt="Script list" width="200">
  <img src="docs/capturas/editar.png" alt="Writing a script" width="200">
  <img src="docs/capturas/grabar.png" alt="Recording screen, with the script next to the camera" width="200">
  <img src="docs/capturas/menu.png" alt="Menu shown when you press and hold a script" width="200">
</p>

<p align="center"><sub>On the recording screen, the background is a sample drawing.</sub></p>

> [!NOTE]
> The app itself is in Spanish. This page gives each button's name with its meaning in English.

---

## Contents

- [Why it exists](#why-it-exists)
- [Features](#features)
- [Requirements](#requirements)
- [Installation](#installation)
- [How to use it](#how-to-use-it)
- [MyPrompter for PC](#myprompter-for-pc)
- [How it works inside](#how-it-works-inside)
- [Permissions and privacy](#permissions-and-privacy)
- [Project structure](#project-structure)
- [Tech stack](#tech-stack)
- [Build and test](#build-and-test)
- [Design](#design)
- [Roadmap](#roadmap)
- [Authors](#authors)
- [License](#license)

---

## Why it exists

Recording yourself talking to a camera forces a choice: learn the text by heart, or read it from somewhere else and let your eyes wander. MyPrompter puts the script on the same screen you record with, right by the camera, and scrolls it at a comfortable pace.

## Features

| | |
|---|---|
| **Your scripts** | Two tabs, **Por grabar** (to record) and **Hechos** (done). Tap or swipe to switch. When you save a video, its script moves to Hechos, where you can edit it or record it again. |
| **Text next to the camera** | 4 lines are shown at the top, near the lens, so your eyes stay on the camera and your face is not covered. They do not appear in the video. |
| **Speed** | The text scrolls at a constant pace, about 150 words per minute. The **1×** button on the recording screen makes it slower (red border, about 112 words) or faster (green border, about 169). Your choice is remembered. |
| **Horizontal** | Turn the phone sideways on the recording screen to read the script in full screen, with no camera and no recording. Upright, the camera is back. |
| **With your PC** | A Windows program with the same teleprompter. Scripts you save on the PC show up on the phone, and an icon sends the videos to the PC over Wi-Fi. |
| **Settings** | The gear at the bottom right, on the phone and on the PC, changes the colour of the screen. Black is the default; then come six colours, white and the eyedropper, to pick any other. |
| **Time** | One minute by default. Change it with the red clock, to the right of the name: when it is reached, the dot turns red. The card shows how long the text takes. |
| **Colour-coded timer** | The current length of the video, with a dot: grey before you start, green if you are on time and red once the script's time is reached. |
| **Countdown** | 3, 2, 1. Recording starts during the 1, which flashes red to let you know, and leaves a short lead-in. |
| **Pause** | The button above the stop button pauses only the text; press it again to carry on. The video and the timer keep going. |
| **Move the teleprompter** | With the four-arrow icon, next to the clock, on the script screen. Grey means locked at the top; green lets you drag it with your finger while recording. |
| **Recording** | Vertical, with the front camera, sound and up to Full HD. |
| **Review** | Watch the take and decide: repeat it (arrow) or save it to the gallery (floppy disk). |
| **One-tap paste** | An icon adds the text you have copied to the script. |
| **Press-and-hold menus** | On a script: edit it, copy its text or delete it. On the text: copy all of it, select a part or delete it. |
| **Swipe to delete** | Swipe a card to the left to reveal the bin. To switch tabs with your finger, swipe on the empty area. |
| **Undo** | After deleting something you have a few seconds to get it back with **Deshacer** (undo). |
| **Sample script** | When the list is empty, tap the logo to load a one-minute script and try the app. |

## Requirements

- **Android 8 or later**
- Camera and microphone

## Installation

1. On your phone, open the latest version under **[Releases](../../releases)** and download `MyPrompter.apk`.
2. Open it and allow installing apps from this source when Android asks.
3. The first time you record, accept the permissions.

To update, install the new APK over the old one: your scripts are kept.

## How to use it

1. **01 · Script**: press **Vídeo** (video), give it a name and write the text, or tap the paste icon if you have already copied it.
2. **02 · Time**: one minute unless you say otherwise. To change it, tap the red clock and spin the minute and second wheels, or tap a number and type it.
3. **03 · Record**: choose the speed with the button on the left and press the round button. After 3, 2, 1, read the line next to the red mark.
4. Press the button again to stop. When the time is reached, the timer's dot turns red, but the recording does not stop on its own.
5. **04 · Save**: watch the take and save it, or repeat it. Videos go to `Movies/MyPrompter`, named with the script name, date and time.

In both tabs, tap a script's name to **edit** it or the round button to go straight to **recording** it. To delete one, swipe its card to the left.

> [!TIP]
> Do not record the screen while you use MyPrompter: both apps ask for the microphone and one of them may end up with no sound.

## MyPrompter for PC

<p align="center">
  <img src="docs/capturas/pc.png" alt="MyPrompter for PC window" width="420">
  <img src="docs/capturas/pc_leer.png" alt="Full-screen teleprompter" width="260">
</p>

1. Download `MyPrompter-PC.zip` from **[Releases](../../releases)** and unzip it. It needs Windows and [Python 3.13](https://www.python.org/downloads/), with *Add Python to PATH* ticked.
2. Run `01_ABRIR.cmd` (open): the icon appears on your desktop by itself.
3. Press **Vídeo nuevo** (new video) to write one, drag a `.md` onto the window or save it in the `GUIONES` folder. The file name is the title; the file holds only the text.
4. The three dots on a card, or a right click, open its menu: edit, copy the text or delete. Deleted items go to the Windows recycle bin.
5. The triangle on each script opens the teleprompter in full screen. The space bar starts and stops it, and Escape goes back to the list.

**Pairing the phone** (only once): with both on the same Wi-Fi, tap the sync icon on the phone and type the code shown in the PC window. If Windows asks about the network, allow private networks.

From then on, with the app open and the PC on, the scripts are the same on the phone, in the program and in the folder: whatever you create, edit or delete in one place carries over to the others. The ones you record move to **Hechos** (done) on both. The icon also sends the videos to the `VIDEOS` folder. Deleted scripts go to the Windows recycle bin. If you edit the same script on both at once, both versions are kept. Videos are never deleted from one place to the other.

## How it works inside

| | |
|---|---|
| **The text is not in the video** | It is a layer on the screen. The camera records separately, without going through it. |
| **Speed** | 1.2 lines per second at normal speed. It is worked out on every frame from the real time, so it does not fall behind even on a slow phone. |
| **Start** | The timer starts when the camera reports that it is recording. The text starts a second and a half later. |
| **Takes** | They are recorded in a private folder. They only reach the gallery if you press Guardar; repeating deletes them. |
| **If you get a call** | The take is cut, but the app tries to keep it so you can decide. |
| **Scripts** | Stored in an SQLite database. They are saved on their own when you leave the screen. |

## Permissions and privacy

| Permission | Purpose |
|---|---|
| **Camera and microphone** | Recording the video |
| **Storage** | Saving to the gallery. Only requested on Android 9 or earlier |
| **Network** | Talking to your PC over Wi-Fi |

MyPrompter does not ask for an account or send anything to the Internet: scripts and videos stay on your phone and, if you pair them, on your PC. The connection needs a key, but it is not encrypted: use it on your home Wi-Fi, not on a public one. They are not part of the Android backup either, so they do not move to a new phone on their own. The paste icon only reads the copied text when you tap it.

## Project structure

```
MYPROMPTER
├── .github/
│   ├── workflows/apk.yml         Tests, builds and publishes the APK
│   ├── workflows/pruebas.yml     Tests on a virtual phone
│   └── probar.sh                 Installs the app, tests it and takes screenshots
├── app/
│   ├── build.gradle.kts          Version and dependencies
│   └── src/
│       ├── main/
│       │   ├── java/…/myprompter/
│       │   │   ├── ListaActivity.kt    Tabs and scripts
│       │   │   ├── Interfaz.kt         Grid, gradient and cover of the My brand
│       │   │   ├── Ajustes.kt          Screen colour and eyedropper
│       │   │   ├── EditarActivity.kt   Title and text
│       │   │   ├── GrabarActivity.kt   Camera, text and review
│       │   │   ├── Avisos.kt           Menus and notices with undo
│       │   │   ├── FilaDeslizable.kt   Swipe-to-delete card
│       │   │   ├── BaseDatos.kt        Scripts in SQLite
│       │   │   ├── Galeria.kt          Saves the video
│       │   │   ├── Guion.kt            Data and time calculation
│       │   │   ├── LeerActivity.kt      Horizontal teleprompter
│       │   │   ├── Giro.kt              Detects when the phone is turned
│       │   │   ├── Mover.kt             Locked or movable teleprompter
│       │   │   ├── VentanaTexto.kt      The window the text is read through
│       │   │   ├── Rojas.kt             Words in red
│       │   │   ├── Punto.kt             Coloured time dot
│       │   │   ├── Rueda.kt             Wheels to set the time
│       │   │   ├── Pc.kt                Talks to the PC
│       │   │   ├── Sincronizar.kt       Syncs scripts and sends videos
│       │   │   ├── Reparto.kt           Works out which script changed
│       │   │   └── Velocidad.kt        Text speeds
│       │   └── res/              Screens, colours, texts and icons
│       ├── test/                 Calculation tests
│       └── androidTest/          Tests on the virtual phone
├── pc/                           Windows program (Python and a local web page)
├── docs/                         Banners and screenshots
├── firma/                        Test signature for the APK
├── README.md / README.es.md     This document (English / Spanish)
├── CHANGELOG.md / CHANGELOG.es.md
└── LICENSE
```

## Tech stack

| | |
|---|---|
| **Kotlin** | App language, with native Android views |
| **CameraX** | Camera and video recording |
| **Python** | Windows program, with nothing else to install |
| **ViewPager2** | Swipeable tabs |
| **SQLite** | Script database |
| **UI Automator** | Tests that use the app the way a person would |
| **GitHub Actions** | Tests the app, builds the APK and publishes it under Releases |

## Build and test

Every code change to `main` first goes through a virtual phone with Android 10 and a 1080 × 2340 screen. If anything fails, the APK is not published. Pull requests are tested too. The tests cover the whole app:

- Writing, pasting, clearing, undoing and saving a script.
- The press-and-hold menus, also with a full list, and switching tabs by swiping.
- Swiping a card to delete it, in both tabs.
- Recording a take, checking that it has picture and sound, and that it reaches the gallery.
- Changing the colour in the settings, picking another with the eyedropper and checking it is remembered.
- Leaving the app while reviewing a take: it goes silent, and carries on when you return.

The screenshots from the latest test are in the [`capturas`](../../tree/capturas) branch.

To build it on your computer you need JDK 17, the Android 35 SDK and Gradle 8.9:

```bash
gradle :app:assembleDebug
```

The APK is created in `app/build/outputs/apk/debug/`. The version is changed in `app/build.gradle.kts`, together with `CHANGELOG.md` and `CHANGELOG.es.md`.

> [!NOTE]
> The signature in `firma/` is public and only meant for testing. Publishing the app in a store would require a private one.

## Design

Dark background with a grid and a single signal colour, coral red. It uses the shared interface of the **My** programs: the cover, the gear and the settings are the same in all of them, and each one has its own colour. On the PC it lives in `pc/APP/web/my/`. It follows the same idea as my other programs: [VideoFetch](https://github.com/juangalisteo/videofetch), [StreamFetch](https://github.com/juangalisteo/streamfetch) and [Project Manager](https://github.com/juangalisteo/projectmanager).

| Colour | Use |
|---|---|
| ![#0B0B0C](https://img.shields.io/badge/%20-0B0B0C-0B0B0C?style=flat-square) `#0B0B0C` | Background |
| ![#151516](https://img.shields.io/badge/%20-151516-151516?style=flat-square) `#151516` | Cards |
| ![#EEEEF0](https://img.shields.io/badge/%20-EEEEF0-EEEEF0?style=flat-square) `#EEEEF0` | Text |
| ![#ABABB2](https://img.shields.io/badge/%20-ABABB2-ABABB2?style=flat-square) `#ABABB2` | Secondary text |
| ![#FF6B57](https://img.shields.io/badge/%20-FF6B57-FF6B57?style=flat-square) `#FF6B57` | Accent: *Grabar* button, reading mark and selected options |

## Roadmap

- [ ] Text size
- [ ] Rear camera

## Authors

| | Role | GitHub |
|---|---|---|
| **Juan Bautista Galisteo Marqués** | Author and project lead | [@juangalisteo](https://github.com/juangalisteo) |
| **juanmacasado** | Collaborator | [@juanmacasado](https://github.com/juanmacasado) |

## License

Released under the **GNU General Public License v3.0** (GPL-3.0-or-later). See the [LICENSE](LICENSE) file.

You may use, study, share and modify MyPrompter. If you distribute a modified version, it must also be released under the GPL and with its source code.

The covers on the main card (`fondo.jpg`) come from Juan Galisteo's videos, and the My name and logo are his: they are not covered by the GPL. If you publish your own version, use your own.

Copyright © 2026-2027 Juan Bautista Galisteo Marqués and juanmacasado.

<p align="center"><sub>MyPrompter v2.1.0 · Juan Bautista Galisteo Marqués and juanmacasado</sub></p>
