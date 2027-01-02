# Changelog

All notable changes (starting from v1.7.3) to stable releases will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### 🎵 Song Details Before the Download

* **Title, Artist and Cover** — "Song details" in the sheet for audio can show you the names before the download. They are filled in already, without "(Official Video)", the names of producers or "VEVO". Change what you like, and the file is called "Artist - Title" ([#56](https://github.com/MaheshTechnicals/Sealplus/issues/56))
* **Your Cover** — Keep the picture of the site, cut it to a square, or take one of your own
* **Clean Up by Itself** — The same without any question, also for playlists and for many links at once. "(Live)", "(Remix)" and "(feat. …)" stay
* **Nothing Else in the File** — Songs with edited or cleaned names do not get the text below the video, its link or its credits
* **No More "NA"** — When a site does not say when a song came out, the date in the file was "NA"

### 🎬 Files That the Browser Finds

* **The Best One on Top** — The largest video of a page comes first, with all its qualities below it, from 4K down. An advertisement in 1080p or a short preview is no longer above a film in 720p, and a large file whose resolution is not known is no longer at the end
* **Quality at a Glance** — Each file starts with its quality, such as "1080p", "4K" or "720p60". Films with a wide picture and videos held upright get the name that people know
* **Only the Video of the Page** — Pages of large sites name the files of twenty or more other videos as well. These are now under "Show other files", together with short previews and with the advertisement in front of a long video
* **Qualities That the Player Has Not Loaded** — Files are also found in the answers of a site to its own player, in the settings of players that start later, in hidden links, and in players that a page adds after it has loaded
* **Streams Without Any Details** — When a playlist says neither its quality nor its size, the app reads them from the stream itself, also from encrypted ones
* **"No Sound"** — Files with only the picture say so, before you download them
* **More Formats** — MPEG, WMV, TS recordings, M2TS, 3GP, WMA and others. The length and the quality of MKV, WebM, AVI, FLV and OGV files are shown as well
* **Names** — A file gets the name of its link when the page has several of them
* **Sizes That Are Right** — 1 MB is 1024 KB in the browser as well, as in the rest of the app. The size of a stream is measured on a few of its parts. Many playlists only name the fullest moment, which made some streams look twice as large as they are
* **No Doubles** — The same file under two addresses, the second server of a stream, and a stream after the page was loaded again, are listed once. Links to files that do not exist any more go away
* **The Page That You Look At First** — A page with a hundred videos no longer holds up the details of the files on the next one
* **Lighter Pages** — Looking for files takes much less time on large pages. Pictures are never taken for videos, and the checks of sites for robots are left alone

### 🌍 One Switch for the Proxy

* **On Home, for the Whole App** — The key at the top of Home opens the new page "Proxy": one switch, and the list of your proxies below it. While it is on, all downloads, the in-app browser and the pictures come through the chosen proxy, and its flag waves at the top of Home. While it is off, nothing does
* **The Same Switch Everywhere** — The download sheet and the menu of the browser show and change this switch. Before, each of them and SealPlus Extras had a choice of its own, and none of them could turn off the others
* **Tested Before It Is Used** — A tap on a proxy connects to it. It is only used once it has answered. If it does not, everything stays as it was
* **Another One Takes Over** — When the proxy stops working, the app connects to another one of your list, first to one in the same country, and says so. Downloads and the open page go on with it
* **At Once** — When you turn it off, running downloads go on from where they are without the proxy. When you turn it on, downloads that failed because of the country start again, and the open page loads again
* **Nothing Gets Past It** — The first page in the browser could load before the proxy was set, and pictures and the check of the formats never used it. A proxy that hangs up without an answer is noticed now as well
* **From Earlier Versions** — "For all downloads and the browser" becomes "on", everything else becomes "off". The app does not use a proxy by itself any more while it is off: a video that is blocked in your country says so, and one tap turns the proxy on and tries again

### 📁 Every Kind of File
* **Downloaded by the App Itself** — A ZIP, APK, PDF, ISO, EXE or any other file that you tap on a site no longer goes to the download manager of the phone. It appears on Home with its progress, speed and time left, comes with many connections at once, and can be paused and continued, also after the app was closed
* **Also from a Link** — Paste or share the link of such a file, and it is saved with its real name. Before, it became a file that no app could open
* **Links That Run Out** — Many sites give a link that only works for some hours. The app asks the page for a new one, or offers to open the page. After you tap the download button there again, the download goes on where it stopped
* **Files in Downloads** — A new "Files" filter shows them, and each kind has its own sign. Files that a page makes itself are listed too
* The proxy, the speed limit, Aria2, the SD card and the private folder work for files as well. They are in Download/SealPlus/Files

### 🚀 Steady Full Speed
* **No More Ups and Downs** — Each connection now has a long piece of the file to itself instead of asking for small parts again and again, and one thread writes for all of them. Android stopped every connection for up to seconds when all of them wrote to the Downloads folder
* **The Right Number of Connections** — More connections are only used when each of them is slow, and only kept when they help. On a fast Wi-Fi, 32 of them were slower than 16
* **Streams Too** — Many sites send a video in hundreds of small pieces. Those could not use more than 16 connections. They go up to 32 now, if that helps
* **Several Downloads Share** — Downloads at the same time divide the connections among themselves instead of taking them from each other. Three of them opened up to 96 before
* **Automatic, or Your Limit** — "Multi-threaded download" in Settings → Network is "Automatic" now. If you choose a number, the app never uses more connections than that. Before, it only began with that number
* **No Gaps on Strict Servers** — When a server refuses so many connections, a stream goes on with as many as it allows. Before, pieces could be missing in the video, or the download failed
* **Wi-Fi at Full Speed** — On Android 14 and newer, the app asked the Wi-Fi for a mode that is made for games and can cost speed. It does not any more
* **YouTube without Waves** — YouTube is asked for 6 MB at a time instead of 2, and the connections no longer begin and end all together
* **Starts Sooner** — A film or any other file that you tap on a site, such as Google Drive, starts without "Fetching video info", and is saved exactly as it is
* **No Waiting at the End** — When the last connection hangs or is slow, another one takes over its work
* **Room First** — The space for the whole file is taken at the beginning. If the phone is full, the app says so at once and not at 90%

### 🏠 Your Home Network on Android 17
* **Media Servers Open Again** — Android 17 blocks every address at home, such as `http://192.168.1.10:8096`, until the user allows it. Seal Plus now asks when you open or download something from there, or use a proxy there, and never before. After "Allow", the page or the download goes on by itself

### 🗂️ Browser Tabs

* **They Stay Until You Close Them** — All tabs are there again when you come back to the browser, also after the app was closed. In incognito mode they are only kept while the app is open. "Close all" is in the list of tabs
* **Back to the Same Page** — Leaving the browser with a few quick steps back no longer leaves you on the first page of the tab. The browser opens on the page that you came from
* **A Cross to Leave** — The new ✕ in the address bar goes straight to Home in Seal Plus. The page stays open in its tab
* **See What You Download** — After you start a download from the list of files, the app shows Home, where it is running. The tabs stay open
* **Tabs That a Page Has Opened** — "Back" shows the page before them and does not close them any more

### 🐛 Fixes

* **No Error After "Pause"** — A download that was paused, or stopped in another way, could now and then turn into "Download error" without any reason. And when it was resumed at once, the old and the new run could get in each other's way

## [4.1.0] - 2026-12-31

One entry in the share menu with a way into the browser, one card for a playlist or a batch, faster large
files, and one place for each option. It also fixes a crash that closed the app at every start.

### ⚡ Speed

* **As Fast as Other Download Managers** — In the Downloads folder, Android needs longer to make, rename and delete a small file than to fill it, and the app did that for every 2 MB. Now all connections write into one file. In a test with a file of 1.2 GB, the speed in the app went from 50 to about 100 MB/s. YouTube downloads work the same way
* **Google Drive** — Servers that take long to answer but are fast then are asked for more at once. Before, the connections were waiting for most of the time
* **Full Speed Until the End** — A connection that has nothing left to do takes over half of the work of another one
* **Paused Downloads** — Those that were begun with an earlier version go on from where they were

### 📚 Playlists and Batches

* **One Card for All of It** — A playlist is one card with the tag "Playlist", and several links at once are one with the tag "Batch". While it loads, the card says which one it is at and how much of all is done, for example "Downloading 4/12 · 29%", with the speed of all of them. A tap opens it and shows each video, another tap closes it
* **Everything at Once** — Pause, resume, retry or cancel a whole playlist with one button. Each video inside still has its own
* **In the History as Well** — On Home and in Downloads, the finished videos of a playlist stay together. A long press on the card chooses all of them
* **Numbers in Front of the Names** — The files of a playlist can start with 01, 02, 03, in the order of the playlist, so that audiobooks and courses stay in order in every file manager and player. The switch is in the sheet of the playlist and in the settings for folders
* **Chapters and Clips** — A video that is split by its chapters, and several clips of one video, are one card too

### 🔗 Sharing a Link

* **One Seal Plus in the Share Menu** — There were two, and both led to the same sheet. Now there is one. It opens the sheet above the other app, without leaving that app
* **Web Button** — Next to the link at the top of the sheet, "Web" opens it in the browser of the app, for sites where the video has to be found first or that want a login. With the app lock, it asks for the PIN before
* **Without the Sheet** — When "Configure before download" is off, a small dialog asks whether to download the link or to open it in the browser

### 🏠 Recent Downloads

* **The Same as in Downloads** — The files on Home have the same rows, buttons and dialogs as those in Downloads. A long press starts choosing several, with a bar below to choose all, share or remove them. A long press on a playlist chooses all of its videos
* **Delete the File Too** — Removing a file on Home asks as in Downloads, with a check box to delete the file itself and its size. Before, Home only removed it from the list and never said that the file stays
* **Hide in Both Places** — "Hide" was only on Home. Now it is with the details of a file, so Downloads has it as well

### 💬 Dialogs and Messages

* **All Dialogs Drawn Again** — They have one look: buttons of the same width that are easy to hit, and an icon for each question. What deletes something is marked in red tones
* **Smooth on Every Phone** — Dialogs grow softly out of the page and leave softly. Android itself moves them, at the full refresh rate of the screen, also while the app is busy
* **New Messages** — Short messages come down from the top with an icon that shows whether something worked. There, no keyboard, sheet or button is in the way, and they look the same above dialogs and sheets. A new message takes the place of the last one at once, and long ones stay longer

### 🧹 One Place for Each Option

Many options were in the app twice, and some of them on pages that only repeated others. Each has one place now. Only one thing is gone: running one custom command on several links at once.

* **Settings** — "Network type restriction" and its delay are in Network, which had a second switch for the same thing. "Restrict filenames" is only in Download directory, and the version of yt-dlp only in General. The list view is chosen on the page of the formats, and "Preset" or "Custom" in the download sheet
* **Fewer Pages** — "Interface & interaction" had one option, which is in General now, below "Configure before download". "Troubleshooting" repeated four others. Its links for problems are in About
* **Home and Tools** — The tools are in Tools and not in a second row on Home as well. The browser is the globe at the top of Home. "Hidden Content" is in the menu of Downloads
* **Batch Import** — After the links, the same sheet opens as for every other download, instead of settings of its own. So a batch can also be only subtitles, use a proxy or sort formats
* **Custom Commands** — They ran in two ways with two lists. Now all of them are in the queue on Home, where they can be canceled and tried again. "Show log" in the menu of the card has all that yt-dlp has written
* **Aria2** — It uses the number of "Multi-threaded download" and has no second one
* **Format Settings** — Those for videos were locked after a download of a song, and the other way round. They can always be changed now. "Save as audio" is only there when no sheet asks for the type

### 📝 Subtitles

* **One Card for All Languages** — The subtitles of one video are one card on Home and in Downloads. A tap opens it and shows each language below it, another tap closes it
* **Which One Is Loading** — With several languages, the card and the notification count them: "Downloading subtitles 2/4". The bar shows how much of all of them is done

### 🐛 Fixes

* **Crash at Every Start** — When a download with a very long ID was in the queue, which some sites of the in-app browser have, the app closed right after it was opened, every time. Such downloads work now, too: their file name was too long before
* **Playlists and Channels with Cookies** — With cookies turned on, no playlist, channel or search of YouTube opened ("Unable to recognize tab page"), and SoundCloud did not work either. The app said that it is the browser of the phone, and these sites send a page for phones then, which yt-dlp cannot read
* **"Too Many Requests" for Subtitles** — YouTube refuses the subtitles that it translates by machine, for example English for a video in Hindi, for a minute after a video is opened. That ended the whole download with an error. Now nothing fails because of a subtitle. YouTube refuses new visitors above all, so the app stays the same visitor, which should make most of the wait go away. If it still has to wait, the video is finished without waiting, and the subtitles follow with a card of their own
* **A Page That Took No Touch** — When the screen was touched while a sheet was closing, the sheet stayed above the page, often invisible. Buttons did nothing then, for example "Download" on the page of a playlist, until the app was closed. The same happened when a touch stopped a sheet on its way up
* **Videos That Want a Login** — X, Instagram, Facebook and YouTube show some videos only to people with an account. The app showed the text of yt-dlp then, for example "No video could be found in this tweet". Now it says that you have to sign in, and a button on the card opens the site for it. After "Done", the failed downloads of that site start again by themselves
* **A Login Is Used at Once** — After signing in with "Generate new cookies", the switch "Use Cookies" was still off, so that no download used the login. The same happened with pasted cookies
* **Login for twitter.com** — An entry for "twitter.com" did not help, because the accounts belong to x.com now. Both work
* **The Real Reason Instead of "No Subtitles"** — When a site did not open a video, for example because it wants a login or blocks the country, a download of the subtitles said "This video has no subtitles". Now it says why, and tries a proxy where one helps
* **One Broken Subtitle File** — With several languages, a file with a mistake in it ended the download, and the good ones were lost as well. Now only the broken part is left out
* **Subtitles After a Restart** — A download of only the subtitles said "This video has no subtitles" when the app had been closed while it was in the queue
* **No More Endless "Fetching"** — A download could stay at "Fetching video info…" for ever when its link had been read while the sheet was open, and the whole queue waited behind it
* **MKV and WebM Files** — Some cannot be turned into MP4, for example those with fonts for their subtitles. They ended with "Download error" after everything was there. Now they are saved as they are
* **Subtitles Inside Films** — An MKV file with subtitles lost them when it was turned into MP4. They are kept now
* **No More Pages Saved as Videos** — When a site sends a page instead of the file, for example "Google Drive - Quota exceeded", the app says so. It saved the page as a video of 2 KB

## [4.0.0] - 2026-12-27

The biggest update so far: the whole app has a new design, downloads are several times faster, and the
in-app browser finds videos on almost every site.

### 🎨 A New Look

* **One Design for the Whole App** — Every page, dialog, sheet, menu and message was drawn again with the same type, spacing and colors: quiet surfaces, dark ink, and the red of the logo only where a download starts or runs. The gradients, glows and colored boxes are gone
* **Navigation at the Bottom** — Home, Downloads, Tools and Settings are always one tap away. The side menu is gone. On tablets and in landscape the navigation is at the side
* **Home** — Paste a link right at the top. Below it are the running downloads and the latest files, with more of them on one screen. The version of the app is next to its name
* **Normal Sizes** — Page titles, buttons, rows and pictures have standard sizes instead of filling the screen
* **Choosing a Format** — What you chose, its size and the download button stay at the bottom while you scroll
* **Every Screen** — Pages fit small phones, large text, landscape, foldable phones and tablets
* **Smooth on Fast Screens** — The app asks for the fastest speed of the screen (90, 120 Hz and more), also on phones that keep apps at 60. Page changes are shorter and only move and fade what is there already
* **Faster Pages** — The app tells Android which of its parts to compile first, so that pages stutter less after an installation or an update
* **Less Battery** — Home no longer draws itself again and again while nothing happens
* **Share Several Files** — Select downloads and share them together
* **Your Colors** — In "Look & feel" you choose between the colors of Seal Plus, those of your wallpaper and one of your own. Whoever had chosen colors before keeps them
* **Release Notes You Can Read** — The update dialog shows them without Markdown marks

### 🌐 In-App Browser

* **More Media Found** — Players inside frames, playlists without a file extension, signed links and DASH manifests are listed now. Before, a video disappeared from the list when its server refused a size request
* **Logins and Protected Sites** — Downloads send the cookies, Referer and Origin of the page's own player, so files behind a login or a hotlink check can be saved
* **Download from This Page** — One tap opens the download dialog for YouTube, Instagram, Facebook, X and all other sites that yt-dlp knows
* **Every Quality** — Streams with separate sound are listed once per resolution. Live streams and DRM-protected streams are marked
* **Direct Links** — Videos and songs that a page only links to are listed as well
* **Any File** — Documents, archives and other files are saved to Download/SealPlus/Files. File names can be changed first, and videos can be saved as audio
* **Tabs** — Open several pages, also with a long press on a link. Logins that need a pop-up window work
* **Menu** — Bookmarks, history, find in page, desktop site, ad blocker, share and clear browsing data
* **Uploads** — Pages can ask for files
* **Stays Open** — The browser stays on its page after a download has started
* **No More App Crash** — A page that crashes or needs too much memory no longer closes the app
* **The Same as Chrome for Every Site** — Sites saw the name of this app in every request, an outdated User-Agent, and functions that the app had replaced. Some then hid their videos, refused logins or stayed empty. None of that is left, and scripts of the app can no longer be seen by pages
* **One Browser for Everything** — "Generate new cookies" opens the in-app browser instead of a second, simpler one. Logins that open a window ("Continue with Google"), ask for the camera or need a file work there too
* **Camera and Microphone** — Sites that check a login with a video of the face can use them, after you allow it for that site. The app never uses them itself
* **Desktop Site** — Pages are shown as wide as on a computer, and zoomed out to fit
* **Nothing Behind the Keyboard** — Fields at the bottom of a page, often the password, move above the keyboard
* **Back Is Instant** — Going back shows the page as you left it, without loading it again
* **The Site's Name Stays Visible** — A long address is shown from its start
* **A Real Name for Direct Links** — A video that is opened by its own link is saved with the name of its file, not with the whole link
* **Files Made by the Page** — Files that a site creates in the browser are saved, with their own name
* **Servers with a Password** — Sites that ask for a user name and a password before they show anything can be opened
* **No Endless Waiting** — Sites that ask for your location get a "no" at once. Protected videos play as in Chrome

### 🧰 SealPlus Extras & Queue

* **Pause Really Pauses** — With Aria2 on, a paused or canceled download went on in the background, and resuming could damage the file
* **WiFi Only** — Running downloads stop when the phone changes from Wi-Fi to mobile data, and continue on Wi-Fi
* **Settings Apply at Once** — Changing the network type or the number of parallel downloads starts or stops waiting downloads immediately
* **Parallel Downloads** — Phones with few CPU cores run as many downloads at once as chosen
* **Back on the Lock Screen** — Returns to SealPlus Extras instead of leaving it
* **Aria2c Connections** — The setting says when it has no effect because Aria2 is off

### 💬 Only the Subtitles

* **Subtitles Without the Video** — "Subtitles" is a new type in the download sheet, next to Audio and Video. The file goes to the folder of your videos and has the name of the video, so that a player finds it by itself (#52)
* **Your Languages or All** — "Preset" takes the languages of your settings, and the automatic captions when nobody wrote subtitles. "Custom" lists every language of the video, with a search
* **File Type** — Keep the original file, or get SRT, VTT, ASS or LRC. From YouTube, SRT comes without the repeated lines of converted captions
* **Lists and Many Links** — Also for whole playlists and for several links at once
* **In Tools** — "Subtitles" opens the sheet with this choice
* **Clear Messages** — When a video has no subtitles in your languages, the app says which ones it has

### 🌍 Blocked in Your Country

* **Videos From Other Countries** — When a site says that a video is not available in your country, the app says so in plain words, names the countries where it is, and tells what helps. With a VPN app, tap Retry and it continues
* **Your Proxies** — In SealPlus Extras you can add as many HTTP and SOCKS5 proxies as you like, or import the whole list of your provider. Each one is tested when you save it, and shown with its country and speed
* **The Right Country by Itself** — For a blocked video, the app takes the fastest proxy from a country where the video is available. When a proxy is broken or in the wrong country, it goes on with another one. Everything else keeps its full speed without a proxy
* **Saves the Data of Your Plan** — Many sites check the country only on their pages. The video itself then comes without the proxy, which is faster. This can be turned off
* **Choose Every Time** — "Use a proxy" in the download sheet, the message about a blocked video and the menu of the in-app browser let you choose one of your proxies. The card shows the flag of the one in use, and a download that you continue later takes the same way
* **SOCKS5 With a Password Everywhere** — Also in the browser and for clips, which normally cannot use such proxies
* **Blocked Sites** — Sites that cannot be reached at all are tried through a proxy as well, and the browser offers one. TikTok opens in India again, for example
* **Without a Proxy** — For sites that only look at what the request says about its origin, the app tries that by itself

### ⚡ Speed

* **Servers That Slow You Down** — Many video sites send only the first megabytes of each connection fast. Files from them now come in small parts, each at full speed. With Aria2 on, such a download became slow after some seconds. A video of 550 MB took 110 seconds and takes 38 now
* **Servers With a Limit** — When a site does not accept so many connections, the app goes on with fewer instead of only one
* **Keeps Going** — When single parts of a file fail, only these are loaded again, and what is there already is kept
* **Full Speed** — YouTube sends the start of each request fast and the rest slowly, and many other sites limit each connection. Files are loaded in small parts now, 16 at once, instead of one after the other. "Multi-threaded download" in Settings > Network sets how many
* **Steady Speed** — Some videos were much slower than others. While a server is slow, the app now uses up to 24 connections for YouTube and 32 for other sites, as long as that helps, and replaces a connection that hangs or is much slower than the others. YouTube formats that come as one file are preferred to slower streams, also when Aria2 is on
* **Fast from the First Download** — The first download after an update of the app or of yt-dlp was slower than all others
* **Screen Off** — Downloads longer than two hours no longer stall when the screen is off, and up to Android 13 the Wi-Fi keeps its full speed
* **Merging Several Times Faster** — Video and audio were written to the file up to six times: for merging, subtitles and metadata, each time once more to move its index to the front. It is done in one go now, which took 8 seconds instead of 37 for a video of 1 GB
* **Progress While Merging** — "Merging" and "Processing" show how many percent are done, also in the notification
* **YouTube Info Several Times Faster** — The app keeps YouTube's player, which took most of the 10 to 20 seconds before the formats appeared. Only the first video after YouTube has changed its player still needs that time
* **Read While You Choose** — A link is already read while the "Configure before download" sheet is open
* **Faster Start of yt-dlp** — It is prepared once after each update, and then needs less than half of the work to start
* **Queue Without Pauses** — The next video of the queue is read while the current one downloads
* **Large Playlists** — Every item has its own link now, so yt-dlp no longer reads the whole playlist again for each of them. Adding hundreds of items does not freeze the app

### 🌍 Sites

* **Passwords and Accounts** — For videos with a password and sites that need an account, the app asks for them. They are forgotten when the app ends. Before, there was only an error
* **Live Streams** — "Stop and save" ends a recording and keeps what is there. Before, pausing or canceling threw it away. The card shows the size and the time
* **More Sites Can Be Read** — The app could not open lists of Niconico because their data looks a little different. It copes with such differences on all sites now
* **Unknown Codecs** — About 150 sites do not say which codecs their videos have. The app took them for sound files
* **Finished Means Saved** — A finished download no longer fails because its cover or metadata cannot be added. Covers of songs with "%" in the name and videos of US television with old captions work now
* **Links** — Links with brackets, or with letters of any language, are found completely in shared text
* **Browser Only** — If yt-dlp says that an unknown site only answers browsers, the app tries again as one (64-bit ARM)

### 🔔 Notifications

* **New Design** — Picture, stage, size, speed and time left, with buttons for Pause, Resume and Cancel. Failed downloads have Retry, finished ones Share
* **Live Progress** — On Android 16 and later, downloads are in the status bar and on the lock screen
* **One Group** — Several downloads are held together, with the number of running and waiting ones

### 🎯 The Right File

* **Original Sound** — Videos with dubbed tracks are downloaded with their original sound. Dubbed tracks can still be picked in the format list
* **Best Quality** — "Quality" took a lower resolution when only that had the preferred codec, for example 1080p instead of 4K. "Legacy" could take 360p instead of 1080p
* **Playlists** — A video that is added or removed while a playlist is waiting no longer shifts all others. Channel links list all videos of the channel, private videos are left out, and one that fails does not fail the others
* **True Sizes** — Videos with separate sound show the size of both parts, and clips only the size of the clip. YouTube formats are listed with their exact size where there is one, instead of an estimate that could be more than twice as high
* **No Live Chat as Subtitle** — The chat of a former live stream is no longer offered as a subtitle, and "all languages" does not download it any more
* **MP3 Quality** — Converted files have about 190 kbit/s instead of 130
* **Rate Limit** — It also holds with several threads
* **Settings Cannot Break Downloads** — Mistakes in format sorting, file names, subtitle languages and SponsorBlock categories are found before they are saved

### 📋 Lists

* **Clear Stages** — Cards say what happens: reading, downloading video or audio, merging, processing, retrying, or waiting for Wi-Fi. Speed and time left are shown with Aria2 as well
* **History** — A video that is downloaded again shows its new time and speed. Subtitles and thumbnails on an SD card are no longer listed as downloads
* **Files of Other Apps** — The app says so when Android does not let it hide or delete a file

### 🔧 Other

* **Downloads Start at Once** — After choosing a format, the app asked YouTube for everything a second time, which showed "Downloading" for up to 20 seconds with no progress. It now uses what it already knows
* **Audio Formats** — "MP4 only" no longer hides the Opus formats of an audio download, all formats are listed, and the cards say "WEBM (OPUS)" instead of "WEBM (NONE OPUS)"
* **Format Names and Sizes** — Codecs have their usual names (H264, H265, VP9, AV1, AAC), and a size that is only an estimate starts with "~"
* **Clear Status** — Cards show "Fetching video info…" and "Retrying (1/2)…" instead of "Downloading" while nothing is downloaded yet, and "Downloading audio…" for the sound of a video. Streams no longer begin with "100% of 0.0 MB", and their size stays about the same while they download
* **Average Speed** — The details of a download counted only its sound and showed, for example, 314 KB/s instead of 8 MB/s
* **Format Page and Download Sheet** — Tidier headings without large gaps, and only one handle on the sheet
* **New Videos** — YouTube lists some formats of a new video before they work, and choosing one ended with "Requested format is not available". They are tried first now and only listed if they work. If a chosen format is refused all the same, another one with the same resolution and the same sound is downloaded
* **YouTube 403 Errors** — YouTube refuses some download links at random ("HTTP Error 403: Forbidden"). The app now gets a new link and tries again by itself, first in another way and then as usual (#50)
* **Smooth Format List after Sharing** — When a link was shared from YouTube, that app went on drawing behind the format list, which made scrolling slow and let the page flicker. It is stopped now while the list is open. The cards also need much less work, and the next ones are ready before they are scrolled to
* **Straight to Home** — Tapping a notification opens the app without the start animation
* **Update Dialog** — Tapping "Update" shows the progress at once instead of nothing until GitHub answers, tapping again no longer starts a second download of the same file, and closing the dialog stops the download

### 🛠️ Project

* **Website and README** — Both have the new look and new screenshots
* **Release Texts** — The notes of a release and the Telegram message are files in `.github/release`. The workflow stops when they are not about the version that is built

## [3.2.0] - 2026-12-25

### 🌐 In-App Browser

* **Browser with Media Detection** — Open any site from the globe icon on Home. Videos, audio and HLS/DASH streams on the page are listed with resolution, bitrate, length and size, best quality first
* **Page Titles as File Names** — Downloads are named after the page they were found on, get its thumbnail, and are numbered when the name is already taken
* **Sound for Every Stream** — Streams with separate audio are downloaded through their main playlist, so the video is no longer silent
* **Long-Press Downloads** — Long-press an image or a link to download it
* **Pop-up Question** — Pages cannot open pop-ups or other apps on their own; the browser asks first
* **Fullscreen Video** — Fullscreen keeps the clock visible, and Back leaves it. Tablets and landscape get a side bar, and rotating the phone no longer reloads the page
* **http Pages** — Sites without https can be opened as well

### 🎬 Downloads

* **16 KB Devices** — Downloads work on new phones with 16 KB memory pages. The old ffmpeg did not start there, so every download failed at the end
* **More Sites** — New Python 3.14 runtime with browser impersonation (64-bit ARM), needed by Dailymotion, TikTok and others (#33, thanks @UnnamedPeople-Chin, PR #42)
* **aria2c Works** — The Aria2 switch had no effect before. It now downloads with up to 16 connections
* **Suggested Format** — "Suggested" shows and downloads the format that follows your quality, format preference and sorting
* **Format Sorting in the Download Sheet** — Turn sorting on and edit it for single videos and playlists (#47)
* **Subtitles** — Automatic captions can be picked, real subtitles are no longer left out when automatic ones are on, and unticking all of them downloads none
* **Playlists** — Items download in playlist order, "Playlist title" subfolders and album/track tags work, and posts with several videos download only the picked ones
* **File Already Exists** — A finished download is saved under a new name when Android does not let the app replace the old file (#50)
* **Cropped Artwork** — "Crop artwork" crops only the cover, and it can be used without the global audio setting (#38, thanks @UnnamedPeople-Chin, PR #45)
* **MKV, WebM and Audio Files** — The MKV setting is respected for merged formats, older WebM videos no longer fail at the end, and audio files are not renamed to .mp4
* **Cookies** — Logins from mobile sites and from pasted cookies.txt files now reach yt-dlp, and parallel downloads no longer share one cookie file
* **SD Card** — A download is only removed from the phone after it was copied completely, so a full or removed card no longer loses it
* **Custom Commands** — Retry and Resume no longer crash the app, and two commands at once keep their own template

### 🔁 Queue & Background

* **Crash on Retry Fixed** — Retrying or resuming downloads no longer ends in "Check failed" (#36, thanks @UnnamedPeople-Chin, PR #43)
* **Queue Survives** — One unreadable entry or a very long queue can no longer empty the whole list after a restart (#36)
* **Quick Download in the Background** — The download service stays on from the first step to the last, waits until yt-dlp is ready after an update, and accepts a second link while its window is open (thanks @UnnamedPeople-Chin, PR #46)
* **Automatic Retry** — Short network errors are retried while fetching video info too
* **No Stuck Tasks** — Tasks continue when the network returns at once, and low memory no longer stops the downloader
* **Own Folder per Download** — Deleting one download never touches the partial files of another

### 🏠 Home & History

* **Clear All** — Empty "Recent downloads" at once, with all failed and canceled entries. Your files and the history page stay (#37, thanks @UnnamedPeople-Chin, PR #44)
* **Reasons for Errors** — Failed downloads show why they failed, on the card and in the notification, with "Copy error report" in the menu
* **Battery Reminder Only Once** — The battery dialog no longer comes back on every start. The option stays in Settings
* **Shared Links** — Links shared to the app open from every page, and the address is kept when a download cannot start
* **Media Info in History** — Details show the file's size, resolution, length and location. Direct downloads get a thumbnail from the video itself
* **History Fixes** — Filters stay on the chosen site, selections survive finished downloads, exports report errors, and repeated imports add no duplicates
* **SD Card Files** — Shown as available, with size and date, and they can be hidden

### 🔐 App Lock & Privacy

* **Keypad Fixed** — One wrong PIN no longer blocks the keypad. Five wrong ones lock it for 30 seconds, also after a restart
* **Nothing Behind the Lock** — The app is not loaded until it is unlocked. Shared links wait until then
* **Biometric Unlock Is Your Choice** — It is off until you turn it on (#48)
* **Timeout by Inactivity** — The timeout counts from the last use, and changing the clock does not skip it
* **Backups** — The PIN and the browser's logins are not part of cloud backups

### 🧰 Tools & Settings

* **Comment Download** — Very large comment sets no longer crash the page, and fetches can be canceled
* **Thumbnail Download** — Always saves the picture and title of the video on the screen
* **Batch Import** — The 200-character limit is gone, and Paste adds links instead of replacing the list
* **Notification Settings** — Sound, vibration and light switches work on Android 8 and newer. Progress is always silent
* **Settings That Did Nothing** — App Lock switches, "Download using cellular", "Disable preview", the notification switch, 32 Kbps audio and the update page now work
* **Android 10 and Older** — The app asks for the storage permission, without which nothing could be saved
* **Themed Icon** — The launcher icon follows the system colours on Android 13+ (thanks @TreeNinjaPRO, PR #40)
* **Small Screens** — Lock screen, download sheet, onboarding and dialogs scroll in landscape and with large fonts
* **yt-dlp Update Channel** — Clearer dialog with a description for each channel

### 🛠️ Project

* **Website** — Faster pages, a new download page and an updated privacy policy
* **Unit Tests** — New tests for the queue, file names, stream detection, app lock and format choice
* **GitHub Actions** — All workflows use current action versions. Pull requests now run the unit tests and a full release build, and a release starts as a draft that can be checked before it goes public
* **GitLab CI** — Build image with Java 21 and Android SDK 37 included

## [3.1.0] - 2026-10-13

### 🔁 Retry All & Download Queue Recovery

* **Retry All on Home** — A Retry All button now appears in the "Recent downloads" header whenever a task is Canceled or Failed (Downloads page already had it)
* **Queued Tasks Survive Restarts** — Queued (Idle) tasks restore as queued after the app is force-stopped, instead of becoming Failed/Canceled
* **Retry All Always Visible** — Retry All is shown on the Downloads page even when a status filter is active

### 🎬 Download Fixes

* **Custom Video Formats Fixed** — Selecting a custom video format whose codec is reported as `none` now downloads the video instead of triggering an audio extraction (thanks @ptgullas, PR #29)
* **MP4 Output for Merged Videos** — Video downloads use MP4 unless MKV is selected
* **Configure Switch Respected** — With "Configure before download" turned off, Quick Download, share, and the URL button start the download straight away with your saved preferences (#30)
* **Quick Download Leaves No Background Service** — Canceling Quick Download no longer keeps "Seal is Downloading" running (#25)
* **Playlist Start Uses Saved Preferences** — Starting a playlist download directly now honors your global format and cookie settings
* **Playlist Share Works** — Sharing a playlist URL opens the selection sheet, and repeated fetches of the same playlist no longer get stuck (5 bugs fixed)
* **Output Template Accepts Any Template** — Custom templates no longer need `.%(ext)s`; the extension is added automatically (#14)
* **Douyin Login** — Douyin cookie login opens as a desktop session instead of redirecting to the download page (#27)
* **Smoother Progress Updates** — Progress callbacks are throttled (UI every 200 ms, notifications every 750 ms), fixing unresponsive menus and drawer on OEM ROMs (#10)
* **Notification Throttling for Custom Commands** — Progress notifications no longer flood the UI during custom command execution

### 🔋 Battery & Background Execution

* **Hide Battery Reminder** — New opt-out in General settings to stop the battery optimization popup from showing on the home screen (#26)
* **HarmonyOS Crash Fixed** — Battery settings no longer crash on HarmonyOS 4.x; a safe fallback is used (#20)
* **Battery Hint Visibility** — The battery hint in Settings is visible on Android 11+ (package visibility fix)
* **Android 13+ Intent Resolution** — Battery intent resolution uses the Tiramisu-compatible API

### 🧭 Navigation & Stability

* **Reliable Drawer Navigation** — Drawer items navigate reliably during active downloads (no more skipped navigation)
* **Crash Hardening** — Removed several crash paths in the download engine (task state races, null lookups, and unsafe throws)
* **Memory Leak Fix** — Download coroutine scope is cancelled on cleanup
* **Main-Thread Fix** — Media metadata is read off the main thread, and the retriever is always released (no ANR-level frame drops in the details sheet)
* **SD Card Directory** — The selected SD card folder is shown immediately after picking
* **Biometric & Auth Compatibility** — Works on older Android versions, and app-background authentication no longer re-prompts incorrectly
* **Safer File Creation** — Output directories are created recursively, and file creation failures are reported
* **Cookie Domain Parsing** — Cookie domains are sanitized, so malformed URLs no longer break cookie matching
* **Cookie Error Messages** — Missing or unreadable cookie profiles show a clear message instead of a confusing bot-detection error (#17)
* **Update Asset Resolution** — Update checks fall back to the universal APK when no architecture-specific asset matches

### 💖 Sponsors & Donations

* **Trust Wallet Donations** — Crypto Donations page includes a Trust Wallet deep link and QR code
* **Sponsor List** — Added new community supporters and moved the sponsor list URL to jsDelivr
* **Sponsor Likes** — Like counts are handled as 64-bit numbers

### 🛠️ Project & CI

* **Contribution Target** — Pull requests should target the `test` branch
* **GitLab CI** — APK artifacts are private and restricted to maintainers
* **README** — Star history chart uses a working embed

## [3.0.0] - 2026-07-30

### 🧰 Dedicated "More Tools" Section & Tool Suite

* **Dedicated "More Tools" Page** — Brand new centralized tools hub accessible from the navigation drawer and quick-access toolbar on the home screen
* **Home Screen Quick-Access Toolbar** — Added instant 1-tap shortcut icons on the main home screen to jump directly to dedicated utilities
* **Batch URL Import (Custom Playlist)** — Download multiple YouTube videos & audios simultaneously as a custom playlist with quality selection, animated color transitions, live URL line counter, paste success animations, and haptic feedback
* **Thumbnail Download Tool** — Dedicated tool to extract and download high-resolution video thumbnails with image format conversion options (PNG / WebP / JPG)
* **Video Info Download Tool** — Download full video metadata (title, description, tags, view count, upload date) as structured `.txt` or `.json` files with saved metadata management
* **Comment Download Tool** — Extract, download, and manage YouTube video comments as readable text or JSON files
* **Interactive Tool Cards** — Added long-press action sheets, info dialogs, and reordered grid layouts for easier navigation

### 👆 Swipeable Download Details Sheet

* **Spotify-Style Swipeable Sheet** — Switch between downloaded item details seamlessly by swiping left or right on the details bottom sheet
* **Smooth Pager Transitions** — Redesigned pager container to eliminate height flickering and improve item navigation responsiveness

### 🧹 Streamlined Configure & Download Flow

* **Removed Docs & Thumbnail Options from Dialogs** — Consolidated documentation and thumbnail downloads into their dedicated "More Tools" pages, cleaning up `DownloadDialogV2` and `FormatPage`
* **Format Page Enhancements** — Added grid/list layout toggle, selection summary subtitle, M3 `SegmentedButton` controls, compact format cards, soft borders, and animated chip transitions

### 🔋 Battery Optimization & Background Execution

* **Battery Optimization Re-Arming** — Centralized OEM detection (MIUI/HyperOS, ColorOS, iQOO, Samsung, etc.) that automatically re-prompts for battery optimization exclusions on app resume to prevent killed background downloads
* **Doze Mode Wake Lock Protection** — Prevents downloads from stalling in Deep Doze mode by maintaining CPU wake locks during active downloads
* **Android 12+ Foreground Service Fix** — Resolved `ForegroundServiceStartNotAllowedException` during background execution on Android 12 and higher

### 🍪 Cookie & Network Enhancements

* **Cookie Domain Matching Fix** — Properly aligns dot-prefixed domains (`.youtube.com`) with `includeSubdomains` flag, fixing cookie parsing issues on subdomains
* **Removed Legacy Proxy Feature** — Completely removed outdated Proxy settings and `ProxyManager` from Sealplus Extras, simplifying network handling

### 💖 Crypto Donation Support & Sponsors

* **Crypto Donations Page** — Added dedicated Crypto Donation page with Bitcoin (BTC) wallet support, QR codes, and updated UPI payment details
* **Updated Sponsors List** — Added latest community supporters to `sponsors.json`

### ⚡ Memory & Performance Optimization

* **In-Memory State Pruning** — Added automatic pruning of completed and cancelled download tasks from the in-memory state map, preventing memory leaks during long download sessions

## [2.9.0] - 2026-07-09

### 🍪 Manual Cookie Paste Dialog

* **Full Cookie Paste Interface** — Brand new `ManualCookieInputDialog` that lets you paste cookies directly into any profile without using the in-app browser
* **Three Format Support** — Automatically detects and parses Netscape (.txt), JSON (Cookie-Editor / EditThisCookie), and standard Cookie Header (name=value) formats
* **Import Options** — Paste from clipboard with one tap, or import from a .txt / .json file on your device using the system file picker
* **Live Cookie Count** — Character counter on the input field shows exactly how much data you've pasted
* **Format Chips** — Visual assist chips (Netscape / JSON / name=value) show supported formats at a glance
* **Clear Action** — Trash icon button clears the field instantly, only shown when content exists
* **Smart Validation** — Confirm button stays disabled until a valid URL and non-empty cookie text are entered
* **Icon Badge** — Modern circular badge with primary container color replaces the plain icon for a polished look
* **Priority Over Browser Cookies** — Profiles with manually pasted cookies are used first, skipping CookieManager entirely

### ⚠️ Facebook/Instagram Account Ban Warning

* **Safety Notice** — A prominent red warning callout (errorContainer background with WarningAmber icon) is displayed inside the paste dialog
* **Clear Message** — Warns that using your personal Facebook or Instagram account cookies may get the account banned
* **Recommendation** — Strongly advises using a throwaway or secondary account for downloading

### 🛡️ Anti-Bot Detection for Meta Login Pages

* **Two-Layer Bypass** — Implements a sophisticated two-layer approach to bypass Meta's (Facebook/Instagram) bot detection:
  + **Layer 1 (Sec-CH-UA Header)**: Uses `UserAgentMetadata` API (WebView 112+) to rewrite the User-Agent client hints — replaces "Android WebView" brand with "Google Chrome" while preserving version numbers, preventing server-side detection via `Sec-CH-UA` headers
  + **Layer 2 (JavaScript Runtime)**: Injects an `ANTI_DETECTION_SCRIPT` via `DocumentStartScript` API that shims `window.chrome` with full mock objects (`app`, `runtime`, `loadTimes`, `csi`), sets `navigator.webdriver = false`, patches `navigator.languages`, and overrides `navigator.userAgentData.brands` as a JS fallback
* **Fallback Support** — On older WebView versions without `DocumentStartScript`, the script is injected via `onPageStarted` callback
* **Transparent Background** — WebView background changed to transparent to prevent white flashes on dark-themed sites

### 🔄 Multi-Window Popup Support for Login Flows

* **Popup Window Handling** — WebView now supports `window.open()` and `target="_blank"` popups via `setSupportMultipleWindows(true)` and `WebChromeClient.onCreateWindow`
* **Popup Overlay** — Popups render inside the app as a closeable overlay with its own `WebView`, keeping you in the login flow
* **Back Button Priority** — Back press closes popup first, then navigates the main WebView back, then dismisses the page
* **Cookie Sync** — Cookies are flushed on every `onPageFinished` and before navigation, ensuring login state is preserved

### 🔐 Cookie Management & Database Rewrite

* **Cookie Storage Rewrite** — Cookie reading completely rewritten from direct SQLite database access to `CookieManager.getCookie()` API, eliminating database path issues across Android versions
* **HttpOnly & Expiry Support** — `Cookie` data class now tracks `isHttpOnly` flag and expiry timestamps; expired cookies are automatically skipped
* **Chromium Timestamp Conversion** — Added `chromiumTimeToUnixTimestamp()` for accurate expiry comparison
* **Lifecycle Auto-Refresh** — Cookies now refresh automatically every time the screen resumes (ON_RESUME lifecycle event), using `LaunchedEffect(cookieRefreshKey)` instead of the old `DisposableEffect(shouldUpdateCookies)` pattern
* **Cross-Profile Deduplication** — Cookie list deduplicates by `domain|name` via HashSet when reading from multiple profiles
* **Crash-Proof Startup** — Cookie file write at startup wrapped in `runCatching` to prevent disk-full crashes
* **Manifest Update** — Added `<queries>` block with OEM package declarations for Android 11+ package visibility compliance

### 📄 Download Documentation Feature

* **Save Video Metadata as Text** — New "Download Docs" option that saves video title, uploader, upload date, duration, source URL, tags, and full description as a `.txt` file alongside your download
* **Automatic Workflow** — After download completes, `DownloadUtils.writeDocsTextFile()` creates the file in a `SealPlus/docs/` subdirectory and shows a success toast
* **Smart Toggle** — Toggle available in both DownloadDialogV2 and FormatPage; when enabled without selecting a format, tapping download directly saves docs without a video file
* **Format Reset** — Suggested format selection resets automatically when docs mode is switched on/off
* **Format Page Integration** — FormatConfig.downloadDocs flag, FilterChip toggle, overridePreferences passed to TaskFactory
* **Persistence Removed** — Download docs toggle is session-only (defaults to false each time), keeping the dialog clean

### 🔧 Download Resilience & Retry

* **Enhanced Retry Settings** — New `enableRetryOptions()` extension on `YoutubeDLRequest` adds comprehensive retry configuration:
  + `--retries=10`, `--fragment-retries=10`, `--extractor-retries=3`, `--file-access-retries=3`
* **Exponential Backoff** — `--retry-sleep` uses HTTP exponential backoff `exp=1:120` and fragment-level backoff `exp=1:60` to prevent HTTP-429 rate-limit escalation
* **Extended Timeouts** — Info-probe socket timeout increased from 5s to 15s; retry limit increased from 1 to 3
* **Aria2c Protocol Scoping** — `--downloader` scoped to `http,https,ftp,ftps:libaria2c.so` instead of all protocols, improving compatibility
* **External Downloader Args** — Added `--file-allocation=none`, `--max-tries=5`, `--retry-wait=2`, `--console-log-level=warn` for more reliable aria2c operation
* **Concurrent Fragments** — `--concurrent-fragments` now works alongside aria2c when `concurrentFragments > 1`
* **Network Availability Check** — FormatPage verifies network connectivity before allowing download to proceed

### 🎬 Format Selection Improvements

* **MP4-Only Filter** — New toggle that filters the format list to show only MP4-compatible formats (video: `mp4`, audio: `m4a`); enabled by default, gracefully falls back to unfiltered list if filtering would leave nothing
* **Coil 3 OkHttp Network Fetcher** — Integrated `OkHttpNetworkFetcherFactory` for Coil 3 with a desktop Chrome 124 User-Agent interceptor, improving thumbnail and artwork loading reliability
* **Implausible Size Filtering** — New `FormatValidator.filterImplausibleVideoSizes()` removes formats with unrealistically low bitrates for their resolution (e.g., 4K < 1500 kbps), with per-format debug logging

### 🎨 UI Polish

* **Download Dialog V2 Redesign**
  + `ConfigurePage` now uses `verticalScroll` with `windowInsetsPadding` for proper keyboard handling
  + Section titles upgraded to `Text` with `labelLarge`/`primary` styling replacing `DrawerSheetSubtitle`
  + `FilterChip` components redesigned with `RoundedCornerShape(50dp)` and 36dp height for modern pill shape
  + `FlowRow` used for additional settings, max 3 items per row with 8dp spacing
  + `ExpandableTitle` converted to animated `Surface` card with `surfaceContainerLow`, 12dp rounded corners, and animated rotation arrow
  + `SingleChoiceItem` redesigned with `primaryContainer` selection, circular check icon, semi-bold title font
  + `DownloadTypeSelectionGroup` uses `SingleChoiceSegmentedButtonRow` for 3-type selection
  + `ActionButtons` converted to `Row` with weighted cancel (1f) and action (2f) buttons, both pill-shaped 50dp
  + Removed unused Cancel icon from action buttons; cancel text constrained to single line

* **Battery Optimization Dialog**
  + Centralized in new `BatteryUtil` object with OEM-specific detection for 8 manufacturers (OPPO, Realme, Xiaomi, Vivo, Huawei, Samsung, Motorola, Nothing)
  + OEM-specific intent builders for battery settings (MIUI/HyperOS power keeper, OPPO/ColorOS, Vivo/iQOO, Huawei/Honor, Samsung)
  + `isIgnoringViaAppOps()` checks both PowerManager and AppOps for accurate detection
  + Xiaomi-specific: early return `false` because MIUI/HyperOS reports false positives; added HyperOS/MIUI 16+ and MIUI 12-15 intent targets
  + Dialog dismissal now persisted via `BATTERY_DIALOG_DISMISSED` preference — once dismissed, dialog won't show again
  + Dynamic OEM-specific description text loaded via `BatteryUtil.getBatterySettingsDescResId()`
  + Updated Xiaomi battery settings instructions in strings with MIUI/HyperOS-specific steps

---

### 🎨 Settings & About Page Redesign

* **Full-Width Settings LazyColumn Layout**
  + Settings page now uses a full-width `LazyColumn` with consistent `PreferenceItem` + trailing chevron icons for every navigation row
  + Added visual grouping with 16dp `Spacer` dividers between logical sections: Download → Customization → Extras
  + Sponsor card now uses `primaryContainer` / `onPrimaryContainer` color pairing for a prominent, themed appearance

* **Card-Based About Page Redesign**
  + About page completely rebuilt with a 2-column grid of `CommunityCard` components — each card shows an icon, title, and description in a clean `surfaceVariant` container with 12dp rounded corners
  + New **Website** card linking to `sealplus.in`
  + Auto-Update toggle now rendered as a standalone `Card` with a `Switch` control, separate from the community links grid
  + "View Onboarding" moved to a dedicated card with chevron icon
  + Version & package name displayed as a centered footer caption
  + Removed old `PreferenceItem`, `PreferenceSwitchWithDivider`, and clipboard-based package copy

* **New SettingsGridItem / SettingsGridSwitchItem Composables**
  + Added `SettingsGridItem` and `SettingsGridSwitchItem` — card-based composables with icon, bold title, description, and optional switch
  + Designed for use in future settings sections that benefit from a grid/card layout

### 🔌 Accompanist → Platform API Migration

* **Permissions Replaced with ActivityResultContracts**
  + Removed `accompanist-permissions` dependency; all `rememberPermissionState()` usages migrated to `rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission())`
  + Affected pages: `DownloadPage`, `DownloadDirectoryPreferences`, `GeneralDownloadPreferences`
  + Permission checks now use `ContextCompat.checkSelfPermission()` for consistency

* **WebView Replaced with Platform AndroidView**
  + Removed `accompanist-webview` dependency; Cookie profile WebView page migrated to raw `WebView` via `AndroidView` factory
  + Page title tracked via `WebChromeClient.onReceivedTitle` callback with `mutableStateOf`

* **Pager Indicators Replaced with Custom Row**
  + Removed `accompanist-pager-indicators` dependency; `HorizontalPagerIndicator` replaced with manual `Row` + `Box` dots with `CircleShape` clip and proper coloring

* **Accompanist Dependency Fully Removed**
  + Deleted `bundles.accompanist` from version catalog and all three accompanist library entries

### 📦 Bulk Dependency Update

* **Gradle 9.5.1 & AGP 9.2.1**
  + Upgraded from Gradle 8.13 / AGP 8.13.2 to Gradle 9.5.1 / AGP 9.2.1
  + Removed `com.android.build.api.variant.FilterConfiguration` direct import (now fully qualified)

* **Kotlin 2.3.21 with K2 Compiler**
  + Upgraded from Kotlin 2.0.21 → 2.3.21
  + KSP updated to `2.3.9`; Kotlin Compose compiler plugin aligned
  + `kotlin-android` plugin removed from all modules (now implicit via AGP)

* **Compose BOM 2026.05.01**
  + Upgraded from 2025.01.00 → 2026.05.01
  + Added `androidx.compose.material` to the compose bundle
  + Fixed breaking API changes: `SheetState` constructor → `rememberModalBottomSheetState()`, `ExposedDropdownMenuDefaults.outlinedTextFieldColors()` → `textFieldColors()`, `LocalOverscrollFactory` removed

* **Coil 3 Migration (io.coil-kt.coil3)**
  + Upgraded Coil 2.7.0 → 3.4.0 with group ID changed from `io.coil-kt` to `io.coil-kt.coil3`
  + Imports updated from `coil.compose` → `coil3.compose`
  + `ImageRequest.Builder` simplified for Coil 3 API

* **Android SDK 37 (Android 17)**
  + compileSdk / targetSdk upgraded from 36 → 37
  + All GitHub workflow actions updated (`android-actions/setup-android@v4`)
  + GitLab CI image updated to `mobiledevops/android-sdk-image:34.0.1`

* **Other Version Bumps**
  + Room 2.6.1 → 2.8.4 | Koin 4.0.0 → 4.2.1 | MMKV 1.3.12 → 1.3.16
  + Coroutines 1.10.1 → 1.11.0 | Serialization 1.7.3 → 1.11.0 | ktfmt 0.20.1 → 0.26.0
  + AndroidX Core 1.17.0 → 1.19.0 | Activity 1.12.2 → 1.13.0 | Navigation 2.9.6 → 2.9.8
  + Material 1.12.0 → 1.14.0 | Graphics 1.0.4 → 1.1.0 | ConstraintLayout 1.1.0 → 1.1.1
  + datetime 0.6.1 → 0.8.0 | Espresso 3.6.1 → 3.7.0 | TestExt 1.2.1 → 1.3.0
  + Added `androidx.documentfile:documentfile:1.1.0`
  + Removed unused `kotlin-android` plugin alias

### 🐛 Bug Fixes & Stability

* **LockScreen Biometric Prompt Fix**
  + Added `biometricShown` flag to prevent repeated biometric prompts on recomposition
  + Added `context.isFinishing` guard before calling biometric prompt callback
  + `biometricShown` properly reset after authentication completes, errors, or fails — preventing stale state

* **MainActivity LockScreen Deferred Until Onboarding**
  + Lock screen evaluation moved from `remember` initializer to `LaunchedEffect(showOnboarding)` to prevent lock screen from flashing during onboarding flow

* **QuickDownloadActivity Crash Fix**
  + Added early `return` after `finish()` when `sharedUrlCached` is empty, preventing continued execution on a finishing activity

* **DownloaderV2 NetworkCallback Memory Leak Fix**
  + Network callback extracted from `init` block to a named field `networkCallback` for proper unregistration
  + Added `cleanup()` method that unregisters the callback via `App.connectivityManager.unregisterNetworkCallback()`
  + `cleanup()` called on crash (`GlobalContext.getOrNull()?.get<DownloaderV2>()?.cleanup()`) and `onLowMemory()`

* **App.onLowMemory Handling**
  + Added `onLowMemory()` override that calls `DownloaderV2.cleanup()` for early resource release under memory pressure

* **SponsorUtil OkHttpClient Leak Fix**
  + Removed singleton `httpClient` field (was holding proxy reference forever)
  + `getClient()` now creates a fresh `OkHttpClient` per call, preventing leaked connections

* **NotificationUtil Redundant Cancel Removed**
  + Removed redundant `notificationManager.cancel(notificationId)` before `notify()` in error notification builder

* **CrashReportActivity Cleanup**
  + Removed `onDestroy()` with `finishAffinity()` to prevent potential IllegalStateException during activity teardown

* **DatabaseUtil Destructive Migration Fallback**
  + Added `fallbackToDestructiveMigration()` as a safety net for unexpected schema states

* **UpdateUtil checkForUpdate Made Safe**
  + Changed to `suspend fun` running on `Dispatchers.IO` with `withContext` + `runCatching` to prevent ANR from network calls on main thread

### 🌐 APK Output Naming Refinement

* **Consistent Output File Names**
  + Moved APK naming logic from deprecated `applicationVariants.all` block to the `androidComponents.onVariants` callback
  + Output file format: `SealPlus-{version}-{abi}.apk` (e.g. `SealPlus-2.8.0-arm64-v8a.apk`)
  + Removed redundant `FilterConfiguration` import (fully qualified inline)

### 🏗️ Build Configuration Cleanup

* **Debug Build Cleanup**
  + Removed `resValue("string", "app_name", "Seal Plus Debug")` from debug build type
  + Removed root `build.gradle.kts` superfluous `kotlin.android` plugin declaration
  + Added `android.disallowKotlinSourceSets=false` in `gradle.properties`

### 🌍 Website Redesign & SEO Overhaul

* **Complete sealplus.in Redesign**
  + New hero section with refined positioning and SEO-optimized structured data (SoftwareApplication + AggregateRating schema)
  + Support CTA section with statistics cards and donation call-to-action
  + Step-by-step **How to Install** guide with `HowTo` schema markup
  + **Seal Plus vs Seal app** comparison table with responsive mobile layout
  + **FAQ accordion** using native `<details>` elements with custom styling
  + Navigation now links to Support, Contact, and Privacy pages
  + Updated OG tags, meta descriptions, and keywords for better search visibility

* **New Support Page**
  + Dedicated `/support.html` with donation options: UPI, PayPal, GitHub Sponsors
  + Section explaining why support is needed, how contributions help
  + Live sponsors grid populated from `sponsors.json`

* **New Contact Page**
  + `/contact.html` with contact form (Formspree integration), support details sidebar, and highlights section
  + Average response time indicator

* **Complete CSS Rewrite**
  + New glassmorphism design system with CSS custom properties, dark theme, responsive breakpoints
  + Loading skeletons, toast notifications, modal overlays, sponsor cards
  + Accessibility improvements (reduced motion, aria labels, keyboard support)

* **Updated Sitemap & Privacy**
  + `sitemap.xml` updated with all new pages and correct lastmod dates
  + `privacy.html` updated with new cross-links

---

## [2.7.0] - 2026-05-22

### 🎁 Monetization & Support

* **GitHub Sponsors Integration**
  + Added **GitHub Sponsors** as a new donation option in the Support Developer page
  + Links directly to https://github.com/sponsors/MaheshTechnicals for supporting development
  + Updated gradient colors for the GitHub Sponsors button (bright blue to dark gray)
  + Removed outdated "Buy Me a Coffee" donation option and cleaned up related constants

### 📦 Database & File Management

* **Database Schema Upgrade (v7 → v8)**
  + Added `videoId` field to `DownloadedVideoInfo` entity for better video tracking
  + Enhanced download history with unique video identifiers
  + Automatic migration from schema v7 to v8 with proper default values

* **Enhanced Temp File Deletion**
  + Improved `FileUtil.deleteTempFilesForTask()` to use both `baseName` and `videoId` for more accurate cleanup
  + Temp files associated with downloads are now more reliably identified and removed
  + Better handling of edge cases where files were renamed or moved

### 🗑️ User Experience

* **Task Deletion Confirmation Dialog**
  + New confirmation dialog shown before deleting active download tasks
  + Displays task title/URL and requires explicit user confirmation before removal
  + Prevents accidental deletion of ongoing downloads
  + Properly cleans up associated temp files before removing the task

* **Improved Download State Management**
  + Network pause state now correctly determines appropriate action (Download or FetchInfo) based on current download state
  + Better handling of tasks waiting for network availability
  + Fixed `waitingForNetwork` logic to prevent stale states

---

## [2.6.0] - 2026-04-27

### 🔒 Security Hardening

* **PBKDF2 PIN Hashing**
  + PIN-based App Lock now hashes passwords using **PBKDF2WithHmacSHA256** with a unique 16-byte random salt and 200,000 iterations — replacing the weak single-pass SHA-256 approach
  + Existing PIN users are automatically migrated to the new secure hash on next unlock
  + Industry-standard protection against brute-force and rainbow-table attacks

* **Removed Overly Broad Storage Permission**
  + `MANAGE_EXTERNAL_STORAGE` has been removed from the manifest
  + All download paths now work without requiring the "All Files Access" permission

* **ADB Backup Protection**
  + MMKV preferences (which store your PIN hash, security settings, and download preferences) are now excluded from ADB backups via `backup_rules.xml`
  + Prevents sensitive configuration from leaking through device backups

* **NotificationActionReceiver Secured**
  + `NotificationActionReceiver` is now explicitly set to `exported=false` in the manifest, preventing third-party apps from sending fake notification action intents

* **MITM Prevention on Proxy**
  + `--no-check-certificate` is now automatically disabled when a proxy is active, preventing man-in-the-middle attacks when routing traffic through a proxy server

* **Replaced Embedded GitHub Token**
  + Sponsor data is now fetched from a public, unauthenticated JSON URL — no API token embedded in the APK

* **Proxy Security Warning Dialog**
  + A security warning `AlertDialog` is now shown before enabling the free proxy mode, informing users of the risks of routing traffic through unknown third-party servers

### 🛡️ Brute-Force Protection

* **30-Second Lockout on App Lock**
  + After 5 failed PIN attempts, the App Lock screen now shows a **30-second countdown timer** before allowing further attempts
  + Countdown is fully animated and stored in state surviving recomposition

### 🐛 Stability & Correctness (20 Fixes)

* **Context Leak Fixed**
  + `MainActivity` no longer overwrites `App.context` with the Activity context — prevents memory leaks and crashes on activity recreation

* **Replaced runBlocking Calls**
  + All `runBlocking` usages in `MainActivity` and `QuickDownloadActivity` replaced with `lifecycleScope.launch(Dispatchers.IO)`, preventing ANRs on slow devices
  + `PreferenceUtil.getTemplate()` retry loop migrated from `runBlocking` to proper coroutine

* **OkHttp Client Improvements**
  + Added explicit connect/read/write timeouts to the `UpdateUtil` HTTP client
  + `OkHttpClient` singletons now shared across `ProxyManager`, `ProxyValidator`, `SponsorUtil`, and `FormatValidator` — eliminates per-call thread pool churn and reduces memory pressure

* **Resource Leak Fixes**
  + `SQLiteDatabase` and `Cursor` now properly closed with `.use{}` blocks even on exception
  + `DownloadUtil` archive file now streamed line-by-line instead of fully read into memory

* **Coroutine & State Fixes**
  + 5-minute deadline added to `addToDownloadQueue` to prevent coroutine leaks
  + `ConcurrentHashMap` used for `resumedProgressMap` and `retryCountMap` in `DownloaderV2` to prevent race conditions
  + `updateJob` in the updater page now held in `remember { mutableStateOf }` to survive recomposition
  + `distinctUntilChanged` added and `flowOn` position corrected in `VideoListViewModel`
  + Koin `get<DownloaderV2>()` moved from field initializer to `onReceive()` body in `NotificationActionReceiver`

* **Error & Notification Fixes**
  + Error notifications now use `throwable.message` instead of `stackTraceToString()` to avoid truncated/ugly system notifications
  + `isServiceRunning` flag in `App` now `@Volatile` and correctly reset in `onServiceDisconnected`
  + `COMMAND_DIRECTORY` path now correctly persisted when calling `updateDownloadDir`
  + Null-safe response body handling in `UpdateUtil.getLatestRelease` and `downloadApk`
  + OkHttp response socket properly closed in `ProxyValidator.testConnection`

* **Download & Format Fixes**
  + `av01` codec removed from the unsupported video codecs blacklist — AV1 downloads now work correctly
  + `FormatValidator.filterValidFormats` parallelized with `async/awaitAll` for faster format page loading
  + `makeKey()` now uses a null-char (`\0`) delimiter to prevent hash collisions between URL+template combos
  + Fixed literal `"null"` string being stored in download records when URL was null
  + `HomePageViewModel.updateState(Idle)` now only called inside `onSuccess`, not on every state change
  + DB write moved before `StateFlow.update{}` in `CookiesViewModel` to prevent stale UI state

* **Backup & File Fixes**
  + Backup filename now uses `SimpleDateFormat("yyyy-MM-dd_HH-mm-ss")` for consistent cross-platform filenames
  + `importBackup` correctly handles template import logic
  + `hideItem`/`unhideItem` now uses atomic `renameTo()` with copy+delete fallback for reliability
  + `FileUtil.getRealPath` improved with `Log.w` for non-primary storage paths

### 🎨 Material3 1.3.1 Stable Migration

* **Upgraded from Alpha to Stable Compose BOM**
  + Switched from `compose-bom-alpha` to the stable `compose-bom` (Material3 1.3.1)
  + Resolved all breaking API changes introduced in the stable release

* **Fixed API Breaking Changes**
  + `SheetState`: replaced deprecated `velocityThreshold` / `positionalThreshold` parameters with `density` in `ModalBottomSheetM3`, `ActionSheet`, `DownloadDialogV2`, and `SponsorPage`
  + `TooltipDefaults`: replaced removed `rememberTooltipPositionProvider()` with `plainTooltipPositionProvider()` in `DownloadPage` and `PlaylistSelectionPage`
  + `ExposedDropdownMenu`: replaced alpha-only `ExposedDropdownMenuAnchorType` with stable `MenuAnchorType` in `YtdlpUpdateDialog`

* **Dependency Downgrades to Stable**
  + `OkHttp` downgraded from `5.0.0-alpha.14` → `4.12.0` (stable)
  + `androidx.biometric` upgraded to `1.2.0-alpha05` for better OEM compatibility

### 🏠 Home Page Sync Fix

* **Instant Recent Downloads Sync**
  + Replaced lifecycle-gated `collectAsStateWithLifecycle` with a composition-lifetime `LaunchedEffect` collector for the download history flow
  + Deletions made on the VideoList page are now reflected in **Recent Downloads instantly** without needing a process restart
  + Added `LaunchedEffect(recentDownloads)` to prune stale `localHiddenIds` entries when DB records are removed

* **Real-Time Missing File Detection**
  + File existence for each Recent Download card is now re-checked on every `ON_RESUME` event using `produceState` with a `lifecycleRefreshTrigger`
  + Files deleted from the OS file manager now **gray out immediately** the next time you return to the home screen — no process kill required

### 🌐 Sponsor Data Refactor

* **New Social Account & Sponsorship Data Classes**
  + `SocialAccount`, `SocialAccounts`, `SponsorEntity`, `Tier`, and `SponsorShip` data classes added for structured sponsor data
  + Sponsor page now renders richer profile information from the new model

* **Thread-Safe Sponsor Cache**
  + Sponsor data cache in `SponsorUtil` is now protected with `@Volatile` + synchronized double-checked locking
  + Compose state mutations dispatched to the Main thread in `SponsorPage` to prevent `IllegalStateException`

### 🌍 Website & SEO Improvements

* **Official Sealplus Website**
  + CNAME configured for the official Sealplus domain
  + `sitemap.xml` added and linked in `index.html` and `privacy.html`
  + `robots.txt` added to manage web crawler access
  + Google site verification meta tag added
  + Canonical and sitemap links updated to reflect the new domain
  + Title, description, and keywords updated for Sealplus branding

---

### 📦 Installation

Download the appropriate APK for your device:

* **Universal APK**: Works on all devices (recommended)
* **arm64-v8a**: For 64-bit ARM devices (most modern phones)
* **armeabi-v7a**: For 32-bit ARM devices
* **x86_64**: For 64-bit x86 devices
* **x86**: For 32-bit x86 devices

### ✨ Key Features (v2.6)

* 🔒 **PBKDF2 PIN Hashing** - Industry-standard 200K-iteration secure PIN protection with salt
* 🛡️ **30-Second Brute-Force Lockout** - Countdown timer after 5 failed PIN attempts
* 🔐 **Removed Overly Broad Storage Permission** - No more MANAGE_EXTERNAL_STORAGE required
* 💾 **ADB Backup Protection** - MMKV sensitive data excluded from device backups
* 🚫 **MITM Prevention** - SSL checking re-enabled when proxy is active
* 🧹 **20 Stability & Correctness Fixes** - Context leak, runBlocking, timeouts, resource leaks, race conditions
* 🎨 **Material3 1.3.1 Stable** - Migrated from alpha BOM, OkHttp stable 4.12.0
* 🏠 **Instant Home Page Sync** - Recent Downloads instantly updated on deletion or file removal
* 🌐 **Sponsor Data Refactor** - Thread-safe cache, richer profile data
* ⏯️ **Pause/Resume downloads** with queue support
* 🌐 Download from 1000+ sites via yt-dlp

---

## [2.5.0] - 2026-04-06

### 🔒 Hidden Content & Privacy

* **Hidden Content Management System**
  + New **Hidden Content** page accessible directly from the navigation drawer
  + Mark any downloaded video as hidden — it disappears from the home page and download list instantly
  + Hidden files are physically relocated to a **private isolated directory** inaccessible from the system file manager
  + Access requires **PIN or biometric authentication** via the existing App Lock system
  + If App Lock is not set up, the app shows a clear error message guiding you to Settings → SealPlus Extras → App Lock
  + Optimistic UI: the card vanishes immediately on hide action before the database write completes

### 🎨 Format Selection UI Overhaul

* **Redesigned Format Cards**
  + File size and bitrate are now shown in dedicated sections on every format card
  + Improved visual hierarchy for codec, resolution, and quality information at a glance

* **List View for Format Cards**
  + New list-style layout option for format cards in the format selection page
  + Toggle it on or off from Settings → SealPlus Extras

* **Merge Audio Stream Option**
  + New toggle on the Format Page to merge a separate audio stream into the selected video format
  + Hint text is displayed when the merge option is active so you always know what will happen

* **Removed Suggested Section**
  + The "Suggested" section has been removed from the format selection page for a cleaner layout

* **Download Dialog Loading State**
  + Loading screen in the download dialog now shows a thumbnail image alongside the progress indicator instead of a plain spinner

* **SealPlus Extras Expanded**
  + New format-related preference options added to the SealPlus Extras settings page

### ⬇️ Download Engine Reliability

* **Auto-Retry on Network Error**
  + Downloads that fail due to a network drop are automatically retried up to **3 times** with a 5-second delay between each attempt
  + Progress text shows `Retrying (1/3)...` during backoff so you always know what's happening

* **Resume Partial Downloads**
  + `--continue` is now always passed to yt-dlp so interrupted downloads pick up from the partial file instead of restarting from scratch

* **WiFi-Only Mode Fully Enforced**
  + The network restriction setting now enforces inside the download engine itself, not just at the enqueue step
  + Queued tasks **automatically resume** the moment a suitable network becomes available again

* **Fixed Task ID Collision**
  + Downloading the same URL twice with identical settings would previously overwrite the first task in the queue
  + Each task now receives a guaranteed-unique ID based on timestamp

### 📊 Download Progress UI

* **Active Download List Sorting**
  + Downloads are now sorted in a strict, stable order: Running → ReadyWithInfo → Idle → Paused → Canceled/Error → Completed
  + Within each group, newer tasks appear first
  + Completed tasks are shown in the active list only until they appear in the recent-downloads section — no duplicates

* **Speed & ETA on Home Cards**
  + Active download cards now show live speed and estimated time, e.g. `2.50 MiB/s  •  ETA 00:03`

* **Merging Phase Detection**
  + Download cards now correctly show **"Merging..."** while yt-dlp is post-processing instead of staying frozen at 100%

* **Fixed -1% / 0% Progress Bug**
  + During the initial phase before yt-dlp reports real progress, the percentage is now hidden instead of showing `-1%` or `Paused 0%`
  + Progress bar shows a smooth **indeterminate/pulsing animation** when no progress data is available yet

### 🗂️ Completed Downloads

* **Missing File Detection**
  + If a downloaded file has been deleted or moved, its home page card now renders **grayed out** with a broken-image icon and "File no longer available" label

### ⚡ Performance Improvements

* **Reduced CPU Usage During Downloads**
  + The internal task scheduler now only fires when a task actually changes state (starts, finishes, errors, pauses) — not on every progress update

* **Reduced Battery & Storage Writes**
  + Full task list serialization to MMKV storage now only happens on meaningful structural state changes, cutting storage I/O to near zero during normal download progress

### 🌍 Translations

* **61 Languages Updated**
  + New `video_audio_merge_hint` and `download_and_merge` strings added across all 61 supported languages

* **Build-Breaking Escape Fix**
  + Corrected unescaped apostrophes in Belarusian (`be`), Punjabi (`pa`), and Ukrainian (`uk`) string files

* **Complete Hebrew Translation** — thanks to [@613avi](https://github.com/613avi)
  + 185 previously missing Hebrew strings have been filled in

* **Improved Turkish Translation** — thanks to [@mikropsoft](https://github.com/mikropsoft)
  + Revised and improved accuracy across dozens of Turkish strings

### 🔧 Other Fixes & Improvements

* Added option to **ignore SSL certificates** for filtered networks (e.g. Netfree) — thanks to [@613avi](https://github.com/613avi)
  + `--no-check-certificate` applied across all 5 request paths: playlist info fetch, video info fetch, video download, and both custom command execution paths
* Navigation drawer header layout polished — improved text hierarchy, spacing, and logo alignment
* Sponsors page and component architecture refactored for cleaner separation of concerns
* Removed & cleaned up unused imports across 24 source files (89 lines removed)

---

## [2.4.0] - 2026-03-10

### ✨ Animated Branding & Visual Polish

* **Animated Glowing "+" Logo**
  + The "+" in "Seal+" on the home page now features a flowing gradient animation (primary → tertiary → secondary)
  + Continuous pulsing glow shadow effect for a premium, eye-catching look
  + Hardware-accelerated infinite transition for smooth 60fps rendering

* **Gradient Circular Progress Indicator**
  + Replaced the plain loading spinner in the download dialog with a premium sweep-gradient spinner
  + Rotating arc with breathing animation and smooth color shifting (primary → tertiary → secondary)
  + 48dp canvas-based implementation with `StrokeCap.Round` for modern aesthetics

### 🎨 UI & Theme Enhancements

* **Typewriter URL Placeholder Animation**
  + The "Enter URL to download" placeholder text now reveals character-by-character with a typewriter effect
  + Flowing gradient brush on the placeholder text matching the Seal+ brand colors
  + One-time animation on page load (50ms per character) for a clean, premium feel

* **Redesigned Navigation Drawer Header**
  + Center-aligned modern header layout with app logo (512×512 splash logo), "Seal Plus" title, "Download Manager" subtitle, and version badge
  + Removed active/selected state highlighting from all drawer items for a cleaner look
  + Reorganized drawer menu items into logical groups for better navigation clarity

* **Dark Theme On by Default**
  + New installations now default to dark theme instead of following the system setting
  + Existing users keep their saved preference; everyone can still switch in Settings → Look & Feel

### 🎯 Consistent Icon Theming

* **Material Theme Color Refactor**
  + Refactored icon tinting across 30+ screens to use `MaterialTheme.colorScheme` instead of hardcoded colors
  + Icons now use `primary`, `secondary`, and `tertiary` colors from the active theme
  + Ensures consistent look across Light, Dark, and Gradient Dark themes

### 🍞 Themed Toast System

* **Custom Themed Toast Manager**
  + Replaced standard Android toasts with a branded themed toast system
  + Toasts now match the app's Material 3 color scheme with rounded corners and proper styling
  + Integrated across all activities for a unified notification experience

### 🔗 Share Intent & Navigation

* **Share Intent URL Handling**
  + URLs shared from other apps (browsers, social media) now automatically pre-fill in the download input field
  + Seamless integration — tap "Share" in any app, select Seal Plus, and the URL is ready to download

* **Navigation Route Updates**
  + Sponsor page navigation now redirects to the Support Developer page for streamlined user flow
  + Settings toggle click behavior and icon animations improved for better UX

---

### 📦 Installation

Download the appropriate APK for your device:

* **Universal APK**: Works on all devices (recommended)
* **arm64-v8a**: For 64-bit ARM devices (most modern phones)
* **armeabi-v7a**: For 32-bit ARM devices
* **x86_64**: For 64-bit x86 devices
* **x86**: For 32-bit x86 devices

### ✨ Key Features (v2.4)

* ✨ **Animated Glowing "+"** - Flowing gradient animation on Seal+ branding
* 🎨 **Typewriter URL Placeholder** - Character-by-character animated input hint
* 🔄 **Gradient Spinner** - Premium sweep-gradient loading indicator
* 🧭 **Redesigned Navigation Drawer** - Center-aligned header with logo and version badge
* 🎯 **30+ Icon Theme Refactor** - Consistent MaterialTheme colors across all screens
* 🍞 **Themed Toast System** - Branded toast notifications matching app theme
* 🔗 **Share Intent Support** - Pre-fill URLs from external app shares
* 🌙 **Dark Theme Default** - Dark mode enabled by default for new users
* ⏯️ **Pause/Resume downloads** with queue support
* 🌐 Download from 1000+ sites via yt-dlp

---

## [2.3.0] - 2026-03-03

### ⚙️ Seal Plus Extras Enhancements

* **Aria2c Connection Control**
  + Added a connection count selector in Settings → Seal Plus Extras
  + Choose between 2, 4, 8, 16, 32 or more simultaneous aria2c connections to maximize download speed
  + Setting takes effect immediately on the next download

* **Sponsor Support Dialog Controls**
  + Added a dedicated *Support & Sponsorship* section in Seal Plus Extras
  + Users can configure how often the sponsor support dialog is shown: Off, Weekly, or Monthly
  + Dialog opens the Support Developer page when tapped, respects the chosen schedule, and persists timing across restarts

### 📊 Download Details Improvements

* **Average Speed Display**
  + Download Details dialog now shows the computed average download speed (e.g. `3.2 MB/s`)
  + Derived from total file size ÷ elapsed download time for accurate reporting
  + Hidden automatically for older history entries that predate this feature

* **Download Time Display**
  + Download Details dialog now shows total time taken (e.g. `2m 34s`)
  + Captured as precise start-to-end duration around the actual yt-dlp execution
  + Available in both the active-download details panel and the history drawer
  + Stored in the database (Room migration v5 → v6, existing rows default to `-1`)

### 🎨 UI & Format Card Improvements

* **Clean Resolution Labels on Format Cards**
  + Format selection cards now show concise human-readable titles (`1080×1920`) instead of raw yt-dlp format strings
  + Priority order: explicit width/height metadata → `Format.resolution` field → regex-extracted `WxH` → audio-only label → format ID fallback
  + Applied to both suggested-format items and individual format list items

* **Redesigned Video Detail Drawer**
  + Overhauled download-history detail sheet with a modern card-based layout
  + 16:9 thumbnail card with rounded corners, source-URL card with copy/open actions
  + Stats grid showing Download Time and Average Speed side-by-side
  + Full-width Delete (outlined, error color) and Share/Re-download action buttons

### 🚀 Smart Stream-Merge Routing

* **Platform-Aware Format Selection**
  + Only YouTube and Reddit natively separate video-only and audio-only streams, so they continue to use the merge path (`videoId` + `audioId`)
  + All other platforms serve fully-muxed video+audio streams; the default download now picks the best combined format directly via `videoAudioFormats`, skipping the redundant merge step entirely
  + Falls back to the merge path automatically when no combined format is available

---

### 📦 Installation

Download the appropriate APK for your device:

* **Universal APK**: Works on all devices (recommended)
* **arm64-v8a**: For 64-bit ARM devices (most modern phones)
* **armeabi-v7a**: For 32-bit ARM devices
* **x86_64**: For 64-bit x86 devices
* **x86**: For 32-bit x86 devices

### ✨ Key Features (v2.3)

* ⚙️ **Aria2c Connection Control** - Tune parallel connections (2–32+) for maximum download speed
* 📊 **Average Speed & Download Time** - See real download metrics in the details dialog
* 🚀 **Smart Stream-Merge Routing** - Automatic best-format selection per platform, no redundant merges
* 🎨 **Clean Format Cards** - Human-readable resolution labels instead of raw format strings
* 💎 **Sponsor Dialog Controls** - Flexible Off/Weekly/Monthly schedule in Seal Plus Extras
* 🏎️ **Aria2c Speed Boost** - Up to 32x parallel connections for ultra-fast downloads
* 🔄 **Retry failed downloads** - One-click recovery for canceled/failed downloads
* ⏯️ **Pause/Resume downloads** with queue support
* 🌐 Download from 1000+ sites via yt-dlp

---

## [2.2.0] - 2026-02-27

### 🚀 Performance Optimization

* **Aria2c Speed Boost & Fixes**
  + Fixed an argument quoting issue that previously forced aria2c into a slow, single-connection fallback mode
  + Doubled parallel connection limits (from 8 to 16 streams) for a massive real-world download speed improvement
  + Cleaned up redundant summary interval arguments for better libaria2c.so compatibility

### 🛠️ Core Downloader Fixes

* **Accurate Resolution Selection**
  + Resolved a major bug where the app would ignore the user's chosen video resolution and fall back to default quality
  + Corrected internal format validation to prevent stale state captures during format list generation
  + Fixed audio codec checks to ensure the exact selected resolution is properly merged and passed to yt-dlp

### 🎨 UI & Notification Improvements

* **Cleaner Progress Tracking**
  + Stripped the unnecessary `[download]` prefix from yt-dlp progress text for a cleaner display in cards and active notifications
  + Fixed progress bar threshold logic so early download progress (0.1–0.9%) shows a real bar instead of an indeterminate spinner

---

### 📦 Installation

Download the appropriate APK for your device:

* **Universal APK**: Works on all devices (recommended)
* **arm64-v8a**: For 64-bit ARM devices (most modern phones)
* **armeabi-v7a**: For 32-bit ARM devices
* **x86_64**: For 64-bit x86 devices
* **x86**: For 32-bit x86 devices

### ✨ Key Features (v2.2)

* 🏎️ **Aria2c Speed Boost** - 16x parallel connections for ultra-fast downloads
* 🎯 **Precise Quality Selection** - Reliable resolution and format merging
* 🎨 **Enhanced Notifications** - Cleaner, accurate progress tracking right from the start
* 🔄 **Retry failed downloads** - One-click recovery for canceled/failed downloads
* 💎 **Sponsors feature** - API integration with dynamic display
* ⏯️ **Pause/Resume downloads** with queue support
* 🌐 Download from 1000+ sites via yt-dlp

---

## [2.1.0] - 2026-02-16

### 🔄 Download Management Enhancements

* **Retry Option for Failed/Canceled Downloads**
  * **Retry button** - Added retry functionality in canceled or failed state download cards
  * **One-click recovery** - Quickly restart failed downloads without re-entering URL
  * **Smart state management** - Maintains download preferences and settings
  * **Error recovery** - Automatically handles temporary failures

### 📊 Download Details & UI Improvements

* **Enhanced Details Dialog**
  * **Resolution section** - Added comprehensive resolution information in details dialog
  * **Direct full-length display** - Details dialog now opens directly at full length for better visibility
  * **Improved information layout** - Better organized video/audio resolution details
  * **Format specifications** - Clear display of codec, bitrate, and quality information

### ⚡ Performance Optimization

* **Download Speed Optimization**
  * **Higher download speeds** - Implemented advanced speed optimization algorithms
  * **Enhanced aria2c configuration** - Optimized multi-connection download parameters
  * **Network efficiency** - Better bandwidth utilization and connection management
  * **Reduced latency** - Faster initial connection and data transfer start

### 💎 Sponsors Feature

* **API Integration & Display**
  * **Sponsors API** - Integrated sponsor data fetching from API endpoint
  * **Dynamic sponsor dialog** - Beautiful sponsor display with profile information
  * **Real-time updates** - Sponsor list updates automatically from server
  * **Enhanced UI** - Premium gradient design for sponsor acknowledgment
  * **Support recognition** - Proper attribution and thanks to project supporters

### 🐛 Bug Fixes & Improvements

* Improved download state management for retry functionality
* Enhanced dialog opening animations for details view
* Better error handling in failed download scenarios
* Optimized memory usage during high-speed downloads
* Fixed UI responsiveness in details dialog
* Improved sponsor data caching and loading

---

## [2.0.0] - 2026-02-05

### 🚀 Major Release - Revolutionary Download Management

**Package Name Changed:** `com.maheshtechnicals.sealplus`

⚠️ **Important Note:** App package name has changed. Please uninstall the old app and install this new version. If using auto-update feature, download the new version from the app, install it, then remove the old app.

### ⏯️ Download Control & Management

* **Pause and Resume Functionality**
  * **Pause/Resume in three-dot menu** - Control downloads from the overflow menu
  * **Icon controls on download cards** - Quick pause/resume buttons directly on cards
  * **Queue support** - Manage multiple downloads with proper queuing
  * **Progress preservation** - Download progress saved when paused
  * **Resume from exact position** - Continue downloads from where you left off

* **Concurrent Downloads Control (1-5 simultaneous downloads)**
  * **Configurable download limits** - Control how many files download at a time
  * **Queue management** - Automatic queuing of additional downloads
  * **Settings location** - Available in Settings → Seal Plus Extras
  * **Performance optimization** - Better resource management with queue system

### 🌐 Advanced Proxy Settings (BETA)

* **Comprehensive Proxy System**
  * **Auto-fetch proxies** - Automatically fetch proxies by country selection
  * **Auto-test functionality** - Test proxies sequentially until finding a working one
  * **Free proxy support** - Access free proxies from multiple countries
  * **Custom proxy configuration** - Add your own HTTP/HTTPS/SOCKS proxies
  * **Beta features** - Advanced proxy management marked as experimental

### 📊 Download Details & Information

* **Comprehensive Details Dialog**
  * **File information** - Name, thumbnail, size, format
  * **Download metadata** - Path, download date, source URL
  * **Interactive elements** - Click to copy URLs, view full paths
  * **Visual improvements** - Better layout with gradient headers

* **Enhanced Download Status Messages**
  * **Clear status indicators** - "Fetching data", "Downloading video", "Downloading audio", "Merging"
  * **Real-time progress** - Live updates on download phases
  * **Better error messages** - More descriptive error information

### 💰 Developer Support Features

* **Payment Integration**
  * **UPI payment support** - Support developers through UPI donations
  * **Multiple payment options** - Various ways to contribute
  * **Support Developer page** - Dedicated page for developer support options

* **Enhanced Sponsors Page**
  * **Fully redesigned UI** - Modern, engaging layout
  * **Better organization** - Clear sections for different support methods
  * **Improved user engagement** - More interactive and informative

### 🔔 Notifications & Permissions

* **Smart Permission Management**
  * **Notification permissions** - Proper Android 13+ notification permission handling
  * **Battery optimization** - Smart prompts for battery optimization settings
  * **Permission dialogs** - Material Design 3 permission request dialogs
  * **Settings integration** - Direct access to system settings when needed

* **Release Notifications**
  * **Telegram integration** - Automatic notifications to Telegram for new releases
  * **Publishing workflow** - Streamlined release publishing to Telegram groups

### ⚙️ Configuration Updates

* **yt-dlp Settings**
  * **Stable build default** - Changed from nightly to stable build for better reliability
  * **Settings location** - Settings → General → yt-dlp settings
  * **Improved stability** - More reliable downloads with stable releases

### 🐛 Bug Fixes & Improvements

* Fixed download progress preservation when pausing/resuming
* Improved error message handling and display
* Enhanced download phase detection and status updates
* Better UI spacing and layout across download cards
* Fixed permission handling flows
* Improved proxy connection handling
* Better resource management with concurrent downloads

---

## [1.2.8] - 2026-02-02

### 🎥 Format Selection Screen Improvements

* **Enhanced Format Filtering**
  * **Valid URLs Only** - Now filters and shows only valid video and audio URLs
  * **Cleaner Interface** - Invalid or unavailable formats are automatically hidden
  * **Improved Reliability** - Better format validation before display

* **Maximum Quality Support**
  * **Highest Resolution Downloads** - Support for maximum resolution available
  * **No Quality Limits** - Download content at the best quality offered by the source
  * **Smart Quality Detection** - Automatically identifies highest available quality

* **Video & Audio (High) Merged**
  * **Best Quality Option** - New "video & audio (high)" merged format in video section
  * **Optimal Output** - Combines highest quality video with highest quality audio
  * **Seamless Merging** - Automatic stream combination for best results

* **Bug Fixes**
  * Fixed video info couldn't fetch error
  * Improved format extraction reliability
  * Better error handling for unavailable formats

### 📥 Recent Downloads Section Updates

* **UI/UX Improvements**
  * **Removed Delete Option** - Delete functionality moved to Downloads page for better organization
  * **Fixed UI Issues** - Resolved layout problems and visual inconsistencies
  * **Cleaner Design** - Streamlined interface for better user experience

* **Additional Improvements**
  * Enhanced performance and stability
  * Better download state management
  * Improved visual feedback

---

## [1.2.7] - 2026-01-24

### ✨ UI Redesign & UX Improvements

* **Fully Redesigned Home Page**
  * **Modern, clutter-free interface** with cleaner layout and improved visual hierarchy
  * **Enhanced navigation** for smoother access to core features
  * **Optimized performance** for faster loading and smoother scrolling
  * **Refined aesthetics** matching the premium Gradient Dark theme

* **Redesigned Navigation Drawer**
  * **Modern Gradient Header** with theme-aware colors (Purple/Blue for Dark, Soft for Light)
  * **App Branding** with prominent "Seal Plus" typography and version badge
  * **Improved Organization** with clear section dividers and better spacing
  * **Visual Enhancements** including new icon containers and hover effects

### 🚀 Video Quality & Formats

* **Enhanced Video/Audio Merging**
  * **Automatic merging** of best video and best audio streams in "Suggested" format
  * **Highest quality guarantee** - Now gets the absolute best resolution available by combining streams
  * **Seamless processing** - Merging happens automatically in the background

* **High Quality Download Options**
  * **"Suggested" section upgrade** - Now explicitly prioritized for highest resolution/bitrate
  * **Smart quality selection** - Automatically picks the top-tier quality available
  * **Better format detection** for complex media sources

### 🎯 Improvements

* **Homepage Delete Fixed**: Resolved issue where delete button in three-dot menu was unresponsive
* **Duplicate Cards Fixed**: Solved issue where downloads appeared twice in active/recent lists
* **Crash Fix**: Fixed NPE crash when deleting items from active list
* **Performance optimization** for list rendering and database operations

---

## [1.2.6] - 2026-01-14

### ✨ New Features

* **Enhanced Video Download Quality**
  * **Highest Resolution MP4 Selection** - Automatically select the best available MP4 format for video downloads
  * Smart format selection prioritizes quality while maintaining compatibility
  * Optimized for maximum video quality with MP4 container support

* **Advanced Download Configuration**
  * **External Downloader Arguments** - Added aria2c external downloader arguments support
  * Enables advanced aria2c configurations for multi-threaded downloads
  * Better control over download behavior and performance tuning

### 📦 Dependencies

* **Updated yt-dlp Engine**
  * Updated youtubedl-android library to 0.18.1
  * Includes yt-dlp 2025.12.08 with latest site support and bug fixes
  * Improved download reliability and compatibility across platforms
  * Enhanced format detection and extraction capabilities

### 🎯 Improvements

* Better video format selection algorithm for optimal quality
* Enhanced aria2c integration for faster multi-segment downloads
* Improved download stability with latest yt-dlp improvements

---

## [1.2.5] - 2026-01-09

### ✨ New Features

* **Professional Onboarding Screens**
  * **4 beautifully designed pages** - Welcome, Downloads, Customizable, and Security
  * **Smooth animations** - Spring bounce, fade transitions, and morphing page indicators
  * **Swipe navigation** - HorizontalPager with intuitive swipe gestures
  * **Skip/Back/Next controls** - Flexible navigation through onboarding flow
  * **Theme integration** - Matches Gradient Dark theme with floating gradient blobs
  * **Glow effects** - Beautiful icon animations with blur effects
  * **First-time detection** - Automatically shows on first launch, then skips
  * **Settings access** - "View Onboarding" option in About page for easy review
  * **Material Design 3** - Professional UI following latest design guidelines

* **Elegant Splash Screen**
  * **Animated logo** - Spring bounce animation with smooth scaling
  * **Gradient branding** - Pulsing glow effect with app theme colors
  * **Theme-aware** - Adapts to Gradient Dark mode and light themes
  * **Professional timing** - 2.4s optimal display duration
  * **Powered by Mahesh Technicals** - Custom branding with copyright notice

### 🐛 Bug Fixes

* **Network Download Fix**
  * Fixed "Any Network" option not allowing mobile data downloads
  * Downloads now work correctly on both WiFi and mobile data when "Any Network" is selected
  * Improved network availability detection in PreferenceUtil

### 🎨 UI/UX Improvements

* Enhanced first-time user experience with guided onboarding
* Smooth app launch with professional splash screen
* Better app branding and identity
* Improved visual feedback during app initialization

## [1.2.4] - 2026-01-08

### 🔒 New Feature: App Lock (Security & Privacy)

* **Complete App Lock System with Multi-Factor Authentication**
  * **4-digit PIN protection** - Fast and secure PIN authentication
  * **Biometric authentication** - Unlock with fingerprint or face recognition on supported devices
  * **Lock screen on access** - Automatically authenticate before accessing security settings when AppLock is enabled
  * **Old PIN verification** - Secure PIN change requires verification of current PIN
  * **Complete reset option** - Reset all AppLock settings and start fresh if needed
  
* **Smart Timeout Management**
  * **Immediately** - Always require authentication every time app is opened (NEW)
  * **Flexible timeouts** - Choose from 1, 2, 5, 10, 15, 30, or 60 minutes of inactivity
  * **Persistent timeout** - Timeout settings survive app restarts using MMKV storage
  * **Require auth on launch** - Option to always authenticate when opening app
  * **Background protection** - Auto-lock when app goes to background
  
* **Secure Implementation**
  * **SHA-256 PIN hashing** - Your PIN is never stored in plain text
  * **MMKV encrypted storage** - All authentication data securely stored locally
  * **Brute force protection** - Maximum 5 attempts with auto-dismiss
  * **No cloud sync** - All data stays on your device for maximum privacy
  
* **Beautiful Material Design 3 UI**
  * **Animated lock screen** - Smooth transitions with number pad
  * **PIN dots indicator** - Clear visual feedback (4 dots for 4-digit PIN)
  * **Error animations** - Shake animation on incorrect PIN
  * **Theme support** - Works with all themes including Gradient Dark
  * **Haptic feedback** - Touch feedback for better user experience
  
* **Comprehensive Settings**
  * Enable/disable App Lock easily
  * Toggle biometric authentication on/off
  * Change PIN anytime (with old PIN verification)
  * Configure authentication timeout (Immediately to 60 minutes)
  * Reset all AppLock settings and data
  * Access via: Settings → Seal Plus Extras → Security & Privacy → App Lock

### 🎨 UI/UX Improvements

* **Enhanced security settings page** with intuitive controls
* **Animated lock screen** with smooth number pad interactions
* **Clear visual feedback** for all authentication states
* **Confirmation dialogs** for critical security actions
* **Accessibility compliant** - Proper content descriptions and contrast ratios
* **Exit Confirmation Dialog** - Stylish and professional confirmation dialog when exiting from Download Queue page
  * Prevents accidental app closure
  * Material Design 3 styled dialog
  * Theme-aware colors matching Gradient Dark and other themes
  * Clear messaging about ongoing downloads continuing in background
  * Smooth animations and haptic feedback

## [1.2.3] - 2026-01-07

### 🌐 Network Type Restrictions

* **Smart Network Control**
  * **Download only on WiFi, Mobile Data, or Any network** - Full control over network usage
  * Network type selector in download settings
  * Automatic pause when network type changes
  * Resume downloads when preferred network becomes available
  * Battery-friendly and data-conscious downloading
  * Prevents unwanted mobile data usage for large files
  * Configure per-download or globally in settings

### 🔔 Smart Notifications

* **Customizable Notification System**
  * **Customizable notifications** with sound, vibration, and LED settings per task status
  * Different notification profiles for:
    - Download started
    - Download in progress
    - Download completed (success)
    - Download failed (error)
    - Download paused/queued
  * **Per-task status customization**: Choose notification sound, enable/disable vibration, set LED color
  * Rich notification controls: Priority levels, channel management
  * Battery-efficient notification updates
  * Persistent notifications for active downloads
  * Actionable notifications (Pause, Cancel, Retry)
  * Grouped notifications for multiple downloads
  * Silent mode support with visual-only indicators

### 🧹 Codebase Cleanup

* **Documentation Improvements**
  * Removed redundant GRADIENT_DARK documentation files (7 files)
  * Streamlined project structure for better maintainability
  * Consolidated theme documentation in main README

## [1.2.1] - 2026-01-06

### 🎨 Branding Updates

* **New App Logo**
  * **Updated app launcher icon** with new Seal Plus branding
  * New adaptive icons with foreground, background, and monochrome layers
  * Updated all density folders (mdpi, hdpi, xhdpi, xxhdpi, xxxhdpi)
  * Modern Material You themed icon support for Android 13+
  * Properly configured round launcher icons for all devices
  * Enhanced visual identity across all Android launchers

## [1.2.0] - 2026-01-05

### 🔄 Auto-Update System Overhaul

* **Repository Migration**
  * **Updated auto-update system** to point to new repository: `https://github.com/MaheshTechnicals/Sealplus`
  * Changed release URL from `JunkFood02/Seal Plus` to `MaheshTechnicals/Sealplus`
  * All version checks now fetch from `https://github.com/MaheshTechnicals/Sealplus/releases`
  * In-app update notifications correctly display new repository releases
  * APK download URLs properly match new release structure

* **Auto-Update Enabled by Default**
  * **Auto-update is now ON by default** for all new installations
  * Users can still manually disable in Settings → About → Auto update
  * Seamless in-app updates without manual APK downloads
  * Automatic version checking and changelog display

* **GitHub Actions Release Workflow Improvements**
  * **Fixed release publication status** - releases now properly marked as "published"
  * Added `make_latest: true` to ensure releases appear as latest on GitHub
  * Improved release notes with Gradient Dark theme mention
  * Auto-update feature now highlighted in release descriptions
  * Proper release tagging and asset upload synchronization

* **About Page Updates - Seal Plus Branding**
  * **Updated README link** to open `https://github.com/MaheshTechnicals/Sealplus/blob/main/README.md`
  * **Updated Latest release** to fetch from `https://github.com/MaheshTechnicals/Sealplus/releases`
  * **Changed Telegram channel** to `https://t.me/maheshtechnicals`
  * **Removed Matrix space** option from About screen
  * **Added YouTube channel** at `https://youtube.com/@maheshtechnicals` with custom icon
  * All community links now point to Mahesh Technicals channels
  * Maintained consistent spacing, icons, and text alignment

### 🎨 UI/UX Improvements

* **Navigation Drawer & Theming Consistency**
  * **Removed distracting footer** from navigation drawer (app name, version, route display)
  * **Enabled Gradient Dark mode by default** for all users (Settings → Look & Feel)
  * **Fixed Download Queue tab colors** to use gradient primary accent matching FAB
  * Tabs now use `primary` color for selected state (bold gradient accent) instead of subtle `primaryContainer`
  * Selected tab text uses `onPrimary` (high contrast white) for excellent readability
  * Unselected tabs use `surfaceContainerHigh` for better elevation and visual hierarchy
  * Achieved unified premium dark-gradient experience across all surfaces with proper contrast
  * Smooth color transitions with clear selected/unselected states

* **Comprehensive UI/UX Overhaul**
  * Fixed Download Queue page gradient dark theme integration
  * Improved tab visibility with better color contrast (primaryContainer vs fixed color roles)
  * Standardized card elevations using surfaceContainerHigh across all components
  * Normalized button styles: 48dp height, consistent padding (24dp horizontal, 12dp vertical)
  * Enhanced text hierarchy: upgraded to titleMedium for headings, bodyMedium for content
  * Standardized spacing: 16-20dp card padding, 24dp button padding
  * Improved corner radius consistency: 24dp (shapes.large) across all cards
  * Increased format selection card padding for better readability
  * Enhanced action sheet button styling with better spacing and typography

* **Format Selection Page - Major Improvements**
  * **Fixed critical text contrast bug**: Selected cards now use proper onPrimaryContainer/onSecondaryContainer colors instead of low-contrast accent colors
  * **Reordered sections** for better UX: Video → Audio → Video (no audio) instead of Audio → Video only → Video
  * **Enhanced section headers**: Upgraded to titleMedium (16sp), added subtle dividers (30% opacity) for clear visual grouping
  * **Improved card layout**: 18dp padding (up from 16dp), 2dp borders when selected (up from 1.5dp), 12dp grid spacing (up from 8dp)
  * **Better icon visibility**: All icons standardized to 18dp with 4dp spacing, animated colors for selected/unselected states
  * **Smooth animations**: 150ms color transitions (up from 100ms) for polished feel
  * **Applied gradient dark theme**: surfaceContainerHigh backgrounds, proper containerColor on Scaffold
  * **Reduced visual clutter**: 50% opacity borders when unselected, softer shadows, balanced accent usage

### 🐛 Bug Fixes

* **Build Configuration**
  * Fixed AndroidManifest.xml warning about extractNativeLibs attribute placement
  * Removed android:extractNativeLibs from manifest (now managed automatically by AGP via useLegacyPackaging)
  * Resolved AGP warning: "android:extractNativeLibs should not be specified in this source AndroidManifest.xml file"

### 🎨 Component Updates

* **AppEntry.kt**: Removed footer from NavigationDrawer (cleaner UI)
* **NavigationDrawer.kt**: Removed footer parameter and implementation
* **SelectionGroup.kt**: Updated to use primary/onPrimary colors for gradient accent tabs, removed LocalFixedColorRoles import
* **PreferenceUtil.kt**: Changed GRADIENT_DARK_MODE default from false to true
* **DownloadPageV2.kt**: Applied background color to Scaffold, improved tab padding
* **DownloadQueueItem.kt**: surfaceContainerHigh surface, titleMedium typography, 20dp padding, shapes.large
* **Buttons.kt**: 48dp defaultMinSize, standardized padding (24dp horizontal, 12dp vertical)
* **ModalBottomSheetM3.kt**: Added surfaceContainerHigh containerColor
* **VideoCardV2.kt**: surfaceContainerHigh in dark mode, titleMedium typography, shapes.large
* **FormatItem.kt**: Complete visual overhaul - proper selected/unselected colors, improved spacing, animated states
* **FormatPage.kt**: Reordered sections, improved headers with dividers, better grid spacing (12dp), gradient dark theme
* **ActionSheetItems.kt**: Improved button styling with shapes.large, 12dp text spacing, labelLarge typography

## [v1.1.0][1.1.0] - 2026-01-04

### ✨ New Features

* **Gradient Dark Theme - Premium UI Mode**
  * Added new "Gradient Dark" toggle in Look & Feel settings
  * Deep charcoal/obsidian backgrounds (#0A0A0F, #14141F) for perfect OLED viewing
  * Vibrant linear gradients (deep blues #5B47E5 → purples #8B5CF6)
  * Sophisticated glassmorphism effects with subtle borders and translucent surfaces
  * Premium card-based layouts with 20-24dp rounded corners
  * Smooth micro-animations (300ms fade-in, 150ms button press)
  * 5 new premium UI components:
    - PremiumGlassCard - Glassmorphism cards with animations
    - PremiumGradientButton - Gradient buttons with press effects
    - PremiumSectionHeader - Headers with gradient accents
    - PremiumInfoCard - Info cards with gradient borders
    - AnimatedCardContainer - Smooth entrance animations
  * Hardware-accelerated animations for smooth 60fps performance
  * WCAG AA compliant contrast ratios (4.5:1+)
  * Graceful fallback to Material 3 when disabled

### 📚 Documentation

* Added comprehensive Gradient Dark theme documentation:
  * Complete implementation guide (800+ lines)
  * Visual design reference with color swatches and gradients
  * Quick reference card with code snippets
  * 5 complete integration examples
  * API documentation for all components
  * 2,200+ lines of documentation across 6 files

### 🎨 Design System

* 21 new resource files (10 XML, 6 Kotlin, 5 documentation)
* 15+ carefully selected colors for dark aesthetic
* 4 gradient brushes (Primary, Secondary, Accent, Vibrant)
* Consistent spacing scale (4dp to 56dp)
* Professional animation timings

### Changed

* **Rebranded from "Seal" to "Seal Plus"**
  * Updated application name to "Seal Plus"
  * Changed application ID from `com.junkfood.seal` to `com.junkfood.sealplus`
  * Updated all README files and documentation
  * Debug variant now shows "Seal Plus Debug"
  * Preview variant now shows "Seal Plus Preview"

## [v2.1.1][2.1.1] - 2026-01-04

### 2026 Platform Updates

#### Updated

* **Platform & Build Tools**
  * Updated Android Gradle Plugin to 8.13.2 (latest stable, Dec 2025)
  * Updated Gradle to 8.13 (officially required for AGP 8.13)
  * Updated Kotlin to 2.0.21 (stable) with K2 compiler
  * Migrated from deprecated kotlinOptions to modern compilerOptions
  * Updated KSP to 2.0.21-1.0.28 for stable annotation processing
  * Updated to compileSdk/targetSdk 36 (required by latest AndroidX libraries)

* **Core Dependencies**
  * Updated Jetpack Compose BOM to 2025.01.00 (January 2025 stable release)
  * Updated AndroidX Core to 1.17.0 (Dec 2025)
  * Updated AndroidX AppCompat to 1.7.1 (Jun 2025)
  * Updated AndroidX Activity to 1.12.2 (Dec 2025)
  * Updated Lifecycle to 2.10.0 (Nov 2025)
  * Updated Navigation to 2.9.6 (Nov 2025)
  * Updated Room to 2.8.4 (Nov 2025)
  * Updated Graphics Shapes to 1.0.4 (Dec 2025)
  * Updated Kotlinx Coroutines to 1.10.1
  * Updated Kotlinx Serialization to 1.8.0
  * Updated Accompanist libraries to 0.36.0
  * Updated Coil to 2.7.0 with improved image loading
  * Updated OkHttp to 5.0.0-alpha.14

* **Testing & Quality**
  * Updated Espresso to 3.6.1
  * Updated AndroidX Test Ext to 1.2.1

* **CI/CD Infrastructure**
  * Updated GitHub Actions workflows to latest versions
  * Updated setup-java action to v4
  * Updated gradle/actions to v4
  * Updated android-actions/setup-android to v3.2.1
  * Updated actions/stale to v10 for issue management
  * Updated actions/checkout to v4 across all workflows

### Fixed

* Improved compatibility with Android 16 APIs
* Enhanced stability with latest Kotlin compiler
* Better memory management with updated coroutines

### Performance

* Faster build times with Gradle 8.12
* Improved runtime performance with Compose BOM 2026.01.00
* Optimized database operations with Room 2.7.0
* Enhanced network efficiency with OkHttp 5.0.0 stable

### Developer Experience

* Updated all development tools for 2026
* Improved CI/CD pipeline reliability
* Better code formatting with latest ktfmt
* Enhanced type safety with Kotlin 2.1.0

## [v2.0.0][2.0.0] - unreleased

### Notable changes from v1.13

- Concurrent downloading
- Download queue
- User interface overhaul
- Large screen support
- Resume failed/canceled download
- Backup & restore unfinished tasks in the download queue
- Select from formats/playlists in Quick Download
- Predictive back animation support for Android 14+
- Bump up minimum API level to 24 (Android 7.0)

## [v1.13.0][1.13.0] - 2024-08-18

### Fixed

- Fix the issue where exported command templates could not be imported in v1.12.x
- Fix an unexpected behavior where multiple formats would be selected

### Change

- Update `youtubedl-android` to v0.16.1
- Update translations

## [v1.12.1][1.12.1] - 2024-04-17

### Added

* Add auto update interval for yt-dlp
* Cookies page now shows the current count of cookies stored in the database

### Fixed

* Intercept non-HTTP(s) URLs opened in WebView
* Videos are remuxed to mkv even when download subtitle is disabled
* Use MD2 ModalBottomSheetLayout in devices on API < 30
* Block downloads when updating yt-dlp

### Known issues

* TextFields(IME) fallback to plain character mode when showing a ModalBottomSheet
* yt-dlp might be broken if you tried to download something while it was
  updating (`bad local file header`). To fix it, you just need to update yt-dlp again

## [v1.12.0][1.12.0] - 2024-04-05

### Added

* Search from download history
* Search from subtitles in format selection page
* Export download history to file/clipboard
* Import download history from file/clipboard
* Re-download unavailable videos
* Download auto-translated subtitles
* Remember subtitle selection for next downloads
* Remux videos into mkv container for better compatibility
* Configuration for not using the download type in the last download
* Improve UI/UX for download error handling
* Add splash screen
* Haptic feedback BZZZTT!!1!

### Changed

* Long pressing on an item in download history now selects it
* Use nightly builds for yt-dlp by default
* Migrate `Slider` & `ProgressIndicator` to the new visual styles in MD3
* Use default display name from system for locales
* Metadata of videos is also embedded in the files now
* A few UI changes that I forgot

### Fixed

* Fix a permission issue when using Seal in a different user profile or private space
* Fix an issue where the text cannot be copied in the menu of the download history
* Display approximate file size for formats when there's no exact value available
* Fix an issue causes app to crash when the selected template is not available
* Custom command now ignore empty URLs, which means you can insert URLs along with arguments in
  command templates
* Fix an issue where some formats may be unavailable when downloading playlists

### Known issues

* TextFields(IME) fallback to plain character mode when showing a ModalBottomSheet
* ModalBottomSheet handles insets incorrectly on devices below API 30

## [v1.11.3][1.11.3] - 2024-01-22

### Added

* Merge multiple audio streams into a single file
* Allow downloading with cellular network temporarily

### Fixed

* App creates duplicated command templates on initialization
* Cannot make video clip in FormatPage

## [v1.11.2][1.11.2] - 2024-01-06

### Added

* Keep subtitles files after embedding into videos
* Force all connections via ipv4
* Prefer vp9.2 if av1 hardware decoding unavailable
* Add system locale settings for Android 13+

### Fixed

* User agent gets enabled when refreshing cookies
* Restrict filenames not working in custom commands

### Changed

* Transition animation should look more smooth now

## [v1.11.1][1.11.1] - 2023-12-16

### Added

* Add `--restrict-filenames` option in yt-dlp
* Add playlist title as an option for subdirectory
* Add more thanks to sponsors

### Fixed

* Fix some minor UI bugs
* Fix an issue causing error when parsing video info

## [v1.11.0][1.11.0] - 2023-11-18

### Added

* Custom output template (`-o` option in yt-dlp)
* Export cookies to a text file
* Make embed metadata in audio files optional
* Add the ability to record download archive, and skip duplicate downloads
* Add cancel button to the download page
* Add input chips for sponsorblock categories
* Add subtitle selection dialog in format page, make auto-translated subtitles available in subtitle
  selection
* Add more thanks to sponsors

### Changed

* Move the directory for storing temporary files to external storage (`Seal/tmp`)
* Change the default output template to `%(title)s.%(ext)s`
* Temporary directory now are enabled by default for downloads in general mode
* Move actions in format page to dropdown menu
* Download subtitles are now available when downloading audio files
* `android:enableOnBackInvokedCallback` is changed to `false` due to compatibility issues

### Fixed

* Fix an issue causes sharing videos to fail on certain devices
* Fix an issue causes uploader marked as null, make uploader_id as a fallback to uploader
* Fix an issue when a user performs multiple clicks causing duplicate navigating behaviors

### Removed

* Custom prefix for output template has been removed, please migrate to custom output template

## [v1.10.0][1.10.0] - 2023-08-30

### Added

**Subtitles**

* Convert subtitles to another format
* Select subtitle language in format selection

**Format selection**

* Display icons(video/audio) on `FormatItem`s
* Split video by chapters
* Select subtitle to download by language names/codes

**Custom commands**

* Create custom command tasks in the Running Tasks page
* Configure download directory separately for custom command tasks
* Select multiple command templates to export & remove

**Cookies**

* Add `CookiesQuickSettingsDialog` for refreshing & configuring cookies in configuration menu
* Add user agent header when downloading with cookies enabled

**Other New Features & UI Improvements**

* Show `PlainToolTip` when long-press on `PlaylistItem`
* Add monochrome theme
* Add proxy configuration for network connections
* Add translations in Swedish and Portuguese

### Fixed

* App crashes when being opened in the system share sheet
* Video not shown in YouTube playlist results
* Cookies cannot be disabled after clearing cookies
* Hide video only formats when save as audio enabled
* Parsing error with decimal value in width/height
* Audio codec preference not works as expected
* Could not fetch video info when `originalUrl` is null

### Changed

**Notable Changes**

* Upgrade target API level to 34 (Android 14)
* Preferred video format changed to two options: Legacy and Quality
* UI improvements to the configuration dialog

**Other Changes**

* Update `ColorScheme`s and components to reflect the new MD3 color roles
* Update youtubedl-android version, added pycryptodomex to the library
* Move Video formats to the bottom of the `FormatPage`
* Notifications now are enabled by default
* Minor UI improvements & changes

## [v1.9.2][1.9.2] - 2023-04-27

### Fixed

* Fix a bug causing Incognito mode not working in v1.9.1
* Fix misplaced quality tags in `AudioQuickSettingsDialog`
* Fix mismatched formats when using Save as audio & Download playlist

## [v1.9.1][1.9.1] - 2023-04-11

### Added

* Add Sponsor page: You can now support this app by sponsoring on GitHub!

### Fixed

* Fix a bug causing warnings not shown in logs of completed custom command tasks
* Fix a bug causing videos not scanned into media library when private mode is enabled

### Changed

* Move the directory for temporary files to `cacheDir`

## [v1.9.0][1.9.0] - 2023-03-12

### Added

* Add Preview channel for auto-updating
* Add an option to update to Nightly builds of yt-dlp
* Add a dialog for F-Droid builds in auto-update settings
* Add a switch for auto-updating yt-dlp
* Add the ability to share files in `VideoDetailDrawer`
* Add a badge to the icon to indicate the count of running processes
* Add a switch for disabling the temporary directory
* Add format & quality preference for audio
* Add custom format sorter
* Add the ability to clip video and audio in `FormatSelectionPage` (experimental)
* Add the ability to edit video titles in `FormatSelectionPage` before downloading
* Add the ability to share the thumbnail url in `FormatSelectionPage`
* Implement a new method to extract cookies from the `WebView` database

### Changed

- Change the operation of open link to long pressing the link button in `VideoDetailDrawer`
- Change the thread number range of multi-threaded download to 1-24
- Change the status bar icon to filled icon
- Change the quick settings for media format in the configuration dialog

### Fixed

- Fix a bug causing high-quality audio not downloaded with YT Premium cookies & YT Music URLs
- UI bug in `ShortcutChip` with long template
- Fix a bug causing empty subtitle language breaks downloads
- Fix an issue causing specific languages not visible in system settings on Android 13+
- Fix a UI bug in the format selection page
- Fix a bug causing app to crash when toasting in Android 5.0
- Fix a UI bug causing LTR texts to display incorrectly in RTL locale environment
- Add legacy app icon for API 21~25

### Known issues

- Cookies may not work as expected in some devices, please try to re-generate cookies after this
  occurs. File an issue on GitHub with your device info when experience errors.

## [v1.8.2][1.8.2] - 2023-02-10

### Fixed

- Trimmed ASCII characters filename
- Unexpected error when downloading multiple video to SD card with quick download
- Error when cropping vertical thumbnails as artwork
- ID conflicts when importing custom templates

### Changed

- Add `horizontalScroll` to `LogPage`
- Revert the URL intent filters

## [v1.8.1][1.8.1] - 2023-02-01

### Fixed

- App crashes when downloading in private mode
- Unexpected ImeActions in TextFields
- Disable SD card download when the directory is not set
- Localized strings for file size texts

## [v1.8.0][1.8.0] - 2023-01-29

### Added

- Download to SD card
- Quick download in parallel
- Task dashboard & log page for custom commands
- Custom shortcuts for command templates
- Subtitle preferences
- Apply `--embed-chapters` for video downloads by default
- New color schemes for UI theming

### Changed

- New transition animation between destinations
- Change `minSdkVersion` to 21 (Android 5.0)
- Accessibility improvements to components
- Revert playlist items limit in v1.7.3
- Scan the download directory to the system media library after running commands
- Change the LongClick operations of `FormatItem` to share the stream URLs

## [v1.7.3][1.7.3] - 2023-01-10

### Fixed

- `Webview` captures Cookies from wrong domains
- Notifications of custom commands remain unfinished status
- App crashes when fails to parse video info for format selection
- App crashes when parsing channel info for playlist download

### Added

- Tips about streams merging in `FormatSelectionPage`

### Changed

- Playlist results are limited to 200 videos

[1.7.3]: https://github.com/JunkFood02/Seal/releases/tag/v1.7.3

[1.8.0]: https://github.com/JunkFood02/Seal/releases/tag/v1.8.0

[1.8.1]: https://github.com/JunkFood02/Seal/releases/tag/v1.8.1

[1.8.2]: https://github.com/JunkFood02/Seal/releases/tag/v1.8.2

[1.9.0]: https://github.com/JunkFood02/Seal/releases/tag/v1.9.0

[1.9.1]: https://github.com/JunkFood02/Seal/releases/tag/v1.9.1

[1.9.2]: https://github.com/JunkFood02/Seal/releases/tag/v1.9.2

[1.10.0]: https://github.com/JunkFood02/Seal/releases/tag/v1.10.0

[1.11.0]: https://github.com/JunkFood02/Seal/releases/tag/v1.11.0

[1.11.1]: https://github.com/JunkFood02/Seal/releases/tag/v1.11.1

[1.11.2]: https://github.com/JunkFood02/Seal/releases/tag/v1.11.2

[1.11.3]: https://github.com/JunkFood02/Seal/releases/tag/v1.11.3

[1.12.0]: https://github.com/JunkFood02/Seal/releases/tag/v1.12.0

[1.12.1]: https://github.com/JunkFood02/Seal/releases/tag/v1.12.1

[1.13.0]: https://github.com/JunkFood02/Seal/releases/tag/v1.13.0
