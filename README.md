<div align="center">

<img src="docs/icon.svg" width="160" alt="Lango X icon">

<br><br>

<img src="docs/title.svg" width="420" alt="Lango X">

### Search quietly. Leave nothing behind.

<a href="https://github.com/VisualC5x/Lango-X/releases/latest"><img src="https://img.shields.io/badge/download-latest-E8643C?style=for-the-badge&labelColor=555555&logo=github&logoColor=white" alt="download"></a>
<a href="https://github.com/VisualC5x/Lango-X/releases"><img src="https://img.shields.io/badge/releases-all-8A2BE2?style=for-the-badge&labelColor=555555&logo=git&logoColor=white" alt="releases"></a>
<a href="https://github.com/VisualC5x/Lango-X/issues"><img src="https://img.shields.io/badge/bug-report-D64545?style=for-the-badge&labelColor=555555&logo=github&logoColor=white" alt="bug"></a>

<a href="https://github.com/VisualC5x/Lango-X/actions"><img src="https://github.com/VisualC5x/Lango-X/actions/workflows/release.yml/badge.svg" alt="build status"></a>

<img src="https://img.shields.io/badge/version-v1.1.0-E8643C?style=for-the-badge&labelColor=555555" alt="version">
<img src="https://img.shields.io/badge/platform-Android%2064--bit-3FB911?style=for-the-badge&labelColor=555555&logo=android&logoColor=white" alt="platform">
<img src="https://img.shields.io/badge/language-Kotlin-8A2BE2?style=for-the-badge&labelColor=555555&logo=kotlin&logoColor=white" alt="language">

</div>

---

Lango X is a small private browser I am building for Android. It keeps no history, throws away cookies and cache when it closes, and lets you pick how your traffic leaves the phone. A Windows version is planned.

## <img src="docs/icons/search.svg" width="22" alt=""> Features

| | |
|---|---|
| **Search** | 19 engines plus your own, web / images / video / news, safe search off by default |
| **Tabs** | Multiple tabs, optional restore after closing |
| **Shortcuts** | Up to 10 sites on the start page |
| **Connections** | Direct, SOCKS5/HTTP proxy, VLESS, VMess, Trojan, Shadowsocks, Tor, Tor through a config |
| **Blocking** | Ads and trackers, third party cookies, WebRTC |
| **Lock** | Password, auto lock, growing delay after wrong tries |
| **Extras** | Floating window, optional notification, font choice |

## <img src="docs/icons/shield.svg" width="22" alt=""> Privacy and security

- No history is written. Leftover site data is deleted every time the app starts.
- If a proxy, config or Tor connection fails, pages do not load. Nothing falls back to your real connection.
- Configs, proxy address, shortcuts and saved tabs are encrypted with a key held by the Android Keystore.
- HTTPS only, tracking parameters removed, camera, microphone and location always refused.
- **New identity** closes all tabs, wipes site data and restarts the tunnel.

## <img src="docs/icons/file-code.svg" width="22" alt=""> Code tour

| File | What lives there |
|---|---|
| [`App.kt`](app/src/main/java/com/visualc5x/langox/App.kt) | Settings, encryption, password, search engines |
| [`Net.kt`](app/src/main/java/com/visualc5x/langox/Net.kt) | Proxy rules, Xray, Tor, link parsing |
| [`Web.kt`](app/src/main/java/com/visualc5x/langox/Web.kt) | WebView hardening and the blocker |
| [`MainActivity.kt`](app/src/main/java/com/visualc5x/langox/MainActivity.kt) | Tabs, start page, lock screen, menu |
| [`FloatService.kt`](app/src/main/java/com/visualc5x/langox/FloatService.kt) | The floating window |

## <img src="docs/icons/lock.svg" width="22" alt=""> Sensitive parts

These are the places I would review twice before changing anything.

**Fail closed.** If a tunnel cannot start, traffic is pointed at a dead port.

```kotlin
} catch (e: Exception) {
    error = e.message ?: "..."
    route(9) // dead port: block instead of leaking
}
```

**Wait for the proxy.** A page only loads once the rule is in force.

```kotlin
fun whenReady(action: () -> Unit) { if (ready) action() else pending.add(action) }
```

**Start clean.** Even if the system killed the app, old site data goes away.

```kotlin
java.io.File(applicationInfo.dataDir, "app_webview").deleteRecursively()
cacheDir.deleteRecursively()
```

**Passwords are never stored.** Only a salted PBKDF2 hash is kept.

```kotlin
val spec = PBEKeySpec(pass.toCharArray(), salt, 120_000, 256)
```

## <img src="docs/icons/triangle-alert.svg" width="22" alt=""> Security warnings

> [!WARNING]
> Lango X is **not** Tor Browser. Sites can still fingerprint you in ways it does not cover. Do not rely on it if your safety depends on anonymity.

> [!IMPORTANT]
> Forgot the password? Uninstall the app. Everything it stored is gone, and there is no recovery.

- Some settings are kept on the device (switches, configs, shortcuts). Turning on tab restore also saves tab addresses.
- A VPN or config owner can see where you connect.
- Signing in to a website tells that website who you are.
- Builds currently use a temporary signing key unless the repository secrets are set.

## <img src="docs/icons/download.svg" width="22" alt=""> Install

1. Download the APK from the [latest release](https://github.com/VisualC5x/Lango-X/releases/latest).
2. Allow installing from your browser or file manager.
3. Android 8 or newer, 64-bit ARM.

Upgrading from a build signed with another key needs an uninstall first.

## <img src="docs/icons/code.svg" width="22" alt=""> Release a new version

Change `VERSION`, add a section to `CHANGELOG.md`, push to `main`. GitHub Actions builds and publishes the APK.

For a stable signing key, set the secrets `KEYSTORE_B64`, `KEYSTORE_PASSWORD` and `KEY_ALIAS`.

<sub>Icons from Lucide (ISC). Fonts: Chakra Petch, Vazirmatn, JetBrains Mono, IBM Plex Mono (OFL).</sub>
