<div align="center">

<img src="docs/banner-motion.gif" width="100%" alt="Lango X (Super Private Browser)">

### Search everything. Leave nothing behind.

<a href="https://github.com/VisualC5x/Lango-X/releases/latest"><img height="30" src="https://img.shields.io/badge/download-latest-E8643C?style=plastic&logo=github&logoColor=white" alt="download"></a>
<a href="https://github.com/VisualC5x/Lango-X/releases"><img height="30" src="https://img.shields.io/badge/releases-all-8A2BE2?style=plastic&logo=git&logoColor=white" alt="releases"></a>
<a href="https://github.com/VisualC5x/Lango-X"><img height="30" src="https://img.shields.io/badge/github-repo-0079C1?style=plastic&logo=github&logoColor=white" alt="github"></a>
<a href="https://github.com/VisualC5x/Lango-X/issues"><img height="30" src="https://img.shields.io/badge/bug-report-D64545?style=plastic&logo=github&logoColor=white" alt="bug"></a>

<a href="https://github.com/VisualC5x/Lango-X/actions"><img height="30" src="https://img.shields.io/github/actions/workflow/status/VisualC5x/Lango-X/release.yml?style=plastic&logo=githubactions&logoColor=white&label=Build" alt="Build"></a>
<a href="https://github.com/VisualC5x/Lango-X/releases"><img height="30" src="https://img.shields.io/badge/Release-v1.8.2-E8643C?style=plastic" alt="Release"></a>
<img height="30" src="https://img.shields.io/badge/Engines-36-8A2BE2?style=plastic&logo=duckduckgo&logoColor=white" alt="Engines">
<img height="30" src="https://img.shields.io/badge/Connections-VLESS%20%7C%20Tor%20%7C%20Proxy-0079C1?style=plastic&logo=torproject&logoColor=white" alt="Connections">

<img height="30" src="https://img.shields.io/badge/Version-v1.8.2-E8643C?style=plastic" alt="Version">
<img height="30" src="https://img.shields.io/badge/Language-Kotlin-8A2BE2?style=plastic&logo=kotlin&logoColor=white" alt="Language">
<img height="30" src="https://img.shields.io/badge/Platforms-Android64-3FB911?style=plastic&logo=android&logoColor=white" alt="Platforms">

<img height="30" src="https://img.shields.io/badge/Min_SDK-26-555555?style=plastic&logo=android&logoColor=white" alt="Min_SDK">
<img height="30" src="https://img.shields.io/badge/Xray-core-0079C1?style=plastic&logo=v2ray&logoColor=white" alt="Xray">
<img height="30" src="https://img.shields.io/badge/History-none-D64545?style=plastic" alt="History">
<img height="30" src="https://img.shields.io/badge/Ads-blocked-E8643C?style=plastic&logo=adblockplus&logoColor=white" alt="Ads">
<img height="30" src="https://img.shields.io/badge/Keyboard-incognito-8A2BE2?style=plastic" alt="Keyboard">
<img height="30" src="https://img.shields.io/badge/Encryption-AES--256--GCM-3FB911?style=plastic&logo=letsencrypt&logoColor=white" alt="Encryption">

</div>

---

Lango X is a full private browser for Android. It keeps no history, wipes cookies and cache, routes traffic through the tunnel you choose and locks behind your password.

## <img src="docs/icons/search.svg" width="22" alt=""> Browsing

| | |
|---|---|
| <img src="docs/icons/search.svg" width="18" alt=""> **Search** | 36 engines: Lango, Google, Brave, Bing, DuckDuckGo, Yahoo, Yandex, Startpage, Qwant, Ecosia, Mojeek, Swisscows, MetaGer, Baidu, Naver, Seznam, Ask, Wikipedia, YouTube, GitHub, Spotify, SoundCloud, Reddit, Stack Overflow, GitLab, npm, PyPI, Google Play, Steam, IMDb, Pinterest, Twitch, X, Amazon, eBay, Aparat, plus your own, 20 search types, two can be combined |
| <img src="docs/icons/globe.svg" width="18" alt=""> **Tabs** | Multiple tabs with optional restore |
| <img src="docs/icons/bookmark-plus.svg" width="18" alt=""> **Shortcuts** | Up to 10 sites on the home page |
| <img src="docs/icons/picture-in-picture-2.svg" width="18" alt=""> **Floating window** | Keep browsing over other apps |

## <img src="docs/icons/route.svg" width="22" alt=""> Connections

| | |
|---|---|
| <img src="docs/icons/network.svg" width="18" alt=""> **Proxy** | SOCKS5 and HTTP, with login |
| <img src="docs/icons/shield.svg" width="18" alt=""> **Configs** | VLESS, VMess, Trojan, Shadowsocks |
| <img src="docs/icons/globe.svg" width="18" alt=""> **Tor** | Built in, optionally through your config |

## <img src="docs/icons/shield.svg" width="22" alt=""> Privacy and security

| | |
|---|---|
| <img src="docs/icons/eraser.svg" width="18" alt=""> **No history** | Site data is wiped on close and on every start |
| <img src="docs/icons/lock.svg" width="18" alt=""> **HTTPS only** | Tracking parameters are removed |
| <img src="docs/icons/fingerprint.svg" width="18" alt=""> **Anti fingerprinting** | WebRTC off, common device values |
| <img src="docs/icons/camera-off.svg" width="18" alt=""> **Permissions** | Camera, microphone and location are refused |
| <img src="docs/icons/key.svg" width="18" alt=""> **Encryption** | Configs, proxy, shortcuts and tabs use the Android Keystore |
| <img src="docs/icons/user-x.svg" width="18" alt=""> **New identity** | Closes tabs, wipes data, restarts the tunnel |

## <img src="docs/icons/file-code.svg" width="22" alt=""> Code tour

| File | What lives there |
|---|---|
| [`MainActivity.kt`](app/src/main/java/com/visualc5x/langox/MainActivity.kt) | Home page, tabs, lock screen |
| [`Kit.kt`](app/src/main/java/com/visualc5x/langox/Kit.kt) | Panels, lists, switches, animations |
| [`Settings.kt`](app/src/main/java/com/visualc5x/langox/Settings.kt) | Settings panel |
| [`Net.kt`](app/src/main/java/com/visualc5x/langox/Net.kt) | Proxy rules, Xray, Tor, link parsing |
| [`Web.kt`](app/src/main/java/com/visualc5x/langox/Web.kt) | WebView hardening and blocker |
| [`Media.kt`](app/src/main/java/com/visualc5x/langox/Media.kt) | Download, copy and share |
| [`FloatService.kt`](app/src/main/java/com/visualc5x/langox/FloatService.kt) | Floating window |
| [`Suggest.kt`](app/src/main/java/com/visualc5x/langox/Suggest.kt) | Offline suggestions |
| [`App.kt`](app/src/main/java/com/visualc5x/langox/App.kt) | Storage, encryption, search engines |

## <img src="docs/icons/lock.svg" width="22" alt=""> Sensitive parts

**Fail closed: a broken tunnel never falls back to your real connection**

```kotlin
} catch (e: Exception) {
    error = e.message ?: "Connection error"
    route(9)
}
```

**Pages wait until the proxy rule is active**

```kotlin
fun whenReady(action: () -> Unit) { if (ready) action() else pending.add(action) }
```

**Every start is clean**

```kotlin
java.io.File(applicationInfo.dataDir, "app_webview").deleteRecursively()
cacheDir.deleteRecursively()
```

**Only a salted password hash is stored**

```kotlin
val spec = PBEKeySpec(pass.toCharArray(), salt, 120_000, 256)
```

## <img src="docs/icons/list.svg" width="22" alt=""> Project files

```text
Lango-X
├── app/src/main/java        Kotlin source
├── app/src/main/res         icons and theme
├── app/src/main/assets      fonts
├── docs                     banner and icons
├── .github/workflows        build and release
├── CHANGELOG.md
└── VERSION
```

## <img src="docs/icons/download.svg" width="22" alt=""> Releases

| Version | Highlights | File |
|---|---|---|
| **1.8.2** | Permanent signing key | [APK](https://github.com/VisualC5x/Lango-X/releases/tag/v1.8.2) |
| 1.8.1 | Lango theme fixes | [APK](https://github.com/VisualC5x/Lango-X/releases/tag/v1.8.1) |
| 1.8.0 | Removed Did you mean | [APK](https://github.com/VisualC5x/Lango-X/releases/tag/v1.8.0) |
| 1.7.0 | All as default, themed Lango engine | [APK](https://github.com/VisualC5x/Lango-X/releases/tag/v1.7.0) |
| 1.6.0 | 36 search engines, better buttons, screenshot switch | [APK](https://github.com/VisualC5x/Lango-X/releases/tag/v1.6.0) |
| 1.5.1 | Release links, new banner | [APK](https://github.com/VisualC5x/Lango-X/releases/tag/v1.5.1) |
| 1.5.0 | In-app updates | [APK](https://github.com/VisualC5x/Lango-X/releases/tag/v1.5.0) |
| 1.4.1 | Icon fix | [APK](https://github.com/VisualC5x/Lango-X/releases/tag/v1.4.1) |
| 1.4.0 | Search types, new top bar and search page | [APK](https://github.com/VisualC5x/Lango-X/releases/tag/v1.4.0) |
| 1.3.0 | Long press menu, GIF label, error page, engine icons | [APK](https://github.com/VisualC5x/Lango-X/releases/tag/v1.3.0) |
| 1.2.0 | English interface, new home, panels and logo | [APK](https://github.com/VisualC5x/Lango-X/releases/tag/v1.2.0) |
| 1.1.0 | Security hardening | [APK](https://github.com/VisualC5x/Lango-X/releases/tag/v1.1.0) |
| 1.0.0 | First release | [APK](https://github.com/VisualC5x/Lango-X/releases/tag/v1.0.0) |

## <img src="docs/icons/triangle-alert.svg" width="22" alt=""> Security warnings

> [!WARNING]
> Lango X is **not** Tor Browser. Sites can still fingerprint you in ways it does not cover.

> [!IMPORTANT]
> Forgot the password? Uninstall the app. There is no recovery.

> [!CAUTION]
> Settings, configs and shortcuts stay on the device. Tab restore also saves tab addresses. Signing in to a site identifies you to that site.

## <img src="docs/icons/shield-check.svg" width="22" alt=""> Install

<div align="center">

<a href="https://github.com/VisualC5x/Lango-X/releases/latest"><img height="40" src="https://img.shields.io/badge/download-LangoX.apk-E8643C?style=plastic&logo=android&logoColor=white" alt="download"></a>

</div>

Android 8 or newer, 64-bit ARM. If an older build is installed, uninstall it first.

<sub>Icons: Lucide (ISC). Word list: FrequencyWords (CC BY-SA 4.0). Fonts: Chakra Petch, Vazirmatn, JetBrains Mono, IBM Plex Mono (OFL).</sub>
