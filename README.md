# Monjaro Music

A folder-based player for music and audiobooks on the Geely Monjaro head unit. It started as a fork of Minimalist Music Player and now targets only the Monjaro: the central screen and the passenger screen, 1920×720 at 160 dpi.

The screen has two cards. The left one shows what plays: the cover, the seek bar, the controls, the volume and what comes next. The right one is the library: folders on the internal memory and on USB drives. In its place you can open the play queue, the chapters of the current track, its cover at full size, or the settings.

The app also works in either part of the Monjaro split screen. In the wide part both cards stay, with a smaller player. In the narrow part they take turns: a folder button under the player opens the library, and a mini player under the library brings the player back.

What it does:

- Plays a folder from the track you tap. The queue can be opened, edited and cleared.
- Long-press tracks to select them, then play them, add them to the queue or delete the files.
- Reads chapters from MP3 (ID3 `CHAP`), M4B and M4A (Nero `chpl` or a QuickTime chapter track) and Ogg, Opus and FLAC (`CHAPTERxxx` tags) without extra libraries. With chapters the seek bar covers the current chapter, and "previous" and "next" move between chapters.
- Shows the cover stored in the file, or a `cover.jpg` or `folder.jpg` next to it, and passes it to the system media widget.
- Follows the car's day and night mode.

The settings open an About panel with the author, the source code and a QR code for tips. The same page is published at [dezzk.github.io/monjaro-music](https://dezzk.github.io/monjaro-music/) from the `docs` folder. The repository holds only a placeholder for the code: the Pages workflow writes the real one from the `DONATION_QR_BASE64` secret, and the app downloads it from the page and keeps the last copy for when there is no internet.

Licensed under GPL-3.0, see [LICENSE.md](LICENSE.md).
