## Seal Plus v4.0.1

This update fixes a crash that closed the app at every start, and brings playlists, batches and subtitles together in one card each.

> **Does your app close right after you open it?** Install this version over it. Please do not uninstall the app first: your queue and your download history stay.

### 🐛 Fixes

* **Crash at every start** — A failed download with a very long ID stayed in the queue and closed the app each time (#55). These videos can be downloaded now, too
* **YouTube playlists with cookies** — With cookies turned on, no playlist, channel or search of YouTube opened (#54). SoundCloud had the same problem
* **The queue never gets stuck** — A download could stay at "Fetching video info…" for ever, and all others waited behind it
* **Subtitles never stop a download** — When YouTube answers "Too Many Requests", the video is saved anyway, and the subtitles follow when YouTube sends them
* **MKV and WebM** — Files that cannot become MP4 are saved as they are, instead of ending with an error

### 📚 One card for all of it

* **Playlists and batches** — One card with the number of the current video, the progress and the speed of all. Tap it to see each video
* **Everything at once** — Pause, resume, retry or cancel a whole playlist with one button
* **Subtitles, chapters and clips** — Several files of one video are one card as well, on Home and in Downloads
* **Numbers for playlists** — Turn on 01, 02, 03 in front of the file names, in the order of the playlist (#53)

### ⚡ Speed

* **As fast as other download managers** — In our test, a file of 1.2 GB went from 50 to about 100 MB/s
* **Google Drive** — Servers that answer late are asked for more at once

### 📦 Installation

Download the APK for your device:
- **arm64-v8a**: almost every phone since 2017 (recommended)
- **armeabi-v7a**: older phones with 32 bits
- **x86_64** and **x86**: emulators and a few tablets
- **universal**: works on all devices, but is three times as large

### 📜 Full changelog
See [CHANGELOG.md](https://github.com/MaheshTechnicals/Sealplus/blob/main/CHANGELOG.md).
