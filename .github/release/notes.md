## Seal Plus v4.1.0

Sharing a link is simpler, playlists and batches are one card each, large files come up to twice as fast, and the app no longer closes at the start because of one broken download.

> **Does your app close right after you open it?** Install this version over it. Please do not uninstall the app first: your queue and your download history stay.

### 🔗 Sharing a link

* **One Seal Plus in the share menu** — It opens the download options above the other app. The second entry, which did the same, is gone
* **New "Web" button** — Opens the link in the browser of the app, for pages where the video has to be found first or that want a login

### 📚 One card for all of it

* **Playlists and batches** — One card with the number of the current video, the progress and the speed of all. Tap it to see each video
* **Everything at once** — Pause, resume, retry or cancel a whole playlist with one button
* **Subtitles, chapters and clips** — Several files of one video are one card as well, on Home and in Downloads
* **Numbers for playlists** — Turn on 01, 02, 03 in front of the file names, in the order of the playlist (#53)

### 🔑 Videos that want a login

* **"Sign in" on the failed download** — For X, Instagram, Facebook and YouTube, the app now says that a login is missing and opens the site for it. After "Done", the download starts again by itself
* **A login is used at once** — Cookies are turned on after you sign in. Before, they stayed off

### 🌍 One switch for the proxy

* **At the top of Home** — Turn your proxy on or off for the whole app: downloads, the browser and pictures. The flag shows where you are connected
* **It keeps going** — When a proxy stops working, the app connects to another one of your list

### ⚡ Speed

* **Large files** — In our test, a file of 1.2 GB went from 50 to about 100 MB/s
* **Google Drive** — Servers that answer late are asked for more at once

### 🧹 A tidier app

* **Recent downloads work as in Downloads** — Long press to choose several, share them, or remove them with or without the file
* **One place for each option** — Many settings and tools were in the app twice. Each has one place now
* **Custom commands** — They run in the queue on Home, with "Show log" in the menu of the card

### 💬 New dialogs and messages

* **One look for all dialogs** — Clear buttons, an icon for each question, and soft motion at the full refresh rate of the screen
* **Messages from the top** — With an icon that shows whether something worked, also above sheets and the keyboard

### 🐛 Fixes

* **Crash at every start** — A failed download with a very long ID stayed in the queue and closed the app each time (#55). These videos can be downloaded now, too
* **YouTube playlists with cookies** — With cookies turned on, no playlist, channel or search of YouTube opened (#54). SoundCloud had the same problem
* **The queue never gets stuck** — A download could stay at "Fetching video info…" for ever, and all others waited behind it
* **Subtitles never stop a download** — When YouTube answers "Too Many Requests", the video is saved anyway, and the subtitles follow when YouTube sends them
* **Buttons that did nothing** — A sheet that was touched while it closed stayed above the page, invisible, until the app was closed
* **MKV and WebM** — Files that cannot become MP4 are saved as they are, instead of ending with an error

### 📦 Installation

Download the APK for your device:
- **arm64-v8a**: almost every phone since 2017 (recommended)
- **armeabi-v7a**: older phones with 32 bits
- **x86_64** and **x86**: emulators and a few tablets
- **universal**: works on all devices, but is three times as large

### 📜 Full changelog
See [CHANGELOG.md](https://github.com/MaheshTechnicals/Sealplus/blob/main/CHANGELOG.md).
