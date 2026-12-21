# THE FINALS rank tracker for Android 
I created an Android app to keep track of your ranked stats all along the seasons in THE FINALS. That's my first app so it's far from being perfect but it works. Also I don't pretend to be a developer, actual dev would cry over my code, I used AI to create it because I barely know anything in coding, hope you will understand and not hate on me. I used the following AI : Gemini, Chatgpt, Claude, Kimi K3, Z AI, Google AI studio and Google antigravity.

All your data stays locally on your phone, no account needed, no ads, and no tracking. An internet connection is only needed for the Top 10,000 auto-import, the news feed and the update checker. This is an unofficial tool and is not affiliated with or endorsed by Embark Studios in any way. 

**Contents:** [Features](#features) · [How to install](#how-to-install) · [How to use](#how-to-use) · [FAQ](#faq) · [Screenshots](#screenshots)

# Features
- **Bilingual** (French / English), follows your phone language by default
- **Rank Tracking** — Log your Rank Score manually after every match or let the app do it automatically.
- **Top 10,000 Auto-Import** — Automatically fetch and sync your match history and stats directly from the Top 10,000 leaderboard (powered by davg25.com).
- **Interactive Charts** — Visualize your progression with an interactive, zoomable chart. Choose your favorite style: Candlestick, Straight Line, or Curved Line. Rank thresholds are on the axis, and the Top 250, 100, 50, 10 and #1 scores when you're up there.
- **Rank Materials** — Your rank name, score and progress bars are carved in your rank's own material: bronze, silver, gold, platinum, diamond and ruby.
- **Ruby Top 500** — In Ruby, one big bar shows where you stand from #500 to #1, with your place and the RS left to reach #1.
- **Rank Score Prediction** — See where your next 20 matches could take you, estimated from your own results and from how RS gains shrink as you climb.
- **Detailed Statistics** — Average gain/loss, win rate, best/worst streaks, peak, lowest ranks and much more.
- **Match Notes** — Tag matches with contextual notes (SoloQ, DuoQ, good/bad teammates, etc.) and analyze your average performance per tag.
- **Goal Setter** — Define a target rank and get an estimate of how many matches and days remain, plus your chances of reaching it before the season ends. Ruby players aim for a place instead (Top 250, 100, 50, 10 or #1), and the estimate accounts for how fast that place climbs every day.
- **Season Comparison** — Compare your performance across different seasons side-by-side.
- **Performance by Time & Heatmap** — Discover whether you play better at night, in the morning, or on specific days of the week, complete with an interactive activity heatmap.
- **Anti-Tilt Warning** — A friendly reminder to take a break when a losing streak is detected.
- **Import / Export** — Backup and restore your database via JSON file.
- **Game Session Recap** — See how your last session went (RS won or lost, wins/losses) and get an optional notification when you stop playing.
- **End of Season Reminder** — Optional notification 14, 7, 3 and 1 day(s) before the season ends, with the RS left to reach your goal.
- **Weekly Auto Backup** — Pick a folder (Google Drive, Downloads…) and the app saves your data there every week, keeping the 4 latest backups.
- **News & Patch Notes** — A summary of the latest update right on the dashboard, and a News screen with every section, image, GIF and clip of the official patch notes, plus older articles. Media is kept on your phone, so it only downloads once.
- **Works with every navigation mode** — Gestures or the classic 3 buttons.
- **In-App Update Checker** — Get notified when a new version is released on GitHub.

# HOW TO INSTALL
You need an Android phone running **Android 7.0 or newer**. The app is not on the Play Store, so you install it from the APK file:

1. On your phone, open the [**latest release**](https://github.com/Delta300IQ/THE_FINALS_RANK_TRACKER_ANDROID/releases/latest).
2. Under **Assets**, tap the file named `THE_FINALS_STATS_x.x.x.apk` to download it.
3. Open the downloaded file (from the download notification or your **Files / Downloads** app).
4. Android asks you to allow installing apps from this source (your browser or Files app): tap **Settings**, turn on **Allow from this source**, then go back.
5. Tap **Install**. If Google Play Protect warns you that the app is unknown, tap **More details → Install anyway**. That warning shows for any app that doesn't come from the Play Store.
6. Open **THE FINALS STATS** and you're good to go!

**Updating:** when a new version is out, the app tells you on startup (or use **Settings → Check for updates**). Download the new APK and install it over the old one the same way: **your data is kept**.

> ⚠️ **Don't uninstall the app to update it**: uninstalling deletes all your data. If you ever need to, export your data first (see [Back up your data](#back-up-your-data)).

If you encounter any issues reach out on discord: delta8771.

# HOW TO USE
The app has 3 tabs at the bottom, **Home**, **Statistics** and **History**, plus the yellow **Match** button to add a match. The arrows at the top switch between seasons (with the days left in the current one), and the gear icon opens the settings.

### First launch
You have two ways to start:
- **You're in the Top 10,000:** tap **Import from Top 10,000** and enter your Embark name (e.g. `Balise#2431`) or paste your link from the leaderboard. The app fetches every season it finds.
- **Otherwise:** tap the yellow **Match** button, type your current Rank Score (the number shown in-game in the ranked menu) and tap **Start**.

### After each match
Tap the yellow **Match** button, then either:
- tap **Sync** to grab your new score from the Top 10,000 leaderboard automatically, or
- type your new Rank Score and tap **Save**.

Before saving you can pick **tags** (SoloQ, DuoQ, bad teammates…) to describe the match. Tap **+** in the tag list to create your own tags, and long-press a custom tag to delete it. The app warns you if the score changed by more than 3,500 RS, in case of a typo.

> 💡 Top 10k players: turn on **Settings → Sync on startup** and your score is updated every time you open the app.

### Home
- **Your rank** with your RS, progress to the next rank, win rate, streak and match count. In Ruby, the bar goes from #500 to #1.
- **Session card**: how many RS you won or lost during your current or last gaming session.
- **Rank goal**: pick a target rank and the app estimates how many matches (and days, at your usual pace) you need to reach it and your chances of getting there before the season ends. In Ruby, pick a place: Top 250, 100, 50, 10 or #1. Those scores rise every day, and the estimate takes it into account.
- **News**: the latest patch notes. Tap the card to open the News screen with every section, image and clip, and older articles at the bottom.

### Statistics
- **Chart** of your progression: switch between **7 days**, **30 days** and the whole **Season**, zoom in or out with the **−** and **+** buttons, swipe it sideways and tap a point to see that match.
- **Prediction** (Season view, from 10 matches): the gold area shows where your RS should land over the next 20 matches, about 8 times out of 10, and the dashed line is the most likely path. Your latest matches count the most. Tap the area for the numbers, or turn it off with the switch under the chart. It's an estimate, not a promise!
- **Detailed stats**: average gain/loss, biggest gain/loss, best and worst streaks, best and lowest rank.
- **Compare**: pick one or more previous seasons to see them on the same chart (one color per season) and in a table: last RS, season progress, best and lowest rank, win rate, averages, streaks.
- **Average by tag**: see which situations make you win or lose RS. The pencil icon lets you hide the tags you don't care about.
- **Performance by time slot**: your results by day of the week and time of day.
- **Activity heatmap**: one square per day, green when you won RS, red when you lost. Swipe to see older months and tap a day to see its details.

### History
Every match is listed here, grouped by day. Use **Sort and filter** to sort them or filter them **by date** or **by tag**, and tap a match to see its details, **edit** it or **delete** it.

### Back up your data
Your data only exists on your phone, so keep a backup:
- **Settings → Data → Export my data** saves everything as a `.json` file. **Import a file** restores it, for example on a new phone.
- **Settings → Data → Weekly backup**: choose a folder once (a Google Drive folder is the safest) and the app saves a backup there every week. Only the 4 latest are kept, so it never fills your storage.

### Settings
- **Profile**: your Embark name, used for the Top 10k sync, and **Sync on startup**.
- **Display**: language (French or English, follows your phone by default), chart style (Candlestick, Straight line, Curved line) and splash screen.
- **Notifications**: session recap (1 h after your last match) and end of season reminders. Android asks for permission the first time you turn one on.

# FAQ
**Is it safe?** The app has no account, no ads and no tracking, and your stats never leave your phone. The code is public on this repository, so anyone can check it.

**I'm not in the Top 10,000, can I use it?** Of course. Just enter your Rank Score by hand after each match; everything else works the same.

**Does it update by itself?** No, Android doesn't let apps installed outside the Play Store do that. The app tells you when a new version is out and you install it in a few taps (see [How to install](#how-to-install)).

**I changed phone, how do I get my stats back?** Export your data on the old phone, install the app on the new one, then use **Import**.

Keep in mind that this is a personal project, but feedback and suggestions are always welcome! Feel free to open an issue or reach out.
Made with ❤️ by Delta300IQ, see you in the arena !

Discord: delta8771

# Screenshots
<p>
<img src="screenshots/1_dashboard.webp" width="270" alt="Home" />
<img src="screenshots/2_statistics.webp" width="270" alt="Statistics" />
<img src="screenshots/3_statistics_details.webp" width="270" alt="Detailed statistics" />
</p>
<p>
<img src="screenshots/4_history.webp" width="270" alt="Match history" />
<img src="screenshots/5_add_match.webp" width="270" alt="Add a match" />
<img src="screenshots/6_settings.webp" width="270" alt="Settings" />
</p>
<p>
<img src="screenshots/7_news_card.webp" width="270" alt="Pick a goal" />
<img src="screenshots/8_news.webp" width="270" alt="News screen" />
</p>
