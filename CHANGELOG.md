# Changelog

**English** · [Español](CHANGELOG.es.md)

All notable changes to MyPrompter are documented here.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/)
and this project follows [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Changed

- On the PC cover, the **+** button and the title are centred, and the name starts on the same line as in the other My programs and passes behind the cards.

## [2.1.1] · 2027-01-01

### Changed

- When you introduce yourself, «soy» (I am) and your name are shown in red, on the phone and on the PC: «Hola, **soy Juan**». The name has to be capitalised. The key word of each sentence is still shown in red.

## [2.1.0] · 2027-01-01

### Added

- Settings, in the gear at the bottom right, on the phone and on the PC: the colour of the screen, the authors and the version. Black is the default; then come six colours, white and the eyedropper, to pick any other. It is remembered.
- The shared interface of the My programs: the cover with the video covers and the big name in a thin line, the grid behind everything and the gradient of the colour from the bottom corner.

### Changed

- On the PC, the main button is called **Vídeo nuevo** (new video) and the name is on the cover.
- On the phone, the **Vídeo** button sits further away from the scripts.

## [2.0.0] · 2026-12-28

### Added

- The word agent: it reads the whole script, finds its topic and puts the important word of each sentence in red. On the phone and on the PC, offline.
- Horizontal teleprompter on the phone: turn it sideways on the recording screen to read the script in full screen, with no camera and no recording. Turn it upright to go back to the camera.
- MyPrompter for PC: horizontal, full-screen teleprompter that reads the `.md` scripts in a folder. You can write them in the window and watch the videos that arrive. Each card has a menu: edit, copy text and delete, with undo.
- Icon with a red edge, on the phone and the PC. The desktop one is set and updated by itself.
- On the PC, a single logo, small and grey, with a red dot.
- **Hechos** (done) on the PC too: a script recorded on the phone moves there on its own.
- The phone and the PC pair over Wi-Fi with a code. Scripts are the same on both: what you create, edit or delete on one carries over to the other. The sync icon sends the videos to the PC. You can pair several phones.
- The title of a script is the name of its `.md` file: change one and the other changes, in the folder, the program and the phone.
- In horizontal, lines break by meaning: no single words left alone, and no lines ending in a short linking word.
- While reading, the text is aligned to the left, next to the mark, and the key word of each sentence is shown in red.
- While recording, the teleprompter background lets a little of the camera show through.
- While recording, a small timer sits at the top right, by the camera, and the buttons are higher up.
- Pause button while recording, above the stop button: it pauses only the text and carries on from there. The video and the timer keep going.
- The teleprompter can be moved around the screen while recording: turn it on beforehand, on the script screen, with the four-arrow icon.
- A soft grey circle grows behind the coloured dots and the red dot on each script.
- Icons on the save and repeat buttons.
- New main screen, matching the PC one: scripts as cards, with the start of the text and how long they take.

### Changed

- New logo, shared by the My family: the rounded “m” with its dot. On the phone, on the PC and in the icons.
- The main card shows the name behind the scripts and a motto under the title.
- The time is set with the clock, to the right of the name, on the phone and the PC: when it is reached, the green dot turns red. One minute by default.
- Scripts go from oldest to newest, with **#MyPrompter** first.
- The main button is now called **Vídeo** (video).
- The menu of a script is now just edit, copy text and delete.

## [1.4.0] · 2026-12-27

### Added

- Logo on the main screen when there are no scripts: tap it to load the sample script, **#MyPrompter**.
- Press and hold a script in the list to edit it, copy its text or delete it.
- Press and hold the text inside a script to copy all of it, select a part or delete it.
- Swipe to switch between **Por grabar** (to record) and **Hechos** (done).
- Swipe a card to the left to reveal the bin; swipe it more than halfway to delete it.
- Automated tests on a virtual phone before each APK is published.
- During the countdown, the 1 flashes red when the camera starts recording, a third of a second after it appears. The text starts a second and a half later.
- Speed button on the recording screen: **1×**, slow (red border) and fast (green border), with a speedometer. It is remembered, and the length of the script is worked out from it.
- Red line with a dot in the middle, below the last line of the script, to show that it has finished.
- Notice with **Deshacer** (undo) after deleting a script or its text, instead of asking every time.

### Changed

- The main button is now called **Nuevo vídeo** (new video) and has an icon.
- The Hechos tab shows the logo when it is empty.
- Back and delete are round icons, as on the recording screen. The bin clears the script without leaving the screen.
- In a script from Hechos, only **Guardar** (save) and **Volver a grabar** (record again) are left at the bottom. To move it back to Por grabar, press and hold it in the list.
- Scripts are no longer included in the Android backup: they stay on the phone ([#2](https://github.com/juangalisteo/myprompter/pull/2), @juanmacasado).
- Pull requests are tested before they are accepted, and there are tests for the calculations ([#3](https://github.com/juangalisteo/myprompter/pull/3) and [#5](https://github.com/juangalisteo/myprompter/pull/5), @juanmacasado).
- Saving with no text shows a notice instead of leaving the screen.
- Smaller cards, with the script name and a round record button, in both tabs.
- The sample script no longer appears on its own after installing the app.

### Fixed

- The menu of a card near the bottom was cut off: it now opens upwards.
- When reviewing a take, the phone's navigation bar could cover the buttons.
- On the recording screen, the back button was hard to see over a light background: it now has a dark see-through background, like the timer.
- Leaving the app while reviewing a take: the video goes silent and carries on where it was when you return ([#1](https://github.com/juangalisteo/myprompter/pull/1), @juanmacasado).

## [1.3.0] · 2026-12-27

### Added

- Paste icon inside the script box: adds the copied text with one tap. It is shown while the box is empty.
- One-minute sample script included with the app.

### Changed

- The text always scrolls at the same speed, about 150 words per minute. Before, a short script scrolled more slowly to fill the chosen time.
- The chosen time no longer changes the speed: it sets the green or red dot on the timer.
- While you write, the app shows how long the script lasts and warns you if it is over the time.
- The empty list only says "Aún no tienes guiones" (you have no scripts yet).

## [1.2.2] · 2026-12-27

### Changed

- **3, 2, 1** countdown, without GO!. The camera starts recording on the 1 and the text starts one second later.
- The timer counts from the start of the recording, so it shows the length of the video.
- The text allows for that second, so the whole video lasts the chosen time.

## [1.2.1] · 2026-12-27

### Changed

- The button to set another length is a clock icon. Once you choose a time, the button is highlighted and shows it.

## [1.2.0] · 2026-12-27

### Changed

- **3, 2, 1, GO!** countdown. The camera starts recording on the 2 and the text starts on GO!, so the video has about two seconds of lead-in.
- If you stop before GO!, the take is discarded and you start again.

## [1.1.0] · 2026-12-27

### Added

- Round back button, to the right of the record button. It is hidden while recording.
- **Sin límite** (no limit) length: the script scrolls at a comfortable pace, about 150 words per minute.

### Changed

- The timer only shows the elapsed time, with a coloured dot: green on time, red if you go over and grey with no limit.
- Lengths: 1, 2 or 5 minutes, another time, or no limit.

## [1.0.2] · 2026-12-27

### Changed

- When recording, the script starts right where the picture starts, without covering the black strip above it, and 3 lines are shown.

## [1.0.1] · 2026-12-27

### Changed

- The name used to save the script and the video has its own box, with a coral red border.

## [1.0.0] · 2026-12-27

First version.

### Added

- Script list with two tabs: **Por grabar** (to record) and **Hechos** (done).
- Editor with title, text and length (1, 2, 3, 5 minutes or another). It saves on its own when you leave.
- Warning when the text is too long for the chosen time, with a recommended length.
- Vertical recording with the front camera, up to Full HD, with a 3-second countdown.
- The script scrolls on its own, at the right speed for the chosen length. 4 lines are shown so your face is not covered, and the text does not appear in the video.
- Take review: watch it, repeat it or save it to the gallery (`Movies/MyPrompter`).
- The APK is built and published automatically with GitHub Actions.
