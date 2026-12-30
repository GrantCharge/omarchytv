# OmarchyTV

**OmarchyTV is an Omarchy-style home screen (launcher) for your TV.** It has Hyprland-style tiled panels, Omarchy themes and wallpapers, widgets, media apps and screensavers, all usable with a remote control. It works on its own or linked to an [Omarchy](https://omarchy.org) PC or a Mac.

It runs on Android TV and Google TV (Android 7+).

> [!NOTE]
> **This is a personal fork** of [piermark/omarchytv](https://github.com/piermark/omarchytv), synced with upstream **2.27.0**. It keeps the Android TV / Google TV launcher and the Omarchy PC plugin, and drops the webOS, Tizen, VIDAA, mobile companion and Home watcher code. On top of upstream, the fork adds:
>
> - **Plane radar** (Android TV): a full-screen live map of the planes around the TV, a radar box at the top left of Home (`homeWidgets.radar`), and a radar screensaver (Settings > Screensaver > Logo > Plane radar). Ranges from 25 to 500 nm, flight cards with flight number, type, route bar, arrival time and altitudes, and aircraft photos from [Planespotters.net](https://www.planespotters.net).
> - **OpenSky** as a second plane feed, with sign-in from the launcher (one read a minute).
> - **Pulse screensaver tweaks**: the planes panel full time at 200 nm (nearest five), no earthquakes panel, racing at the bottom of the right column, the Omarchy releases panel off by default.
> - **Home widgets**: a racing widget (the 2027 F1 with pre-season testing, MotoGP, NASCAR Cup, WEC, IMSA, Supercars and IndyCar weekends in one time zone) and a weather card with a sunrise/sunset arc and the moon phase at night.
> - **AirPods**: one-press AirPods Pro connect on the home bar, with the AirPods' real name as the label.
> - **Cloud dev build**: the [Dev APK](.github/workflows/dev-apk.yml) workflow builds the dev copy (`com.omarchytv.home.dev`) on GitHub Actions, signed with a fixed debug key, so it installs over itself without an uninstall. Run it from the Actions tab, download the `omarchytv-dev-apk` artifact, and install it with `adb install -r`.

OmarchyTV is an **unofficial community project built on Omarchy** by David Heinemeier Hansson ([@dhh](https://x.com/dhh)). It is not affiliated with or endorsed by Omarchy.

<img src="docs/screenshots/readme-home-sony.jpg" alt="OmarchyTV Home on a Sony BRAVIA with the Norrsken theme" width="100%">

*Home on a Sony BRAVIA, with the Norrsken theme by Erik Johansson. [Watch a demo video](docs/media/omarchytv-2.21.mp4) · [More screenshots and videos](#screenshots-and-videos).*

> [!WARNING]
> **Beta software.** Tested on Sony BRAVIA (Android 9), Google TV Streamer (Android 14), Sharp AQUOS, Noblex/Hisense (Android 11) and the Android TV emulator. Some features may be missing on some TVs. It never roots or uninstalls anything, and you can always switch back to your stock home screen (see [INSTALL](launcher/docs/INSTALL.md)).

Current upstream release (merged into this fork): **[2.27.0](https://github.com/piermark/omarchytv/releases/tag/v2.27.0)** · [Changelog](CHANGELOG.md) · [GitHub](https://github.com/piermark/omarchytv) · [GitLab mirror](https://gitlab.com/piermark/omarchytv) · [MIT license](LICENSE)

Created by **[Marco Porro](https://www.marcoporro.it)** ([x.com/MarcoPorro](https://x.com/MarcoPorro) · [www.marcoporro.it](https://www.marcoporro.it))

**Contents:** [Install](#quick-install) · [Features](#features) · [Platform support](#platform-support) · [Configuration](#configuration) · [Tested TVs](#tested-tvs) · [Screenshots and videos](#screenshots-and-videos) · [Contributing](#contributing) · [Credits](#credits-and-third-party-software) · [License](#license)

## Quick install

Every release, with its files and SHA-256 checksums, is on [GitHub Releases](https://github.com/piermark/omarchytv/releases) and [GitLab Releases](https://gitlab.com/piermark/omarchytv/-/releases).

| Your device | Download | How to install |
|---|---|---|
| Android TV / Google TV (Android 7+) | [APK](https://github.com/piermark/omarchytv/releases/download/v2.27.0/omarchytv-release-2.27.0.apk) | [With ADB](#android-tv-and-google-tv) · [full guide](launcher/docs/INSTALL.md) |
| Amazon Fire TV (Fire OS, experimental) | [APK](https://github.com/piermark/omarchytv/releases/download/v2.27.0/omarchytv-release-2.27.0.apk) | [Fire TV notes](docs/INSTALL-TIPS.md#fire-tv) |
| Omarchy Linux / macOS (optional PC plugin) | [PC plugin](https://github.com/piermark/omarchytv/releases/download/v2.27.0/omarchy-tv-pc-plugin-2.27.0.tar.gz) | [Install the PC plugin](#pc-and-macos-plugin) |

TV-specific notes: [docs/INSTALL-TIPS.md](docs/INSTALL-TIPS.md).

> **Want a hand?** I made [OmarchyTV Installer](https://x.ai/bot/kkVjmjPKhIb2atxHQPsfp), a Grok Bot that walks you through the install step by step on Android TV / Google TV. It uses only the official releases from this repo, checks the SHA-256 with you, and follows the guides below. It never asks for passwords and has no access to my accounts or keys.

### Android TV and Google TV

1. On your TV, enable Developer Options: **Settings → Device Preferences → About → press Build 7 times**, then enable **USB debugging / Network debugging** in **Developer options** and note the TV's IP address.
2. Connect and install the signed release APK:

   ```bash
   adb connect <tv-ip>:5555
   sha256sum omarchytv-release-2.27.0.apk
   # Expected SHA-256: 8bac79f4f8752cf2313f4c50d4691f230bfbab895745b1668445018da17800c6
   apksigner verify --print-certs omarchytv-release-2.27.0.apk
   # Expected Signer #1 SHA-256: 90aa68d9f45e623eadfd349ab1eb66042356f95ff6347a4568c3f3a78f8ea33d
   adb install -r omarchytv-release-2.27.0.apk
   ```

3. **Set OmarchyTV as the default Home screen (optional, Android 9+):**

   ```bash
   adb shell cmd package set-home-activity --user 0 com.omarchytv.home/.MainActivity
   ```

4. **Set OmarchyTV as the system screensaver (optional):**

   ```bash
   adb shell settings put secure screensaver_components com.omarchytv.home/.OmarchyDream
   adb shell settings put secure screensaver_enabled 1
   ```

Updates are signed with the same certificate, so `adb install -r` keeps your settings. Older TVs and Google TV devices that stay on the stock Home screen can use **Home button opens OmarchyTV**; see the [install guide](launcher/docs/INSTALL.md), which also covers rolling back and restoring the stock Home screen.

### PC and macOS plugin

On Omarchy the bar widget is the easiest way: install it from **[piermark/omarchytv-plugin](https://github.com/piermark/omarchytv-plugin)** ([GitLab](https://gitlab.com/piermark/omarchytv-plugin)).

```bash
omarchy plugin add https://github.com/piermark/omarchytv-plugin.git
omarchy plugin enable com.omarchytv.link
```

<details>
<summary>Manual install of the PC plugin and MCP server</summary>

```bash
tar -xzf omarchy-tv-pc-plugin-2.27.0.tar.gz
cd pc-plugin
mkdir -p ~/.local/share ~/.local/bin
cp -r omarchy-link ~/.local/share/omarchy-link
cp -r omarchy-tv   ~/.local/share/omarchy-tv
ln -sf ~/.local/share/omarchy-link/bin/omarchy-link ~/.local/bin/omarchy-link
ln -sf ~/.local/share/omarchy-tv/bin/omarchy-tv     ~/.local/bin/omarchy-tv

# Pair with your TV (open Logo menu or Workspace 4 on TV → Connect Omarchy Linux):
omarchy-link pair <tv-ip> --code 123456
omarchy-tv

# Start the MCP server for Grok Bot / Claude Desktop / Cursor / Hermes:
omarchy-tv mcp --stdio                 # stdio MCP mode (JSON-RPC 2.0, protocolVersion 2024-11-05)
omarchy-tv mcp --http --port 8990      # HTTP MCP mode (127.0.0.1:8990, token in ~/.config/omarchy-tv/mcp-token)
```

Install, pairing, the 11 tabs, troubleshooting and uninstall are in the [widget guide](pc-plugin/omarchy-link/docs/GUIDE.md). Full documentation: [pc-plugin/README.md](pc-plugin/README.md) and [pc-plugin/omarchy-tv/README.md](pc-plugin/omarchy-tv/README.md).

</details>

### Downloads and checksums

The same files are on the [GitLab release](https://gitlab.com/piermark/omarchytv/-/releases/v2.27.0) and the [GitHub release](https://github.com/piermark/omarchytv/releases/tag/v2.27.0). To verify a download, get [SHA256SUMS](https://github.com/piermark/omarchytv/releases/download/v2.27.0/SHA256SUMS) into the same folder and run `sha256sum -c SHA256SUMS --ignore-missing`.

<details>
<summary>All 2.27.0 files and SHA-256 checksums</summary>

| File | Platform | SHA-256 |
|---|---|---|
| [`omarchytv-release-2.27.0.apk`](https://github.com/piermark/omarchytv/releases/download/v2.27.0/omarchytv-release-2.27.0.apk) | Android TV / Google TV / Fire OS (experimental) | `8bac79f4f8752cf2313f4c50d4691f230bfbab895745b1668445018da17800c6` |
| [`omarchy-tv-pc-plugin-2.27.0.tar.gz`](https://github.com/piermark/omarchytv/releases/download/v2.27.0/omarchy-tv-pc-plugin-2.27.0.tar.gz) | PC plugin: omarchy-tv + omarchy-link | `606b6e199c8b18824d4429a8d8f8f51888590d26ba1da80fb282f9a8772aa41e` |
| [`omarchy-tv-2.27.0.tar.gz`](https://github.com/piermark/omarchytv/releases/download/v2.27.0/omarchy-tv-2.27.0.tar.gz) | PC: omarchy-tv only | `d86f4efb1311fa27a0452ae0709878bc9481ca814e434a5b7a7b9263ff55d22f` |
| [`omarchy-link-2.27.0.tar.gz`](https://github.com/piermark/omarchytv/releases/download/v2.27.0/omarchy-link-2.27.0.tar.gz) | PC: omarchy-link only | `b1d3d1d9d7a458eaafbe94899bad4955fd998d485ba3fb0cc4e08c4137d38ec1` |

Cinemarchy, bundled with the launcher, is **0.1.0-alpha**. Older releases and their checksums remain on the Releases pages.

</details>

Full step-by-step guide: [launcher/docs/INSTALL.md](launcher/docs/INSTALL.md) · Safe debloat: [docs/DEBLOAT.md](docs/DEBLOAT.md) · AI-assisted setup: [docs/AI-ASSISTED-SETUP.md](docs/AI-ASSISTED-SETUP.md).

## Features

In the tables below:

- **Android**: Android TV, Google TV and Fire OS. This fork ships only the Android launcher and the PC plugin.

Many optional features are off by default. Turn them on in the TV's settings or in the [configuration](#configuration).

**Feature areas:** [Home](#home-and-launcher) · [Themes](#themes-and-wallpapers) · [Widgets](#widgets-and-widget-packs) · [Screensaver](#screensavers) · [Pulse](#omarchy-pulse) · [Slideshow](#photo-and-video-slideshow) · [Media](#media-radio-and-games) · [PC integration](#omarchy-link-pc-and-mac-integration) · [AI](#grok-bot-and-ai-agents) · [Home Assistant](#home-assistant-and-lights) · [Plugins](#plugins) · [Profiles](#guest-kids-and-kiosk-mode) · [Languages](#languages) · [Offline](#offline-mode-and-privacy) · [Remote access](#remote-access) · [Performance and recovery](#performance-updates-and-recovery)

### Home and launcher

<table>
  <tr>
    <td width="50%" align="center" valign="top"><img src="docs/screenshots/readme-live-tv.jpg" alt="TV and streaming workspace" width="100%"><br><sub>TV and streaming workspace</sub></td>
    <td width="50%" align="center" valign="top"><img src="docs/media/android-home.jpg" alt="Android TV Home" width="100%"><br><sub>Android TV Home</sub></td>
  </tr>
</table>

| Feature | Platforms |
|---|---|
| Omarchy desktop look: tiled panels, a Waybar-style top bar with the Omarchy logo, and a terminal-style greeting | Android |
| Five workspaces: **1** Home, **2** TV and inputs, **3** All apps, **4** PC link and AI, **5** System and settings | Android |
| Walker-style fuzzy search for apps, themes, settings and AI commands | Android |
| Launch installed apps; pin, reorder and hide app tiles; restore hidden tiles from the settings | Android |
| TV and HDMI inputs, including a choice of input for the TV tile | Android |
| Live TV support for Sony BRAVIA, Sharp AQUOS, Google TV, AOSP TV, DTVKit, TCL, Hisense, Philips and standard Android TV Input Framework channels | Android |
| Arrange Home panels | Android |
| Hide the Home app bar or the Grok Bot tile | Android |
| App size presets (4–7 tiles per row) and custom 16:9 app banners pushed with `omarchy-tv icons push` | Android |
| Omarchy-style boot screen with optional sound; any key skips it | Android |
| Optional fast boot animation (under 2 seconds) | Android |
| Retro CRT effect, night dimming between 22:00 and 07:00 | Android |
| OLED care: periodic pixel shift and an earlier screensaver | Android |
| QR codes for phone pairing, theme sharing, guest Wi-Fi and GitHub issues | Android |
| Remappable remote buttons | Android ([remote buttons](launcher/REMOTES.md)) |

Android controls: press **1–5** or use the top bar to switch workspaces. The logo at the top left, or **MENU**, opens the main menu. Long-press **OK** on Home, or press **Search**, to open search. Long-press **OK** or press **MENU** on an app tile to move, pin or hide it.

### Themes and wallpapers

<table>
  <tr>
    <td width="50%" align="center" valign="top"><img src="docs/screenshots/readme-themes.jpg" alt="Choosing a theme" width="100%"><br><sub>Choosing a theme</sub></td>
    <td width="50%" align="center" valign="top"><a href="docs/media/omarchytv-2.21.mp4"><img src="docs/media/omarchytv-2.21.png" alt="OmarchyTV in 68 seconds" width="100%"></a><br><sub>OmarchyTV in 68 seconds</sub></td>
  </tr>
</table>

| Feature | Platforms |
|---|---|
| 33 bundled MIT themes, switched instantly; Tokyo Night is the default theme | Android |
| Bundled wallpapers with next-wallpaper cycling | Android |
| Custom image wallpapers and a procedural aurora fallback | Android |
| Animated intros (Last Horizon "Eyes Wide", Cumulus) and optional moving theme wallpapers, including 11 Omarchy theme loops | Android |
| Jade Horse "Carved Jade Horse" animated intro | Android |
| Random theme and random wallpaper rotation. Picking a theme or wallpaper by hand stops the rotation and keeps your choice | Android |
| OmaFire campfire wallpapers, with optional fire and night sounds | Android |
| Fractal wallpapers: still fractals on Home, live fractals in Radiomarchy and as a screensaver | Android |
| Theme sync with your PC, in both directions (TV to PC is opt-in) | Android |
| Custom theme packs pushed from the PC (up to 50 MB on the TV) | Android |
| Blurred wallpaper behind tiled panels | Android |
| AI-generated themes from a description or a photo, with undo | Android |

The default Home wallpaper is Last Horizon "Eyes Wide" unless you pick another. **Sync PC wallpaper** is off by default, so syncing with a PC keeps the TV's wallpaper.

**Tokyo Night liftoff intro (All):** the [liftoff intro](https://github.com/omacom/omarchy-themes-intros) contains SpaceX launch footage and is downloaded on demand from the official `omacom/omarchy-themes-intros` repository. OmarchyTV does not redistribute it. The download is pinned to a commit and verified with SHA-256. If the TV is offline, in offline mode, or the download fails, it shows the still wallpaper.

<details>
<summary>List of all 33 themes and their authors</summary>

The bundled themes are MIT-licensed and ship with their palettes and wallpapers. Some individual wallpapers are included with the artist's permission; see [Credits](#credits-and-third-party-software).

| Theme | Accent | Author | Source |
|---|---|---|---|
| `tokyo-night` *(default)* | `#7aa2f7` | David Heinemeier Hansson / Omarchy · Wallpaper by Tom Ballard ([@tcballard](https://x.com/tcballard), with permission) | [basecamp/omarchy](https://github.com/basecamp/omarchy) · [tcballard/omarchy-theme-tokyo-liftoff](https://github.com/tcballard/omarchy-theme-tokyo-liftoff) |
| `jade-horse` | `#8bcbb1` | David Heinemeier Hansson ([@dhh](https://x.com/dhh)) | [dhh/omarchy-jade-horse-theme](https://github.com/dhh/omarchy-jade-horse-theme) (MIT) |
| `year-of-the-horse` | `#e5ce78` | David Heinemeier Hansson ([@dhh](https://x.com/dhh)) | [dhh/omarchy-year-of-the-horse-theme](https://github.com/dhh/omarchy-year-of-the-horse-theme) (MIT) |
| `hermarchy` | `#61d6ff` | Archer Clawbot | [archer-clawbot/omarchy-hermarchy-theme](https://github.com/archer-clawbot/omarchy-hermarchy-theme) (MIT) |
| `catppuccin` | `#89b4fa` | David Heinemeier Hansson / Omarchy contributors | [basecamp/omarchy (`themes/catppuccin`)](https://github.com/basecamp/omarchy/tree/master/themes/catppuccin) (MIT) |
| `catppuccin-latte` | `#1e66f5` | David Heinemeier Hansson / Omarchy contributors | [basecamp/omarchy (`themes/catppuccin-latte`)](https://github.com/basecamp/omarchy/tree/master/themes/catppuccin-latte) (MIT) |
| `ethereal` | `#7d82d9` | David Heinemeier Hansson / Omarchy contributors | [basecamp/omarchy (`themes/ethereal`)](https://github.com/basecamp/omarchy/tree/master/themes/ethereal) (MIT) |
| `everforest` | `#7fbbb3` | David Heinemeier Hansson / Omarchy contributors | [basecamp/omarchy (`themes/everforest`)](https://github.com/basecamp/omarchy/tree/master/themes/everforest) (MIT) |
| `flexoki-light` | `#205EA6` | David Heinemeier Hansson / Omarchy contributors | [basecamp/omarchy (`themes/flexoki-light`)](https://github.com/basecamp/omarchy/tree/master/themes/flexoki-light) (MIT) |
| `gruvbox` | `#7daea3` | David Heinemeier Hansson / Omarchy contributors | [basecamp/omarchy (`themes/gruvbox`)](https://github.com/basecamp/omarchy/tree/master/themes/gruvbox) (MIT) |
| `hackerman` | `#82FB9C` | David Heinemeier Hansson / Omarchy contributors | [basecamp/omarchy (`themes/hackerman`)](https://github.com/basecamp/omarchy/tree/master/themes/hackerman) (MIT) |
| `kanagawa` | `#dcd7ba` | David Heinemeier Hansson / Omarchy contributors | [basecamp/omarchy (`themes/kanagawa`)](https://github.com/basecamp/omarchy/tree/master/themes/kanagawa) (MIT) |
| `last-horizon` | `#b59790` | Omarchy built-in theme (Omarchy contributors) | [omacom/omarchy themes/last-horizon](https://github.com/omacom/omarchy/tree/quattro/themes/last-horizon) · [basecamp/omarchy](https://github.com/basecamp/omarchy) (MIT) |
| `lumon` | `#8bc9eb` | David Heinemeier Hansson / Omarchy contributors | [basecamp/omarchy (`themes/lumon`)](https://github.com/basecamp/omarchy/tree/master/themes/lumon) (MIT) |
| `lupine` | `#3264eb` | David Heinemeier Hansson / Omarchy contributors | [omacom/omarchy (`themes/lupine`)](https://github.com/omacom/omarchy/tree/quattro/themes/lupine) (MIT) |
| `matte-black` | `#e68e0d` | David Heinemeier Hansson / Omarchy contributors | [basecamp/omarchy (`themes/matte-black`)](https://github.com/basecamp/omarchy/tree/master/themes/matte-black) (MIT) |
| `miasma` | `#78824b` | David Heinemeier Hansson / Omarchy contributors | [basecamp/omarchy (`themes/miasma`)](https://github.com/basecamp/omarchy/tree/master/themes/miasma) (MIT) |
| `nord` | `#81a1c1` | David Heinemeier Hansson / Omarchy contributors | [basecamp/omarchy (`themes/nord`)](https://github.com/basecamp/omarchy/tree/master/themes/nord) (MIT) |
| `osaka-jade` | `#509475` | David Heinemeier Hansson / Omarchy contributors | [basecamp/omarchy (`themes/osaka-jade`)](https://github.com/basecamp/omarchy/tree/master/themes/osaka-jade) (MIT) |
| `retro-82` | `#faa968` | David Heinemeier Hansson / Omarchy contributors | [basecamp/omarchy (`themes/retro-82`)](https://github.com/basecamp/omarchy/tree/master/themes/retro-82) (MIT) |
| `ristretto` | `#f38d70` | David Heinemeier Hansson / Omarchy contributors | [basecamp/omarchy (`themes/ristretto`)](https://github.com/basecamp/omarchy/tree/master/themes/ristretto) (MIT) |
| `rose-pine` | `#56949f` | David Heinemeier Hansson / Omarchy contributors | [basecamp/omarchy (`themes/rose-pine`)](https://github.com/basecamp/omarchy/tree/master/themes/rose-pine) (MIT) |
| `solitude` | `#798186` | Omarchy built-in theme (Omarchy contributors) | [omacom/omarchy themes/solitude](https://github.com/omacom/omarchy/tree/quattro/themes/solitude) · [basecamp/omarchy](https://github.com/basecamp/omarchy) (MIT) |
| `starship` | `#ff9f0a` | Omarchy built-in theme (Omarchy contributors) | [omacom/omarchy themes/starship](https://github.com/omacom/omarchy/tree/quattro/themes/starship) · [basecamp/omarchy](https://github.com/basecamp/omarchy) (MIT) |
| `vantablack` | `#8d8d8d` | David Heinemeier Hansson / Omarchy contributors | [basecamp/omarchy (`themes/vantablack`)](https://github.com/basecamp/omarchy/tree/master/themes/vantablack) (MIT) |
| `white` | `#6e6e6e` | David Heinemeier Hansson / Omarchy contributors | [basecamp/omarchy (`themes/white`)](https://github.com/basecamp/omarchy/tree/master/themes/white) (MIT) |
| `cumulus` *(animated)* | — | Erik Johansson ([@erikrjohansson](https://github.com/erikrjohansson)) | [erikrjohansson/omarchy-cumulus-theme](https://github.com/erikrjohansson/omarchy-cumulus-theme) (MIT) |
| `tokyo-roadster` | — | Tom Ballard ([@tcballard](https://github.com/tcballard)) | [tcballard/omarchy-theme-tokyo-roadster](https://github.com/tcballard/omarchy-theme-tokyo-roadster) (MIT) |
| `neon-glow` | — | Erik Johansson ([@erikrjohansson](https://github.com/erikrjohansson)) | [erikrjohansson/omarchy-neon-glow-theme](https://github.com/erikrjohansson/omarchy-neon-glow-theme) (MIT) |
| `norrsken` | — | Erik Johansson ([@erikrjohansson](https://github.com/erikrjohansson)) | [erikrjohansson/omarchy-norrsken-theme](https://github.com/erikrjohansson/omarchy-norrsken-theme) (MIT) |
| `green-mosaic` | — | Erik Johansson ([@erikrjohansson](https://github.com/erikrjohansson)) | [erikrjohansson/omarchy-green-mosaic-theme](https://github.com/erikrjohansson/omarchy-green-mosaic-theme) (MIT) |
| `blue-mosaic` | — | Erik Johansson ([@erikrjohansson](https://github.com/erikrjohansson)) | [erikrjohansson/omarchy-blue-mosaic-theme](https://github.com/erikrjohansson/omarchy-blue-mosaic-theme) (MIT) |
| `campfire` *(made for OmaFire)* | — | OmarchyTV (Marco Porro), palette and art from [OmaFire](https://github.com/wesleygrimes/omafire) by Wes Grimes (MIT) | [piermark/omarchy-campfire-theme](https://github.com/piermark/omarchy-campfire-theme) (MIT) |

</details>

<details>
<summary>Use the Campfire theme on your Omarchy PC</summary>

Run these from a terminal on the PC (not over SSH):

```bash
omarchy-theme-install https://github.com/piermark/omarchy-campfire-theme
~/.config/omarchy/themes/campfire/extras/install-live          # the fire burning behind your desktop, at every login
~/.config/omarchy/themes/campfire/extras/install-live --sound  # with the crackle and the night
```

`install-live --remove` removes the live fire and keeps the theme. With Omarchy Link paired, the TV and PC switch to Campfire together.

</details>

### Widgets and widget packs

<p align="center"><img src="docs/screenshots/readme-home-widgets.jpg" alt="Android TV Home with weather, PC pairing and a custom widget" width="100%"><br><sub>Android TV Home with weather and PC panels and a custom widget</sub></p>

| Feature | Platforms |
|---|---|
| Built-in panels: clock, weather (°C / °F, automatic location or city search; five-day forecast; sunrise/sunset arc and moon phase), PC stats, deploys and terminal | Android |
| **Plane radar** widget: live map of planes around the TV with flight cards and aircraft photos (fork extra) | Android |
| Motorsport: the fork's racing widget covers the 2027 F1 season (with pre-season tests), MotoGP, NASCAR Cup, WEC, IMSA, Supercars and IndyCar, with a countdown to the next session | Android |
| Widget pages on a 12 × 6 grid: text, lines, stats, charts, images and QR codes, managed from the PC, an AI agent or the API | Android |
| Move, resize and remove widgets with the remote | Android |
| Custom widgets on the Classic Home (`classicHome`) and a chosen widget page at startup (`homeStartPage`) | Android |
| Widgets update in place without reloading Home; image widgets can refresh every 5–3600 seconds (`refreshSec`) | Android |
| Data panes and images fetched from your own server on the LAN | Android |
| [Widget packs](docs/WIDGET-PACKS.md): install, share, export and import widgets written in any language. Pack sources run on the PC; the TV receives plain text | Android |
| Curated community widget gallery, with pinned SHA-256 verification | Android |
| Monitoring widgets for Prometheus, HTTP checks and Zabbix (`omarchy-link monitor install`) | Android |
| [Create widgets by talking](docs/AI-MAKER.md): your PC's AI writes a data-only recipe, and you approve each new website on the TV | Android |
| Details for a paired Mac and for the PC ([native Home details](docs/native-home-details.md)) | Android |
| New Year countdown with fireworks, and countdowns to custom events | Android |
| OmarchyTV Wrapped: a yearly summary computed and stored on the TV. Its counters are on by default; turn them off in Settings › Screensaver | Android |

### Screensavers

<table>
  <tr>
    <td width="50%" align="center" valign="top"><a href="docs/media/aquarium-homage-demo.mp4"><img src="docs/media/aquarium-homage.gif" alt="Omarchy Aquarium screensaver" width="100%"></a><br><sub>Omarchy Aquarium screensaver</sub></td>
  </tr>
</table>

| Screensaver | Description | Platforms |
|---|---|---|
| **Omarchy Pulse** (default) | Live sky, city and data panels; see [below](#omarchy-pulse) | Android |
| ASCII effects | 37 TerminalTextEffects / `tte.js` animations at slow, normal or fast speed; native fallback on older Android WebViews | Android |
| Aquarium | A five-part homage to Future Crew's *Second Reality*, with original tracker music. Stays silent while music is playing | Android |
| Aquarium Classic | The earlier cyber-TUI aquarium and its ST3 tune | Android |
| Live | Clock, weather, PC notifications, GitHub, X, PC meters and Omastorm radar | Android |
| Fractals | Visuals that accompany Radiomarchy | Android |
| Clock | A simple clock | Android |
| Winter | Snowfall, aurora and village scenes in the theme's colours | Android |
| Photo and video slideshow | Your own photos and videos | Android |
| LAN dashboard | A dashboard URL from your LAN or tailnet: `"screensaver": {"mode": "url", "url": "http://192.168.1.10:8080/dashboard"}`. Any key dismisses it | Android |

The screensaver starts after an idle timeout that you set on the TV. On Android, OmarchyTV can also be the system screensaver (Daydream).

### Omarchy Pulse

<table>
  <tr>
    <td width="50%" align="center" valign="top"><a href="docs/media/omarchytv-2.15.mp4"><img src="docs/media/omarchytv-2.21.png" alt="Omarchy Pulse with the sky, planets and weather" width="100%"></a><br><sub>Omarchy Pulse with the sky, planets and weather</sub></td>
    <td width="50%" align="center" valign="top"><a href="docs/media/omarchytv-2.15.mp4"><img src="docs/screenshots/readme-pulse-overview.jpg" alt="Omarchy Pulse and the Arcade" width="100%"></a><br><sub>Omarchy Pulse and the Arcade</sub></td>
  </tr>
</table>

[Omarchy Pulse](https://github.com/piermark/omarchy-pulse-theme) is the default screensaver on Android and works without a PC.

- Shows your city's skyline and the real sky above you: Sun, Moon, planets and stars.
- Optional side panels for weather, air quality, sky tonight, planes, ISS and Starlink passes, launch countdowns, earthquakes, racing and the TV's CPU, RAM and network.
- OpenSky can be added as a second plane feed on **Android**. **Fork tweaks:** the planes panel covers 200 nm and shows the nearest five, earthquakes are hidden, racing sits at the bottom right, and the Omarchy releases panel is off by default.
- Scenes include the default sphere, skyline, orbit, calm, hacker, noir, Mars and Monolith. Graphics quality adjusts automatically, or you can set it yourself.
- With a paired Omarchy PC, Pulse also shows your AI agents, workspaces, repositories and the PC's colours.

See [Pulse settings](launcher/OMARCHYTV.md#pulse-scenes-and-graphics-2151).

### Photo and video slideshow

<table>
  <tr>
    <td width="50%" align="center" valign="top"><img src="docs/screenshots/readme-slideshow-qr.jpg" alt="Upload photos and videos from a phone with a QR code and PIN" width="100%"><br><sub>Upload photos and videos from a phone with a QR code and PIN</sub></td>
    <td width="50%" align="center" valign="top"><img src="docs/screenshots/readme-slideshow-photo.jpg" alt="Photo slideshow with clock and date" width="100%"><br><sub>Photo slideshow with clock and date</sub></td>
  </tr>
</table>

**Android only.** Off by default. Enable it in the main menu under **Screensaver → Use Photo & Video Slideshow**. Photos appear in an Omarchy-style frame in the current theme's colours, with a clock and date, crossfades and optional Ken Burns motion.

| Source | Notes |
|---|---|
| Phone | Scan the QR code under **Screensaver → Upload photos & videos (QR)**. No account or PC needed. The temporary upload page works only on the LAN and needs a new 6-digit PIN for each session |
| App folder on the TV | Copy files to `/sdcard/Android/data/com.omarchytv.home/files/slideshow/`, for example with `adb push` |
| LAN manifest | Serve a JSON list of media from a PC or home server |
| Google Photos shared album | Best effort and unofficial; photos only. May stop working if Google changes its pages |
| PC helper | `omarchy-link photos` uses the official Google Photos Picker API (with your own Google Cloud OAuth client), shared albums or local folders. Google credentials stay on the PC |

Photos: JPG, PNG, WebP and HEIC (Android 9+). Videos: MP4 and WebM, muted by default. On TVs with less than 2.5 GB of RAM, the slideshow uses smaller images, disables Ken Burns and skips videos unless you enable them. USB drives cannot be read directly yet. Full guide: [docs/SLIDESHOW.md](docs/SLIDESHOW.md).

### Media, radio and games

<table>
  <tr>
    <td width="50%" align="center" valign="top"><img src="docs/media/android-cinemarchy.jpg" alt="Cinemarchy media hub" width="100%"><br><sub>Cinemarchy media hub</sub></td>
    <td width="50%" align="center" valign="top"><img src="docs/screenshots/readme-pulse-overview.jpg" alt="Omarchy Pulse and the Arcade" width="100%"><br><sub>Omarchy Pulse and the Arcade</sub></td>
  </tr>
</table>

| Feature | Platforms |
|---|---|
| **Cinemarchy** (0.1.0-alpha preview): media hub for your IPTV playlists, folders on your PC, resume and Up next | Android |
| Cinemarchy: DHH's public YouTube uploads and optional embedded YouTube player | Android |
| VHS and ASCII video effects | Android |
| Adjustable subtitle appearance during casts | Android |
| IPTV from your own M3U playlists and an optional XMLTV guide; the programme guide is shown on Android | Android |
| **Radiomarchy**: [Omarchy Radio](https://radio.omarchy.org), lyrics, Omarchy Stories, sleep timer and background playback | Android |
| Internet radio station picker with public presets and custom stations, plus a radio panel in the top bar | Android |
| **Arcade**: nine games (V-HOLD, RICE WARS, FORK BOMB, TILT, HYPRMAZE, PIPE DUEL, OMASLOT, PANE PONG, LAST WINDOW) with records | Android |
| Phones as arcade gamepads: scan a QR code, nothing to install; two-player games | Android |
| X app with remote keys mapped to X shortcuts | Android |
| Web apps for Grok, ChatGPT, Claude and Hermes | Android |

OmarchyTV bundles no TV channels: use only playlists and media you have the right to watch.

### Omarchy Link: PC and Mac integration

<table>
  <tr>
    <td width="50%" align="center" valign="top"><img src="docs/media/omarchytv-2.23-bar-camera.jpg" alt="Omarchy bar widget: screen sharing and camera" width="55%"><br><sub>Omarchy bar widget: screen sharing and camera</sub></td>
    <td width="50%" align="center" valign="top"><img src="docs/media/omarchytv-2.23-camera-ask.jpg" alt="The TV asks before showing the PC camera" width="100%"><br><sub>The TV asks before showing the PC camera</sub></td>
  </tr>
</table>

The optional PC plugin pairs with a 6-digit code shown on the TV. On **Android**, everything the PC sends is signed and encrypted (AES-256-GCM); this needs `python-cryptography`. Request paths, headers, sizes and timing remain visible on the LAN. See [protocol security notes](pc-plugin/omarchy-link/docs/PROTOCOL.md#9-security-notes-and-limits-of-v1).

| Feature | Platforms |
|---|---|
| Omarchy bar widget and CLI: control the TV, switch themes and wallpapers, launch apps | Android |
| Live PC stats (CPU, RAM), active media player and deploy status | Android |
| Send videos and photos from the PC, with subtitles and a queue; **Send to TV (Cinemarchy)** in the Omarchy menu and file manager | Android |
| Mirror the Linux desktop or use the TV as an extended Hyprland display (experimental) | Android |
| Use the PC as the TV remote: arrows, channels, inputs, volume, macros and plain-language commands | Android |
| PC keyboard as the TV remote (**SUPER+ALT+T**) ([remote guide](pc-plugin/omarchy-link/docs/REMOTE.md)) | Android |
| PC webcam and microphone on the TV; the TV asks before every call and shows a red badge | Android 8+ |
| Open a copied URL, type into TV text fields, show PC screenshots, sync the screensaver with PC lock, mirror a read-only PC terminal | Android |
| Edit the TV's configuration from the PC with secrets removed; back up and restore | Android |
| TV remote controls media and Hyprland windows on the PC | Android |
| TV and PC power together | Android (both directions) |
| Liftoff: show builds and updates as a countdown on the TV | Android |
| Scenes from text files, including Philips Hue lights; run a scene when a phone arrives or leaves the LAN | Android |
| Omastorm weather radar from the PC | Android (in the Live screensaver) |
| On-air banner when the PC microphone or webcam is active | Android |
| Omarchy release notification on the TV; updates are always manual | Android |

Keep the link running in the background with `omarchy-link session --daemon`; see [pc-plugin/omarchy-link/README.md](pc-plugin/omarchy-link/README.md).

Media up to 64 MiB is uploaded encrypted to Android TVs. Unencrypted streaming from the PC is off by default. The PC user must opt in with `--serve` or `"castServe": true` in Omarchy Link's `config.json`; this is needed for the screen mirror, files above 64 MiB, the console and local subtitles.

<details>
<summary>PC commands for media, screen sharing and IPTV</summary>

```bash
# Send a video or a link to the TV
omarchy-tv send ~/Videos/film.mkv                      # encrypted upload to the TV (up to 64 MiB)
omarchy-tv send ~/Videos/big.mkv --sub big.srt --serve # UNENCRYPTED stream from this PC (one-time URL), opt-in
omarchy-tv send https://example.com/clip.mp4 --queue   # add a link to Cinemarchy's Up-Next queue
omarchy-tv send ~/Videos/film.mkv --title "Film" --at 12:30

# Mirror or extend the PC screen (Hyprland)
omarchy-tv screen extend                 # 1920x1080@30 by default
omarchy-tv screen extend 1280x720@30 --audio
omarchy-tv screen start [--audio]        # mirror instead of extend
omarchy-tv screen stop                   # removes the virtual monitor and stops the stream

# IPTV playlists (M3U, optional XMLTV guide)
omarchy-tv iptv add https://example.com/my.m3u --name "My TV" --epg https://example.com/guide.xml
omarchy-tv iptv list
omarchy-tv iptv remove "My TV"

# Send to TV entries in the Omarchy menu and file manager
pc-plugin/omarchy-tv/share/install-file-manager.sh
omarchy-tv menu-entry install | remove | status
```

Subtitles can be a local `.srt`, `.vtt` or `.ass` file, or a URL. Extended display needs Hyprland with `hyprctl output`. More: [Send to TV](pc-plugin/omarchy-link/docs/CAST.md).

</details>

### Grok Bot and AI agents

<table>
  <tr>
    <td width="50%" align="center" valign="top"><img src="docs/media/android-companion-chat.jpg" alt="Chat with the Grok Bot companion" width="100%"><br><sub>Chat with the Grok Bot companion</sub></td>
    <td width="50%" align="center" valign="top"><img src="docs/media/omarchytv-2.22-ai-live.jpg" alt="AI LIVE: your agents as a TV broadcast" width="100%"><br><sub>AI LIVE: your agents as a TV broadcast</sub></td>
  </tr>
</table>

| Feature | Platforms |
|---|---|
| **Grok Bot · Omarchy TUI**: a terminal assistant. Local commands change themes and wallpapers, start the screensaver and open apps, also offline | Android |
| Floating Grok Bot companion, based on Tom Ballard's [Agent Desktop](https://github.com/tcballard/omarchy-plugin-grokbot-desktop). Press **Blue** to chat; hold it to talk | Android |
| Answers from AI tools signed in on your PC (`grok`, `claude`, `codex`, `gemini`, `hermes`, local `ollama`), or [Direct mode](docs/GROKBOT-DIRECT.md) through your own Grok Bot webhook without a PC | Android |
| Optional spoken replies; optional xAI voice with your own paid API key | Android |
| [GrokBot Office](pc-plugin/omarchy-link/docs/OFFICE.md): your AI bots shown at desks. API keys stay on the PC | Android |
| Additional Gemini, Hermes and Ollama bots in the Office | Android |
| Notifications, spoken reminders and questions answered with the remote. Questions can include an image, diff, text or chart | Android |
| Approve Claude Code actions from the TV. No answer allows nothing; risky requests must be approved on the PC | Android |
| LAN pages full screen, or up to four tiled; agent pages as Home tiles; room panes and a read-only PC console | Android |
| **MCP server** for Grok Bot, Claude, Codex, Cursor, Hermes and other agents, with read, notify and control permissions. Android also runs an MCP server on the TV itself | Android |
| Theme server for other apps | Android |
| Live state, Server-Sent Events and JavaScript SDK for other apps | Android |
| Community skills for agents (data only) | Android |
| Omarchy hooks and notices when a PC agent finishes | Android |
| **AI LIVE**: agents as a TV broadcast, night-shift replay, morning briefing, debates, Televideo pages and an agents' guide | Android |
| AI LIVE in a corner over a film | Android 8+ |

Approval prompts put the focus on Deny or Cancel, and ignore OK for the first 1.5 seconds. On Android, `voiceKey` can give the voice key back to Google Assistant.

<details>
<summary>Grok Bot · Omarchy TUI commands</summary>

Open the **Grok Bot** tile or **Menu → Grok Bot & AI → Grok Bot (Omarchy TUI)**. You can also use the quick-action buttons or voice.

| Command | What it does |
|---|---|
| `theme <name>` | Switches to a theme, for example `theme jade-horse` |
| `next theme` / `themes` | Cycles to the next theme / lists all themes |
| `wallpaper` / `next wallpaper` | Cycles through the current theme's wallpapers |
| `screensaver` | Starts the ASCII screensaver |
| `speed slow` · `speed normal` · `speed fast` | Sets the screensaver animation speed |
| `open <app>` / `apps` | Opens an app or Live TV / lists installed apps |
| `status` / `mcp` | Shows TV information and the MCP endpoint |
| `web`, `grok.com`, `chatgpt`, `claude`, `hermes` | Opens the full AI web app |
| Any other question | Asks your paired PC's AI or the configured assistant |

</details>

Guides: [remote access and AI agents](docs/REMOTE-AND-AI-GUIDE.md) · [integrations](docs/INTEGRATIONS.md) · [agent skills](skills/README.md) · [examples](docs/examples/) · [AI features guide](docs/OMARCHYTV-2.21-GUIDE.md).

### Home Assistant and lights

<table>
  <tr>
    <td width="50%" align="center" valign="top"><img src="docs/screenshots/readme-lights.jpg" alt="Ambilight and lights settings" width="100%"><br><sub>Ambilight and lights settings</sub></td>
    <td width="50%" align="center" valign="top"><img src="docs/media/omarchytv-2.22-scene.jpg" alt="A scene combining TV controls and Home Assistant" width="100%"><br><sub>A scene combining TV controls and Home Assistant</sub></td>
  </tr>
</table>

| Feature | Platforms |
|---|---|
| Philips Hue or Home Assistant lights follow the theme colour; Cinemarchy dims them | Android |
| Philips Ambilight through the TV's local JointSpace API: theme colours, follow video, or cinema mode | Android |
| Home Assistant widgets: live entity states, toggle lights, switches and fans, run scenes, scripts and automations | Android |

Set up lights and Home Assistant in **Settings → Ambilight & Lights**. See [docs/LIGHTS.md](docs/LIGHTS.md).

### Plugins

<table>
  <tr>
    <td width="50%" align="center" valign="top"><img src="docs/screenshots/readme-plugins.jpg" alt="Plugins settings" width="100%"><br><sub>Plugins settings</sub></td>
    <td width="50%" align="center" valign="top"><img src="docs/screenshots/readme-omafire.jpg" alt="OmaFire campfire wallpaper" width="100%"><br><sub>OmaFire campfire wallpaper</sub></td>
  </tr>
</table>

| Feature | Platforms |
|---|---|
| Declarative plugins managed on the TV or with `omarchy-tv plugins` | Android |
| **SpaceX TV**: top-bar pill with launches and streams, off by default | Android |
| Browse the [Omarchy plugin catalog](https://plugins.omarchy.org/catalog.json). The catalog is browse-only; only entries with an OmarchyTV manifest can be added to the TV | Android |

<details>
<summary>Plugin commands</summary>

```bash
omarchy-tv plugins list                  # installed plugins, on/off
omarchy-tv plugins enable|disable <ID>   # e.g. com.sighmon.spacex-tv
omarchy-tv plugins add my-plugin.json    # a declarative TV manifest -> ~/.config/omarchy-tv/plugins/
omarchy-tv plugins remove <ID>
omarchy-tv plugins sync                  # push the enabled set to the TV
omarchy-tv plugins items <ID> | play <ID> <N>
omarchy-tv plugins catalog [QUERY] [--all]
```

</details>

See [launcher/PLUGINS.md](launcher/PLUGINS.md).

### Guest, kids and kiosk mode

<table>
  <tr>
    <td width="50%" align="center" valign="top"><img src="docs/screenshots/readme-guest-profile.jpg" alt="Guest profile with locked settings" width="100%"><br><sub>Guest profile with locked settings</sub></td>
    <td width="50%" align="center" valign="top"><img src="docs/screenshots/readme-guest-pin.jpg" alt="PIN required to leave the guest profile" width="100%"><br><sub>PIN required to leave the guest profile</sub></td>
  </tr>
</table>

**Android only.** Both are off by default.

| Feature | Description |
|---|---|
| Guest and kids profiles (`guestProfile`) | Show only the apps you allow, with no access to Settings or the menu. Leaving requires the PIN, or a key combination if no PIN is set |
| Kiosk / show mode (`kiosk`) | Lock the TV to one app, one web page or a wallpaper slideshow. The PIN, or a key combination if no PIN is set, exits it |

The TV stores only a salted SHA-256 hash of the PIN.

### Languages

<table>
  <tr>
    <td width="50%" align="center" valign="top"><img src="docs/screenshots/readme-italian.jpg" alt="Home in Italian" width="100%"><br><sub>Home in Italian</sub></td>
    <td width="50%" align="center" valign="top"><img src="docs/screenshots/readme-settings.jpg" alt="Settings with night dimming and other options" width="100%"><br><sub>Settings with night dimming and other options</sub></td>
  </tr>
</table>

**Android:** 23 language options. OmarchyTV follows the TV's language; you can change it in the settings.

English, Italian, German, French, Spanish, Portuguese (Portugal and Brazil), Dutch, Polish, Swedish, Danish, Norwegian, Finnish, Czech, Hungarian, Romanian, Greek, Turkish, Ukrainian, Russian, Arabic, Chinese (Simplified) and Japanese.


### Offline mode and privacy

| Feature | Platforms |
|---|---|
| **Offline mode** (off by default): blocks OmarchyTV's internet access. LAN features, Omarchy Link, local Home Assistant and Hue keep working; AI uses only local models | Android |
| Redacted diagnostics sent to the paired PC, and `omarchy-link doctor` | Android |

On Android, turn on offline mode in **Settings › Connect Omarchy Linux**. On the PC, run `omarchy-link offline on`. Offline mode does not control other apps on the TV. See [offline mode details](docs/WIREGUARD.md#offline-mode).

### Remote access

| Feature | Platforms |
|---|---|
| [Tailscale](docs/TAILSCALE.md) (off by default) | Android |
| [WireGuard](docs/WIREGUARD.md) (off by default), using the official WireGuard app on the TV | Android |
| [Cloudflare Tunnel](docs/CLOUDFLARE.md) behind Cloudflare Access, for cloud agents | Android |
| Wireless ADB pairing and closing network ADB afterwards | Android |

<details>
<summary>WireGuard and ADB commands</summary>

```bash
omarchy-tv wg push wg0.conf --tv 192.168.1.9:5555   # copies the .conf to /sdcard/Download on the TV
omarchy-tv wg clean wg0 --tv 192.168.1.9:5555  # after the import: deletes the .conf (it holds the private key)
omarchy-tv wg up wg0  --tv 192.168.1.9:5555
omarchy-tv wg down wg0 --tv 192.168.1.9:5555

omarchy-tv adb-pair 192.168.1.9:37000 123456 --connect 192.168.1.9:5555   # Android 11+ pairing code
omarchy-tv adb-lock --tv 192.168.1.9:5555                                 # close network ADB when done
omarchy-tv adb-key input --tv tv.local:5555 --lock                        # advanced: one key over ADB, then close it
```

</details>

### Performance, updates and recovery

| Feature | Platforms |
|---|---|
| Lighter copies of animated wallpapers and reduced effects on weak TVs; automatic light mode on low-memory Android TVs | Android |
| Update from the TV itself | Android |
| Update through the PC with `omarchy-tv update` or **Update via PC** | Android |
| Crash watchdog: restores the stock launcher after 3 crashes within 5 minutes | Android |
| Optional Home button redirect on TVs that keep their stock Home screen | Android (accessibility service) |
| Reversible debloat scripts that disable apps with `pm disable-user` and never uninstall them ([docs/DEBLOAT.md](docs/DEBLOAT.md)) | Android |
| Experimental Fire TV support, including remappable Fire TV buttons | Fire OS |

## Platform support

| Platform | Status | Notes |
|---|---|---|
| Android TV and Google TV | Supported | Android 7.0 or newer. Install over ADB. Can replace the stock Home screen |
| Amazon Fire TV (Fire OS) | Experimental | Uses the Android APK. See [Fire TV notes](docs/INSTALL-TIPS.md#fire-tv) |
| Projectors with Android TV | Untested | For example, JMGO global versions |
| Fire TV Stick 4K Select (Vega OS), Roku, Apple TV | Not supported | |

## Configuration

Most settings are available on the TV itself, in the main menu and in **Workspace 5 (System and settings)**.

| How | Platforms |
|---|---|
| Push an `omarchytv.json` file to `/sdcard/Android/data/com.omarchytv.home/files/omarchytv.json`, or edit it from the PC with `omarchy-link tv config edit` | Android |
| Web settings: open the TV's settings in a phone or computer browser after approving that browser on the TV | Android |
| Settings, backup and restore through the PC: `omarchy-link tv backup`, `omarchy-link tv restore` | Android |

Example `omarchytv.json` for Android:

```json
{
  "version": 1,
  "theme": { "name": "tokyo-night", "accent": "#7aa2f7", "accent2": "#bb9af7" },
  "wallpaper": "omarchy",
  "dock": ["com.netflix.ninja", "com.google.android.youtube.tv"],
  "hidden": [],
  "screensaver": { "art": "pulse", "pulseScene": "sphere" }
}
```

| Topic | Guide |
|---|---|
| Launcher settings and `omarchytv.json` | [Launcher guide](launcher/OMARCHYTV.md#configuration) · [Plugins and widgets](launcher/PLUGINS.md) · [Remote buttons](launcher/REMOTES.md) |
| PC / Mac plugin | [PC plugin](pc-plugin/README.md) · [Omarchy Link](pc-plugin/omarchy-link/README.md) · [Omarchy bar widget](pc-plugin/omarchy-link/docs/GUIDE.md) · [Remote from the bar](pc-plugin/omarchy-link/docs/REMOTE.md) · [Send to TV](pc-plugin/omarchy-link/docs/CAST.md) · [Protocol](pc-plugin/omarchy-link/docs/PROTOCOL.md) |
| Widgets and slideshow | [Widget packs](docs/WIDGET-PACKS.md) · [Build the TV by talking](docs/AI-MAKER.md) · [PC and Mac details](docs/native-home-details.md) · [Slideshow](docs/SLIDESHOW.md) |
| Grok Bot and AI | [Grok Bot without a PC](docs/GROKBOT-DIRECT.md) · [GrokBot Office](pc-plugin/omarchy-link/docs/OFFICE.md) · [Remote access and AI agents](docs/REMOTE-AND-AI-GUIDE.md) · [Integrations](docs/INTEGRATIONS.md) · [Agent skills](skills/README.md) |
| Smart home, network and offline | [Ambilight, Hue and Home Assistant](docs/LIGHTS.md) · [Tailscale](docs/TAILSCALE.md) · [WireGuard and offline mode](docs/WIREGUARD.md) · [Cloudflare Tunnel](docs/CLOUDFLARE.md) · [Raspberry Pi](docs/RASPBERRY-PI.md) |
| Radio, media and other features | [Radiomarchy guide](docs/OMARCHYTV-2.20-GUIDE.md) · [Launcher, Arcade and Cinemarchy guide](docs/OMARCHYTV-2.14-GUIDE.md) · [AI features guide](docs/OMARCHYTV-2.21-GUIDE.md) · [AI features overview](docs/WHATS-NEW-2.21.md) |

## Tested TVs

Sony BRAVIA, Google TV Streamer, Philips, Sharp, Hisense, TCL and Amazon Fire TV have been reported working. (LG and Samsung reports from upstream are omitted because this fork does not ship those platforms.) The detailed reports are below; each one lists the version that was tested. For TV-specific setup (ADB, Hisense, TCL, accessibility after updates, Link after reboot), see **[docs/INSTALL-TIPS.md](docs/INSTALL-TIPS.md)**.

<details>
<summary>Show all tested TVs</summary>

| TV | Android | WebView | OmarchyTV | Status | Notes |
|---|---|---|---|---|---|
| Sony KD-55XE9005 (2017) | 9 | 138 | 2.12.0-beta | ok | primary development & test TV |
| Android TV emulator (API 28, x86) | 9 | 66 | 2.12.0-beta | ok (software rendering) | tte.js needs WebView ≥ 72: fallback used |
| Google TV Streamer | 14 | ? | 2.11.0-beta | ok (community) | tested by @TheFifeDawg |
| Sharp AQUOS Android TV | 11+ | ? | 2.12.0-beta | ok (community) | Live TV `jp.co.sharp.av.android.aquostvapp` & scrollable menus added; reported & tested by @x_andersonleite |
| Noblex TV (Hisense platform) | 11 | ? | 2.11.0-beta | ok (community) | tested by @ilafayajose |
| Philips 55OLED718/12 | 14 | ? | 2.13.0-beta | ok (community) | Google TV Home lock: works with the HomeOverride accessibility workaround (no root, survives reboot); OmarchyDream + ASCII Aquarium verified; physical remote Home not verified. Tested by @sevos ([#22](https://github.com/piermark/omarchytv/issues/22)) |
| Sony Bravia 4K (2015) | 7.0 (API 24) | 119 | 2.23.2 | works (community) | installs & runs via adb; `cmd package set-home-activity` unavailable on Android 7.0, HomeOverride works (brief stock home flash); tested by @mrjbj ([#191](https://github.com/piermark/omarchytv/issues/191)) |
| TCL 40S5400A (MT9221, 1 GB RAM, 1280x720) | 11 | ? | 2.13.8 | ok (community) | first TCL report: installs and runs, and works as Home once the stock launcher is disabled (`pm disable-user`), because the Home preference is not kept otherwise; TclAppBoot needs `APP_AUTO_START` to bring the launcher back after boot; its keyboard trapped D-pad focus in text dialogs (see [#86](https://github.com/piermark/omarchytv/issues/86)); reported by GrantCharge ([#75](https://github.com/piermark/omarchytv/issues/75)) |
| Amazon Fire TV Stick HD AFTSSS | 9 (Fire OS 7.7.1.8) | 138 (Amazon WebView) | 2.23.2 + Fire TV Home fixes | ok (community) | HomeOverride: Home back to OmarchyTV in about 1 s from apps, and from Fire TV Settings with `READ_LOGS` granted ([INSTALL-TIPS](docs/INSTALL-TIPS.md#fire-tv)); settings opened from OmarchyTV stay open; survives reboot |
| Amazon Fire TV Stick HD AFTSS | 9 (Fire OS 7.7.1.3) | 138 (Amazon WebView) | 2.13.0-beta | works (community) | installs and launches; HomeOverride works but has Fire OS quirks (double Home events, accessibility reset on reboot); tested by @podzpau ([#58](https://github.com/piermark/omarchytv/issues/58)) |
| Amazon Fire TV AFTTIFF43 "brandenburg" | 9 (Fire OS 7.7.1.9) | 138 (Amazon WebView) | 2.26.0 | works (community) | Not a Stick. HomeOverride took over: Amazon home still up at a 2 s check, wall up by about 6 s, not stopwatched. `pm disable-user com.amazon.tv.launcher` refused as a protected package. Reboot not tested; validated by @monerostar ([#58](https://github.com/piermark/omarchytv/issues/58)) |
| Hisense 65U8QG (Google TV) | 14 | 156 | 2.13.0-beta | ok (community) | ADB over Ethernet needs Wi-Fi debugging first, see the steps in [#102](https://github.com/piermark/omarchytv/issues/102); reported by @KeroZelvin |
| Philips Google TV TA1 (PH1M_WW_9972) | 12 | ? | 2.13.8 | ok (community) | the firmware gives the Blue key to the TV manual when another app is open: bind it to the `grokbot` action ([#91](https://github.com/piermark/omarchytv/issues/91)); reported by @ghpo |
| Sony XBR-75X900H | 9 | ? | 2.13.8 | ok (community) | reported by @bkbtech ([#71](https://github.com/piermark/omarchytv/issues/71)) |
| Coocaa / Skyworth SWTV-21AE (720p) | 14 | ? | 2.14.0-beta | ok (community) | small text at 720p, readability work in [#122](https://github.com/piermark/omarchytv/pull/122); reported by @henrikklee |

</details>

Tested yours? [Open a TV report](https://github.com/piermark/omarchytv/issues/new?template=tv-report.yml).

## Screenshots and videos

Videos: [68-second demo](docs/media/omarchytv-2.21.mp4) (MP4, 6 MB, with music) · [demo video on GitHub](https://github.com/user-attachments/assets/13760cd7-a92b-41d0-9f0f-252ed7c78f7c) · [Pulse and Arcade demo](docs/media/omarchytv-2.15.mp4) · [Aquarium with sound](https://github.com/piermark/omarchytv/releases/download/v2.13.0-beta/omarchytv-aquarium-demo-with-sound.mp4) ([copy in the repo](docs/media/aquarium-homage-demo.mp4)).

<details>
<summary>Animated Aquarium screensaver and AI screens</summary>

<img src="docs/media/aquarium-homage.gif" alt="Animated Aquarium screensaver" width="720">


<table>
  <tr>
    <td width="50%" align="center" valign="top"><img src="docs/media/omarchytv-2.22-briefing.jpg" alt="Morning briefing" width="100%"><br><sub>Morning briefing</sub></td>
    <td width="50%" align="center" valign="top"><img src="docs/media/omarchytv-2.22-debate.jpg" alt="Agents debating a question" width="100%"><br><sub>Agents debating a question</sub></td>
  </tr>
</table>

*Screenshots come from the Android TV emulator and a Sony BRAVIA. See [Trademarks](#trademarks).*

</details>

## Changelog

Release notes for every version are in **[CHANGELOG.md](CHANGELOG.md)**. Published builds are on **[GitHub Releases](https://github.com/piermark/omarchytv/releases)** and **[GitLab Releases](https://gitlab.com/piermark/omarchytv/-/releases)**.

## Contributing

Found a bug or have an idea? **[Open an issue on GitHub](https://github.com/piermark/omarchytv/issues)**. Include your TV model, system version and OmarchyTV version when reporting a bug. Cinemarchy is still an early preview, and feedback on it is especially welcome.

- One topic per pull request: one theme, one language or one fix per PR.
- Open an issue first for anything bigger than a typo.
- Branch from `main` and say which TV you tested on.
- Don't add dependencies without discussing them first, and don't change version numbers or the changelog; the maintainer does that for a release.
- Credit any theme, font, sound or code from someone else.

Read [CONTRIBUTING.md](CONTRIBUTING.md) for the code layout, style rules and tests.

## Credits and third-party software

### Thanks

- A huge thank you to **DHH** ([@dhh](https://x.com/dhh)) for creating Omarchy ([omarchy.org](https://omarchy.org)), the inspiration behind this project, for his kind support of OmarchyTV, and for his MIT themes **[`jade-horse`](https://github.com/dhh/omarchy-jade-horse-theme)** and **[`year-of-the-horse`](https://github.com/dhh/omarchy-year-of-the-horse-theme)**. ❤️ OmarchyTV is an unofficial community project and is not affiliated with Omarchy.
- **Anderson Leite** ([@x_andersonleite](https://x.com/x_andersonleite) / [@anderson-leite](https://gitlab.com/anderson-leite)): Sharp AQUOS testing, Issue #3 / #4 / #5 reports, and MR !1.
- **Michael Pfeifer** ([@TheFifeDawg](https://x.com/TheFifeDawg)): Google TV testing, `setupwraith` Wi-Fi diagnosis, and Android 11+ `<queries>` fix.
- **[@ilafayajose](https://gitlab.com/ilafayajose)** and **@wielorzeczownik**: community bug reports and testing.

### Community contributors

Thanks to everyone who sent code, reported bugs and tested on their TVs:

- **@marsmensch**: Tizen and webOS fixes, offline mode, standalone Home Assistant grid, dock options and translations. **@tolixx**: Prometheus widget pack fix.
- **Grant Charge**: racing calendars, plane information and screensaver fixes. **Simon Loffler** ([@sighmon](https://x.com/sighmon)): SpaceX TV.
- **@Egly443**: [VIDAA port](https://github.com/piermark/omarchytv/issues/179). **@GrendelRTG**: Fire TV support.
- **@smeshny**, **@RuneStone0**, **@andersonleite**, **@chrisohearn**, **@tommygerry**, **@AGA-Imports**, **@ballrune**, **@mikegrayton**: subtitles, radio, aquarium, AI credits, performance and compatibility.
- **@OldJobobo**, **@fraction12**, **@jdtimothy**, **@Stargazer-ops**: Tizen and webOS improvements. **@maineref**, **@mrjbj**: widget and dashboard requests.
- Community testers are listed with their TVs under [Tested TVs](#tested-tvs). See the full list of [contributors on GitHub](https://github.com/piermark/omarchytv/graphs/contributors).

### Third-party software and artwork

- Inspired by **[tv-vibehack](https://github.com/Gathin23/tv-vibehack)** by Gathin (MIT).
- **Omarchy** by David Heinemeier Hansson and contributors ([github.com/basecamp/omarchy](https://github.com/basecamp/omarchy), MIT): logo, icon, theme palettes, wordmark backgrounds, plus **[`omarchy-jade-horse-theme`](https://github.com/dhh/omarchy-jade-horse-theme)** and **[`omarchy-year-of-the-horse-theme`](https://github.com/dhh/omarchy-year-of-the-horse-theme)** (MIT).
- **[`omarchy-hermarchy-theme`](https://github.com/archer-clawbot/omarchy-hermarchy-theme)** by Archer Clawbot (MIT).
- **[`omarchy-cumulus-theme`](https://github.com/erikrjohansson/omarchy-cumulus-theme)** by Erik Johansson ([@erikrjohansson](https://github.com/erikrjohansson)), MIT (c) 2026 Erik Johansson: palette, 4 wallpapers and the 4 matching animated intros.
- **[`omarchy-theme-tokyo-roadster`](https://github.com/tcballard/omarchy-theme-tokyo-roadster)** by Tom Ballard ([@tcballard](https://github.com/tcballard)), MIT (c) 2026 Tom Ballard: palette and 10 wallpapers. Wallpapers are Tom Ballard's work from his MIT repo.
- **Last Horizon `01-eyes-wide`** still and animated intro from [Omarchy's built-in Last Horizon theme](https://github.com/omacom/omarchy/tree/quattro/themes/last-horizon) (theme by HANCORE; intro added in basecamp/omarchy PR #9639). Original artwork by Erik Johansson ([@erikrjohansson](https://github.com/erikrjohansson)), included with his explicit permission (X, Oct 26, 2026); see [THIRD-PARTY.md](THIRD-PARTY.md).
- **[`last-horizon`](https://github.com/omacom/omarchy/tree/quattro/themes/last-horizon)** and **[`solitude`](https://github.com/omacom/omarchy/tree/quattro/themes/solitude)**, built-in Omarchy themes (omacom/omarchy, MIT) (MIT palettes + Omarchy wordmark 4K wallpapers).
- **[`starship`](https://github.com/omacom/omarchy/tree/quattro/themes/starship)**, built-in Omarchy theme (omacom/omarchy, MIT) (MIT palette + Omarchy wordmark 4K wallpaper).
- **"Liftoff Sunset"** (default Tokyo Night wallpaper) by **Tom Ballard** ([@tcballard](https://x.com/tcballard)), from
  [omarchy-theme-tokyo-liftoff](https://github.com/tcballard/omarchy-theme-tokyo-liftoff); original photograph SpaceX
  (public domain per author); included with the author's permission granted on X on Oct 22, 2026. Thank you, Tom!
- **OmaFire** by Wes Grimes ([@ncfrontiersman](https://x.com/ncfrontiersman), [wesleygrimes/omafire](https://github.com/wesleygrimes/omafire), MIT): `fire.js`, `sound.js`, `night.js`, the campsite image and the eight sound files, vendored unchanged (the scripts only wrapped) for the OmaFire animated wallpapers and their sound; the `campfire` theme's palette is sampled from his scene and its still wallpaper is a frame of his fire. The `campfire` theme for the Omarchy PC is in [piermark/omarchy-campfire-theme](https://github.com/piermark/omarchy-campfire-theme).
- **qrcode-generator 1.4.4** by Kazuhiko Arase ([kazuhikoarase/qrcode-generator](https://github.com/kazuhikoarase/qrcode-generator), MIT): `qrcode.js`, vendored unchanged, for the OmarchyTV QR codes (record sharing, boot, Live screensaver). "QR Code" is a registered trademark of DENSO WAVE INCORPORATED.
- **Omarchy animated theme loops** from [omacom/omarchy-themes-loops](https://github.com/omacom/omarchy-themes-loops) and the **Jade Horse "Carved Jade Horse" intro** from [omacom/omarchy-themes-intros](https://github.com/omacom/omarchy-themes-intros), MIT (c) David Heinemeier Hansson.
- **Tokyo Night liftoff intro**: downloaded on demand from the official [omacom/omarchy-themes-intros](https://github.com/omacom/omarchy-themes-intros) repository, pinned to a commit and verified with SHA-256. **Not redistributed by OmarchyTV.** Intro concept and editing by yamz8 (z8, PR #4), MIT; liftoff painting by Tom Ballard, included with permission; launch footage by SpaceX, not redistributed by OmarchyTV.
- **SpaceX TV** plugin based on Simon Loffler's ([@sighmon](https://x.com/sighmon)) MIT [omarchy-spacex-tv](https://github.com/sighmon/omarchy-spacex-tv). **Grok Bot companion** based on Tom Ballard's MIT [Agent Desktop](https://github.com/tcballard/omarchy-plugin-grokbot-desktop) (formerly Grok Bot Desktop Companion).
- **Omastorm** by Wes Grimes ([wesleygrimes/omastorm](https://github.com/wesleygrimes/omastorm), MIT): OmarchyTV shows your own Omastorm window from your PC.
- **Aquarium screensaver**: my personal homage to the 1990s demoscene and to Future Crew's *Second Reality* (1993). All of the code, graphics and audio are original. The fish-tank idea is inspired by [asciiquarium](https://robobunny.com/projects/asciiquarium/) by Kirk Baucom (GPL); no code or art from it was copied.
- **Omarchy 4.6** menu search tie-breaking (#21612 by David Heinemeier Hansson, MIT) and local/tailnet open-model design by Omarchy contributors (MIT).
- **tte.js** by Flavio Copes, **TerminalTextEffects** by ChrisBuilds, **ttfx** by 37signals/omacom (MIT).
- **Free My TV** contributors (MIT): on-device adb client port.
- **Cascadia Code / CaskaydiaMono** (Microsoft, SIL OFL 1.1) with Nerd Fonts patches (MIT).
- **AndroidX / Media3 ExoPlayer** (Apache 2.0).

Full list with sources, licences, modifications and licence texts: [THIRD-PARTY.md](THIRD-PARTY.md), [NOTICE](NOTICE), and [launcher/WALLPAPER-PROVENANCE.csv](launcher/WALLPAPER-PROVENANCE.csv).
Third-party wallpapers whose licence could not be verified are **not** included.

## Trademarks

Netflix, Prime Video, YouTube, Google, Android, Android TV, Google TV, Chromecast, Sony, BRAVIA, Sharp, AQUOS, X, Disney+, Spotify
and all other product names, logos and app icons are trademarks of their respective owners. They appear only to
identify apps installed on your TV; app icons are loaded from the TV and are not bundled. "Omarchy" and its logo
are the Omarchy project's branding. OmarchyTV is an unofficial fan project, not affiliated with or endorsed by any
of them.

## Support

OmarchyTV is free and MIT-licensed. If you find it useful and want to support development, you can [buy me a coffee](https://buymeacoffee.com/piermark) or sponsor me on [GitHub Sponsors](https://github.com/sponsors/piermark) — totally optional.

## License

MIT, see [LICENSE](LICENSE).
Copyright (c) 2026 Marco Porro ([x.com/MarcoPorro](https://x.com/MarcoPorro) · [www.marcoporro.it](https://www.marcoporro.it)).
