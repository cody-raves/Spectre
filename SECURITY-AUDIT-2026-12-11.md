# Spectre Client — independent security audit

Audit date: **2026-12-11**. Source revision: `d5a7dd3` plus the changes listed under
"Cleanup report". Target: `Spectre-26.2` (`0.9.1+mc26.2`, Minecraft 26.2, Fabric).

This is a second, independent static review. It does not reuse the conclusions of
[`SECURITY-REPORT.md`](SECURITY-REPORT.md); it re-derives them from the source.

## Overall verdict

**MOSTLY SAFE.** No malware, backdoor, credential stealer, hidden update channel,
or unauthorized data transmission was found. Two local-storage weaknesses remain:
saved account tokens and proxy passwords are stored as plaintext JSON. Owner-only
file permissions now reduce that exposure. The client is a cheat/utility client, so
its gameplay modules are intentionally powerful, but they act through normal game
actions and do not touch account data.

## Scope and method

Reviewed: all 640 Java sources under `Spectre-26.2/src` (main, smokeTest, atlasTest),
`build.gradle`, `settings.gradle`, `gradle.properties`, `build.ps1`, `tools/*.py`,
`docs/`, the mixin and access-widener configs, every resource asset, and the packaged
JAR. No real credentials or private configuration files were read. No payload was
downloaded or executed. No authenticated traffic capture was performed.

Searches covered: process execution, class loading, reflection, native loading,
serialization, script engines, HTTP clients and raw sockets, webhooks and Discord,
Base64/compression, clipboard, screenshots, key logging, device fingerprinting,
environment access, file reads and writes, startup hooks, threads, and hidden chat.

## Threat findings

| ID | Severity | Finding | Evidence | Confidence |
| --- | --- | --- | --- | --- |
| A1 | MEDIUM | Account tokens (Microsoft refresh tokens, session access tokens) are stored in plaintext in `config/spectre/accounts.json`. | `Accounts.java:418` writes `token`; `Accounts.read` loads it. | High |
| A2 | MEDIUM | Proxy passwords are stored in plaintext in `config/spectre/proxies.json`. | `Proxies.java:370` writes `password`. | High |
| A3 | LOW | Online lyrics are enabled by default and send track/artist/album/duration to `https://lrclib.net/` while the media HUD is showing lyrics. | `LyricsService.java:50`, `SpotifyHudModule.java:55`. | High |
| A4 | LOW | The media player embeds a Chromium runtime (JCEF) that can keep cookies/cache, and a Maven-hosted runtime (mcef) can be downloaded when required. | `media/MediaPlayer.java`, `MediaRuntime`, `build.gradle`. | High |
| A5 | LOW | One dependency comes from a third-party Maven host (`maven.dimaskama.net`, group-restricted `net.dimaskama`), and there is no Gradle dependency-verification metadata. | `Spectre-26.2/build.gradle`. | High |
| A6 | INFO | `ShareDictionary` still contains the words `discord-presence`, `webhook-url`. They are frozen compression tokens for old shared profiles; nothing reads them to connect anywhere. | `config/ShareDictionary.java`, locked by `tools/verify-release.py`. | High |
| A7 | INFO | `SpamModule` and `ChatMacroModule` send chat text. The text is user-configured. | `SpamModule.java:172-174`, `ChatMacroModule.java:119-121`. | High |
| A8 | INFO | `PlayerDetectionModule` can send an in-game `/pay` command ("Panic Pay", default off). This is a game action, not a transfer of local data. | `PlayerDetectionModule`. | High |
| A9 | INFO | JNA is used for Windows-only overlay and now-playing window access. No screenshot or keystroke capture was found. | `noinvleak/OverlayWindow.java`, `spotify/*`. | High |

### Checked and not found

- **Code execution / persistence:** no `Runtime.exec`, `ProcessBuilder` (outside an
  opt-in smoke-test recorder that runs `ffmpeg`), no `URLClassLoader`, no
  `defineClass`, no `Unsafe`, no `System.load`, no auto-start entries.
- **Network:** the only endpoints in compiled classes are Mojang/Microsoft/Xbox
  authentication, `api.mojang.com` and `sessionserver.mojang.com` for skins,
  `lrclib.net` for lyrics, and `youtube.com` / `soundcloud.com` for the media player.
  No webhook, Discord, Telegram, pastebin, or unknown host appears.
- **Exfiltration:** no token, clipboard, or player data is sent to any non-Mojang
  endpoint. `GameSession.apply` passes the access token to Mojang's friends service,
  which is the normal use of that library (the scanner flag on `getAccessToken` is a
  false positive).
- **Clipboard / input:** the clipboard is read only when the user imports a profile,
  proxy list, or theme, and written only when the user exports one.
- **Obfuscation:** no encoded payloads, no reflection-driven string decoding. The only
  `setAccessible` is on a vanilla field in the local ore scanner.
- **Packaging:** no `.dll`, `.so`, `.exe`, script, or nested JAR is hidden in
  resources. PNG files have no data after `IEND`. `.anc` files are the documented
  character geometry format. The built JAR contains only the declared bundled
  libraries (imgui natives, mcef, netty SOCKS/proxy).
- **Build:** `build.ps1` downloads Gradle 9.5.1 over HTTPS and verifies its SHA-256.
  Gradle tasks only compile, transform resources, and package; none execute downloaded
  code at build time. The opt-in smoke/demo sources are excluded from the normal JAR
  (confirmed against the built artifact).

## Cleanup report

| Change | File | Reason |
| --- | --- | --- |
| New helper that sets owner-only permissions (`rw-------` files, `rwx------` folders), with a POSIX path and a portable fallback | `Spectre-26.2/src/main/java/net/spectre/client/util/FilePrivacy.java` | Reduce exposure of token/password files to other local users |
| Apply it on load and after each save of the account list | `account/Accounts.java:326,441-442` | Finding A1 |
| Apply it on load and after each save of the proxy list | `proxy/Proxies.java:289,398-399` | Finding A2 |
| Document the permission change | `SECURITY-REPORT.md` | Keep the public report accurate |
| This report | `SECURITY-AUDIT-2026-12-11.md` | Audit deliverable |

No modules, dependencies, assets, or build tasks were removed. Nothing malicious was
found to remove. No encryption was added for the token files: a key stored beside the
file would not add real protection, and an OS-keychain integration would add a
dependency and a failure path. That trade-off is deliberately left as a documented
residual risk.

## Compatibility report

- **Build:** `gradle :Spectre-26.2:build` — **BUILD SUCCESSFUL** with Temurin JDK 25
  and Gradle 9.5.1, before and after the changes.
- **Tests:** the project has no JUnit tests; `test` is `NO-SOURCE`. The opt-in
  smoke-test initializers need a real Minecraft run and were not launched here.
- **Packaging check:** `tools/verify-release.py` passes all nine checks on the rebuilt
  JAR.
- **Modules, GUI, HUD, keybinds, config, commands:** untouched.
- **Authentication and multiplayer:** untouched. Account switching, Microsoft device
  sign-in, session-token sign-in, and proxy routing still compile and are unchanged.
- **Runtime behavior:** not launched in a game client, so gameplay and rendering were
  not observed. Only compilation and packaging were verified.

## Future readiness for Minecraft 1.21.11

The port was deliberately not started. Notes for that later task:

- Version pins live in `gradle.properties`-adjacent `build.gradle`, `fabric.mod.json`,
  and the README; they are the first files to change.
- The 148 mixin entries in `spectre.mixins.json` are the main risk; each targets a
  vanilla class that may move. `defaultRequire: 1` makes a missing target fail loudly
  instead of silently, which is good.
- `spectre.accesswidener` names two vanilla members and will need re-checking.
- The bundled `mcef-modern` and `imgui-java` versions must match a 1.21.11 build.
- No code in this audit hard-codes the 26.2 version, so the cleanup does not make the
  port harder.

## Security assessment

- **Network:** minimal and explainable. Authentication to Microsoft/Mojang, skins,
  lyrics (opt-out), and user-opened media pages. No hidden channels.
- **Privacy:** gameplay features read world and player data locally and do not upload
  it. The two plaintext credential files are the main privacy weakness; permissions
  are now restrictive.
- **Dependencies:** all declared. One third-party Maven host and no checksum lock file
  are the residual supply-chain risk; a future improvement is Gradle dependency
  verification with pinned hashes.
- **Runtime:** no remote code loading, no reflection-driven execution, no persistence.
- **Remaining attack surface:** installed third-party addons (Fabric entrypoint
  `spectre`), the embedded browser, and bundled native libraries. None are
  first-party malicious code, but none were audited at the binary level.

## Confidence and residual risk

Confidence that **no first-party malicious code remains in this repository**: high for
the reviewed source and for the packaging checks, because every network call site and
every execution path was traced. It is not absolute: no runtime traffic capture, no
bytecode decompilation of the bundled third-party JARs, and no decompilation of the
JARs downloaded by Loom were performed.

Residual risk is **low but non-zero**, driven by: plaintext credential storage that
relies on file permissions, third-party bundled native code, the embedded browser, and
the absence of a dependency checksum lock. This report does not claim the client is
100% malware-free.
