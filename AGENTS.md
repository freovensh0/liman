# AGENTS.md

## Project

LIMAN is a local-first device console for Android, Windows and Linux. It pairs companion
devices over an existing Tailscale network for manual clipboard/image and file transfer plus
in-app terminal commands (no SSH setup required), and connects to SSH targets for SFTP/terminal
and OpenCode web URLs. Kotlin Multiplatform + Compose Multiplatform; Room, Koin, Ktor; Gradle
9.7.1, Kotlin 2.4.0, AGP 9.4.0, JDK 21.

Read `docs/plan.md` before starting work. Product copy and docs are Turkish; code identifiers,
comments and commit messages are English.

## Commands

Local toolchain in this environment:

```bash
export JAVA_HOME=/home/deploy/opt/jdk21
export ANDROID_HOME=/home/deploy/opt/android-sdk
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"
```

- Build shared + Android debug APK: `./gradlew :app:assembleDebug`
- Compile desktop: `./gradlew :shared:compileKotlinDesktop`
- Test: `./gradlew :shared:desktopTest`
- Test one: `./gradlew :shared:desktopTest --tests "dev.freovensh0.liman.SomeTest"`
- Run desktop: `./gradlew :shared:run`
- Repo discipline scan: `python3 scripts/check_change.py`

Builds in CI are the source of truth; `main` must stay green.

## Layout

- `app/`: thin Android application shell (`dev.freovensh0.liman.app`).
- `shared/src/commonMain/kotlin/dev/freovensh0/liman/`: domain, data, protocol, presentation, UI.
- `shared/src/jvmSharedMain/`: JVM-shared code for Android and desktop (Ktor node, SSH/SFTP).
- `shared/src/androidMain/`, `desktopMain/`: platform actuals and entry points.
- `companion/`: protocol DTOs and `CompanionController` contract in commonMain; embedded
  Ktor server, client, `CompanionShells` (`/api/v1/shell`) and `companionModule` in
  jvmSharedMain. Registered in both entry points. Companion terminal commands are
  token-authenticated; SSH targets keep using `~/.ssh` defaults.
- `ssh/`: JSch connection/shell/SFTP primitives in jvmSharedMain, `JschSshService`, and
  terminal/SFTP screens under `presentation/ssh` (the shared terminal screen serves both
  companion shell and SSH sessions).
- `platform/`: expect actuals (`PlatformUi.kt`, including `PlatformBackHandler`, Tailscale status
  probe and Android Tailscale launch, biometric unlock, secret hashing, local notifications,
  desktop autostart) and per-platform `PlatformInfo`, `ClipboardAccess`, `FileStore` modules.
  Android share intents are copied to cache in `AndroidShareInbox` (`ACTION_SEND`, `*/*`) and
  handled by `presentation/share`. Android WebView uses `AndroidView`; desktop WebView uses
  KCEF via `compose-webview-multiplatform` (jogamp Maven repo in `settings.gradle.kts`,
  runtime downloaded on first use to `~/.liman/cef-bundle`, `--add-opens` flags in
  `shared/build.gradle.kts`). Desktop QR panel is a manual-entry fallback.
- `presentation/lock`, `presentation/settings`, `presentation/share`: optional PIN/biometric
  lock, settings (lock + desktop autostart), and Android share-target device picker.
- `docs/plan.md`: scope, architecture, protocol, phases, repo/release policy.
- `.github/workflows/`: CI builds and artifact uploads only.

## Code style

- English identifiers and comments; Turkish user-facing copy.
- Comments explain why only. No decorative emoji, no commented-out code, no TODO markers.
- Follow `akici-uygulama`: Room + `Flow` reads, `suspend` writes, IO dispatcher for DB/network/files,
  immutable UI state, stable `LazyColumn` keys, streaming file transfers.
- Follow `quiet-instrument-ui`: monochrome opaque controls, hairline grid, inline SVG icons,
  real states, no gradients or shadows on controls.
- New DAO queries take `scopeId = ScopeIds.LOCAL`; soft-delete with `isDeleted` and `updatedAt`.
- New feature code goes in `presentation/<feature>` with a ViewModel + composable screen; shared
  pieces live under `ui/`. Seed reference files: `ui/theme/LimanTheme.kt`, `ui/components/LimanButton.kt`.

## Boundaries

- Never commit: build output, local env files, keystores, `local.properties`.
- Never create GitHub releases/tags automatically; CI only uploads workflow artifacts.
- Never put product name/logo in repeated chrome; no emoji in UI or docs.
- Do not add a new dependency or architectural layer without stating the reason.

## Commits

`type(scope): imperative summary`, lowercase, imperative, max 72 chars, no trailing period.
Non-trivial changes include a body explaining why. One coherent change per commit.

## Docs

Update this file and the affected docs in the same change when commands, config, architecture,
behavior or conventions change.
