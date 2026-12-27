<div align="center">

<img src="site/assets/img/icon-192.png" width="88" alt="">

# Seal Plus

**Videos and music from more than 1,000 sites, saved on your Android phone.**<br>
Free, open source, no ads, no account.

[![Release](https://img.shields.io/github/v/release/MaheshTechnicals/Sealplus?style=flat-square&label=release&color=D22F3A)](https://github.com/MaheshTechnicals/Sealplus/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/MaheshTechnicals/Sealplus/total?style=flat-square&color=2b2a28)](https://github.com/MaheshTechnicals/Sealplus/releases)
[![Stars](https://img.shields.io/github/stars/MaheshTechnicals/Sealplus?style=flat-square&color=2b2a28)](https://github.com/MaheshTechnicals/Sealplus/stargazers)
[![Android 7+](https://img.shields.io/badge/Android-7.0%2B-2b2a28?style=flat-square)](#download)
[![License](https://img.shields.io/github/license/MaheshTechnicals/Sealplus?style=flat-square&color=2b2a28)](LICENSE)

**[Download](#download)** · [Website](https://sealplus.in/) · [What's new](CHANGELOG.md) · [Telegram](https://t.me/maheshtechnicals) · [YouTube](https://youtube.com/@maheshtechnicals)

<br>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/images/hero-dark.webp">
  <img src=".github/images/hero-light.webp" width="900" alt="Seal Plus 4.0: the home page, the download sheet, the formats of a video and the in-app browser">
</picture>

</div>

## What it does

<div align="center">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.jpg" width="32%" alt="Home with running and finished downloads">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.jpg" width="32%" alt="The download sheet">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.jpg" width="32%" alt="The in-app browser with the videos of a page">
</div>

### Paste a link, choose, done

Paste or share a link from any app. Take the video, only the sound, only the subtitles or a whole playlist. A preset downloads with one tap; **Custom** lists every format with its size.

- Up to 4K and more, with the original sound of dubbed videos
- MP3, M4A and Opus, with cover and metadata
- Subtitles as SRT, VTT, ASS or LRC, in the file or next to it
- Clips, chapters, SponsorBlock and live recordings

### A browser that finds the videos

Open any site inside the app. Videos, songs and streams on the page are listed with their quality and size, also behind a login.

- Tabs, bookmarks, history, desktop site and an ad blocker
- YouTube, Instagram, TikTok, X, Facebook and [the other sites of yt-dlp](https://github.com/yt-dlp/yt-dlp/blob/master/supportedsites.md)
- Your own proxies for videos that are blocked in your country

### Fast, and it keeps going

Files are loaded in many small parts at once, so servers that slow down a connection hardly matter. Downloads go on in the background, survive a restart, and continue where they stopped.

- Queue with pause, resume and retry, also from the notification
- Only on Wi-Fi, a speed limit, and up to 8 downloads at a time
- App Lock with PIN or fingerprint, and hidden files

## New in 4.0

- **A new design.** Every page was drawn again: calm, compact, with the navigation at the bottom. It fits small phones, tablets and landscape, and runs at 90 or 120 Hz.
- **Several times faster.** Downloads in parts from every site, merging in one go, and YouTube formats that appear in seconds.
- **A real browser.** It finds videos inside frames, playlists and signed links, and sites see it as Chrome.
- **Only the subtitles.** A download type of its own, also for playlists.
- **Blocked in your country?** Add your proxies, and the app takes the right one by itself.
- **New notifications** with picture, speed, time left and buttons. On Android 16 also in the status bar.

Everything else is in the [changelog](CHANGELOG.md).

<details>
<summary><b>More screenshots</b></summary>
<br>
<div align="center">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.jpg" width="30%" alt="The formats of a video">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.jpg" width="30%" alt="Finished downloads">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6.jpg" width="30%" alt="The languages of a video, for its subtitles">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/7.jpg" width="30%" alt="The videos of a playlist">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/8.jpg" width="30%" alt="Proxies of the user with their countries">
<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/9.jpg" width="30%" alt="The home page with the light theme">
</div>
</details>

## Download

Get the APK from **[sealplus.in](https://sealplus.in/download.html)** or from the [releases on GitHub](https://github.com/MaheshTechnicals/Sealplus/releases/latest). It needs Android 7.0 or newer.

| File | For |
|---|---|
| `arm64-v8a` | Almost every phone since 2017. **Take this one.** |
| `armeabi-v7a` | Older phones with 32 bits |
| `x86_64`, `x86` | Emulators and a few tablets |
| `universal` | All of them, but three times as large |

Open the file and allow the installation when Android asks. The app tells you when there is a new version, and installs it if you want.

> [!WARNING]
> Only these two pages have the real app. Do not install Seal Plus from other sites.

## Questions

<details>
<summary><b>A download fails. What can I do?</b></summary>
<br>

1. Update yt-dlp in **Settings → General**. Sites change often, and this solves most problems.
2. Tap **Retry**. The app then tries other ways to get the file.
3. If the site needs an account, log in with **Settings → Network → Cookies → Generate new cookies**.
4. Still not working? Open the menu of the download, tap **Copy report**, and paste it into a [new issue](https://github.com/MaheshTechnicals/Sealplus/issues/new/choose).

</details>

<details>
<summary><b>What is different from Seal?</b></summary>
<br>

Seal Plus is based on [Seal](https://github.com/JunkFood02/Seal) by JunkFood02. It adds the in-app browser, proxies per country, downloads in parts, App Lock and hidden files, tools for thumbnails, comments and video info, updates inside the app, and the new design.

</details>

<details>
<summary><b>Does it collect data?</b></summary>
<br>

No. There are no ads, no trackers and no account. The app talks to the sites you open or download from, and to GitHub for updates and the list of sponsors. SponsorBlock and the test of your proxies are asked only when you use them. You can check it in the source code.

</details>

<details>
<summary><b>Can it download from Netflix or other sites with DRM?</b></summary>
<br>

No. Files protected by DRM cannot be saved, and the app says so when it finds one.

</details>

<details>
<summary><b>Can I use my own yt-dlp commands?</b></summary>
<br>

Yes. Turn on **Settings → Custom command** and save as many templates as you like. They then appear in the download sheet.

</details>

Please download only what you are allowed to.

## Support the project

Seal Plus is free and stays free. If it helps you, you can [support the development](https://sealplus.in/support.html) with UPI, [PayPal](https://www.paypal.com/paypalme/Varma161), [GitHub Sponsors](https://github.com/sponsors/MaheshTechnicals) or USDT. Thank you to all [sponsors](https://sealplus.in/#sponsor-strip)!

A star, a [translation](https://hosted.weblate.org/projects/seal/) or a good bug report helps as well.

## Build it yourself

You need JDK 21 and the Android SDK 37.

```bash
git clone https://github.com/MaheshTechnicals/Sealplus.git
cd Sealplus
./gradlew assembleGenericDebug
```

The APKs are in `app/build/outputs/apk/generic/debug`. The app is written in Kotlin with Jetpack Compose and Material 3.

Pull requests go to the `main` branch. Please read [CONTRIBUTING.md](CONTRIBUTING.md) first.

## Thanks

- [JunkFood02](https://github.com/JunkFood02) and [all who have worked on Seal](https://github.com/JunkFood02/Seal/graphs/contributors), the app this one is based on
- [yt-dlp](https://github.com/yt-dlp/yt-dlp), [youtubedl-android](https://github.com/yausername/youtubedl-android), [FFmpeg](https://ffmpeg.org/), [aria2](https://github.com/aria2/aria2) and [mutagen](https://github.com/quodlibet/mutagen), which do the hard work
- [Read You](https://github.com/Ashinch/ReadYou), [Music You](https://github.com/Kyant0/MusicYou), [dvd](https://github.com/yausername/dvd), [Monet](https://github.com/Kyant0/Monet) and [Material Color Utilities](https://github.com/material-foundation/material-color-utilities)
- [Everyone who has contributed](https://github.com/MaheshTechnicals/Sealplus/graphs/contributors), translated, reported a bug or donated

This project is tested with BrowserStack. The films in the screenshots are by [Blender Studio](https://studio.blender.org/films/).

<details>
<summary><b>Star history</b></summary>
<br>

<a href="https://www.star-history.com/?repos=MaheshTechnicals%2FSealplus&type=date&legend=top-left">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=MaheshTechnicals/Sealplus&type=date&theme=dark&legend=top-left&sealed_token=GOlb1s7yaOu_jIlZC6RgDlzDCmd8ES-3lqcTtDciPQFpy_uLPyxWkX0aE9zzzfmENuI1HsIHaIO247uaLgCSijoYhEkKo0CWE1en_LqiTZfObqGgZSLzgw" />
   <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=MaheshTechnicals/Sealplus&type=date&legend=top-left&sealed_token=GOlb1s7yaOu_jIlZC6RgDlzDCmd8ES-3lqcTtDciPQFpy_uLPyxWkX0aE9zzzfmENuI1HsIHaIO247uaLgCSijoYhEkKo0CWE1en_LqiTZfObqGgZSLzgw" />
   <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=MaheshTechnicals/Sealplus&type=date&legend=top-left&sealed_token=GOlb1s7yaOu_jIlZC6RgDlzDCmd8ES-3lqcTtDciPQFpy_uLPyxWkX0aE9zzzfmENuI1HsIHaIO247uaLgCSijoYhEkKo0CWE1en_LqiTZfObqGgZSLzgw" />
 </picture>
</a>

</details>

## License

[GPL-3.0](LICENSE)

> [!WARNING]
> Except for the source code licensed under the GPLv3 license, all other parties are prohibited from using Seal's name as a downloader app, and the same is true for Seal's derivatives. Derivatives include but are not limited to forks and unofficial builds.
