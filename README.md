# Monjaro Music

A folder-based player for music and audiobooks on the Geely Monjaro head unit. It started as a fork of Minimalist Music Player and now targets only the Monjaro: the central screen and the passenger screen, 1920×720 at 160 dpi.

The screen has two cards. The left one shows what plays: the cover, the seek bar, the controls, the volume and what comes next. The right one is the library: folders on the internal memory and on USB drives. In its place you can open the play queue, the chapters of the current track, its cover at full size, or the settings.

The app also works in either part of the Monjaro split screen. In the wide part both cards stay, with a smaller player. In the narrow part they take turns: a folder button under the player opens the library, and a mini player under the library brings the player back.

A Radio button next to the library's search switches both cards to the car's FM and AM radio. The left card shows the frequency, the station's RDS name and radio text, a tuning scale with the favorites marked on it, the seek and step buttons and the band. The right one lists the favorites or every station found, and refreshes the list. The head unit's multimedia app (`com.ecarx.multimedia`) runs the tuner and the sound; Monjaro Music sends it commands through the service it offers to other apps and shares its favorites. The sound follows the screen: opening the radio turns it on, and going back to the music while the radio plays pauses it and resumes the track. The steering wheel's keys control whichever of the two is on the screen (`SoundTurn` keeps that), unless another app has taken the sound; the multimedia app hears them too, so the player tells it to let go of them whenever the music takes over. After the car was stopped neither the radio nor the music goes on by itself, although the multimedia app may still answer that the radio plays. The first press of play/pause on the wheel starts the one on the screen, if some app shows the player; while another app plays, the press is left to it (`OtherSound`). A phone call can silence the radio without a word from the service, so while the radio plays the app asks it every couple of seconds whether it still does. After a call, a play/pause press that nothing answers starts whichever of the two has the turn, and if the radio turns the play down, the app takes the audio focus, hands it straight back and tries once more. On a head unit without that service the button does not show.

What it does:

- Plays a folder from the track you tap. The queue can be opened, edited and cleared.
- Long-press tracks to select them, then play them, add them to the queue or delete the files.
- Reads chapters from MP3 (ID3 `CHAP`), M4B and M4A (Nero `chpl` or a QuickTime chapter track) and Ogg, Opus and FLAC (`CHAPTERxxx` tags) without extra libraries. With chapters the seek bar covers the current chapter, and "previous" and "next" move between chapters.
- Shows the cover stored in the file, or a `cover.jpg` or `folder.jpg` next to it, and passes it to the system media widget.
- Pauses for a phone call, or when another app borrows the sound for a while, and goes on with the track afterwards.
- Follows the car's day and night mode.

The settings open an About panel with the author, the source code and a QR code for tips. The same page is published at [dezzk.github.io/monjaro-music](https://dezzk.github.io/monjaro-music/) from the `docs` folder. The repository holds only a placeholder for the code: the Pages workflow writes the real one from the `DONATION_QR_BASE64` secret, and the app downloads it from the page and keeps the last copy for when there is no internet.

## How it is built

Four Gradle modules, each depending only on the ones below it:

- `:app` is the program. `MusicPlayer` is the only object that plays music and the only one that knows what plays; `Radio` is the same for the head unit's radio. The window, the notification, the media session and other apps show their state and send them commands. `PlaybackService` keeps the process in the foreground and does not decide anything. `SavedState` is everything kept between launches.
- `:cards` is the music window without the app around it: `MusicScreen` with the cards, their layouts, colors and texts. It draws any `Player` and `RadioTuner`.
- `:files` reads the drives: folders, tags, covers, chapters and the cache of what was read.
- `:api` is what another app needs: the `Player` and `RadioTuner` interfaces with their states, and `PlayerClient` and `RadioClient`, which implement them over a connection to `:app`.

### Showing the player in another app

An app signed with the same key can show the same cards, or draw its own over the same state. The signature permission `dezzk.monjaro_music.permission.CONTROL` keeps everyone else out; the `:api` manifest asks for it. Monjaro Music has to be installed: it plays, the other app shows.

- Create a `PlayerClient`, and a `RadioClient` if `MultimediaApp.hasRadio` says there is a radio. Call `start()` and `stop()` with the window, or keep them started as long as the process lives. While there is no connection the state is empty and commands are dropped. Connecting starts no music.
- Depend on `:cards` and `:files`. `MusicScreen` lists the files itself, so the app needs its own access to storage, and the internet permission for the tip code in About. Call `MusicFiles.initialize` first.
- The window's theme descends from `Theme.MusicCards` and takes the player's sizes from `WindowLayout.playerSizes`, applied before the layout is inflated. `WindowLayout.of` picks the layout by the width of the window; an app that gives the cards only a part of it calls `forWidth` with the width they get.
- With `WindowLayout.EXPANDING` the player stands alone, and the library or the stations open beside it. `MusicScreen` reports it to `onListShown`, so the app can make room; `closeList()` closes the list from outside. Together they take `nowPlayingWidth` + `cardGap` + whatever is left for the list.
- Pass a `ScreenMemory` that keeps the open folder and, with `EXPANDING`, whether the list was left open beside the player; `StoredScreenMemory` keeps both in the app's preferences.
- Pass a `SettingsPage` to add a page of the app's own to the settings, behind a button beside About.
- `onConnectionChanged` of a client tells when Monjaro Music comes and goes, for an app that wants to say so.

The two apps are updated apart, so methods and report fields are only ever added, at the end. Constants travel by name, and a name the reader does not know is skipped.

A debug build of `:api` talks to the debug build of the app (`dezzk.monjaro_music.debug`), a release build to the released one.

### Tests

`./gradlew testDebugUnitTest` runs on the JVM. `./gradlew :app:installDebug :api:connectedDebugAndroidTest` drives the installed app from another one on a device or an emulator, with silent tracks it makes itself.

Licensed under GPL-3.0, see [LICENSE.md](LICENSE.md).
