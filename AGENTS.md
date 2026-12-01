# Coon

Companion app for the Geely Coolray 2026 head unit (IHU689G — Android 9 / API 28, Flyme Auto, fixed 1920×1080 landscape screen, density 160). Single Gradle module `:app`, Kotlin, package `app.coon`. The only target device is the head unit; there is no phone variant. Vietnamese is the language of all docs; code identifiers are English.

## Rules (MUST)

- In Kotlin, prioritize speed and resource optimization; keep code concise—readability is not a priority.
- `./gradlew check` green before every commit (ADR-0010: ktlint + detekt + lint + unit tests).
- Before committing any feature that runs on the IHU689G, review the diff against `docs/code-review-checklist.md`; P0 items block the commit.
- Release APKs must be platform-signed (`scripts/build.sh` handles this); never install unsigned Gradle output and never use `installRelease`/`installDebug`.

## Commands

| Task | Command |
|---|---|
| Quality gate | `./gradlew check` |
| Build + platform-sign | `sh scripts/build.sh [release\|debug]` → `build/outputs/apk/platform/<variant>/Coon.apk` |
| Build, sign, install, launch on emulator | `sh scripts/run.sh` |
| Emulator lifecycle | `cd ~/code/IHU689G-emulator && ./run.sh [--no-open\|--cocoa\|--stop\|--status]` |
| Install on HU | `adb -s "$ANDROID_SERIAL" install -r -g build/outputs/apk/platform/release/Coon.apk` then `adb ... shell am start -n app.coon/.MainActivity` |

Surprises around these:

- `scripts/sign.sh` needs `ANDROID_HOME`/`ANDROID_SDK_ROOT` and platform keys in `COON_PLATFORM_KEYS_DIR` (default `../coolray-lab/projects/usb-upgrade/keys`, a sibling repo): `platform.pk8` + `aosp_platform.x509.pem`. Keys are never copied into this repo.
- The test emulator (when no real HU) is the sibling repo `/Users/lucle/code/IHU689G-emulator` (override `COON_EMULATOR_HOME`): QEMU + HVF booting the real Flyme Auto firmware dumped from the car. `./run.sh` boots in ~60–120 s, serves VNC 127.0.0.1:5901 (password `ihuemu`) and root adb on `127.0.0.1:5555` (no auth), applies a parked-car VHAL baseline at boot; its raw disk persists across reboots and only one guest may run at a time. Performance gates still require the real HU.
- Moving between the old private-signature build and the current shared-UID build needs uninstall + reinstall with owner confirmation; scripts never uninstall or wipe data (ADR-0021).

### ADB device usage (MUST)

- Trước mọi thao tác ADB (debug, install, shell, logcat), luôn chạy `adb devices -l` để xem thiết bị đang kết nối. Không bao giờ tự ý kết nối mới.
- Ưu tiên thứ tự: **HU thật** trước, rồi **QEMU emulator** (`127.0.0.1:5555`).
- Không tự ý chạy `adb connect` tới HU thật hay khởi động/kết nối QEMU. Nếu cần một thiết bị chưa online, phải hỏi chủ repo và được chấp nhận rõ ràng trước khi thực hiện.
- Khi có nhiều device, luôn dùng `adb -s <serial>` để nhắm đúng thiết bị; không ghi serial/IP vào tài liệu hay evidence.

## Hard platform constraints

These are behavioral, not stylistic — a diff that violates them ships broken:

- **No AndroidX, direct or transitive** (ADR-0020): no Compose, Material3, Navigation, Hilt, Coil, DataStore, Room, or coroutines/Flow runtime. UI is `android.app.Activity` + framework Views built in Kotlin code (custom `ViewGroup`s and drawing; the repo currently has no `res/layout/`). Only declared dependency is JUnit for tests. Check the dependency graph and final APK, not just direct declarations.
- **Pinned platform** (ADR-0001): `minSdk = targetSdk = 28`, ABI `arm64-v8a` only, no API-level branches or version guards — code targets exactly this firmware. `android.car` is an optional `uses-library`.
- **System identity** (ADR-0021): `sharedUserId="android.uid.system"`, installed as a system app at `/system/app/Coon/Coon.apk`. Never rename the package.
- **Permissions are pre-granted** (ADR-0022, spec at `.scratch/system-permissions/spec.md`): the platform auto-grants every declared permission to a UID-1000 app. Never write `requestPermissions`, permission dialogs, or "asked once" state; `checkSelfPermission` is only for graceful degradation. Dev and HU installs use `install -r -g`.
- **Performance reality** (ADR-0008, `docs/architecture.md` §2/§7): JIT is off on the HU, Dalvik heap growth limit 384 MB, the car cuts power with no callbacks (process death is routine), and Coon works only in the foreground. Release-gate median cold start ≤350 ms measured on the real HU. Every new dependency must justify its MB and cold-start cost; versions live only in `gradle/libs.versions.toml`.
- **Code standard**: `docs/architecture.md` is the single source for where code goes, feature anatomy, state/event lifecycle, naming, and release gates. Priority when documents disagree: `docs/adr/` → `docs/architecture.md` → the generic `android-kotlin` skill. Stale ADRs are marked as replaced inside `docs/architecture.md` §11.

## Code organization

- Package-by-feature: `app.coon/app/` (shell: `AppContainer`, `CoonNavigation`, `CoonStage`, `CoonRail`, `HomeSession`), `app.coon/core/` (designsystem tokens, `core/ui`, `core/data`, `core/vehicle`, `core/weather`, `core/connectivity`), `app.coon/feature/<name>/` (currently `home`, `hub`, `settings`).
- A feature is a combination of building blocks, no fixed template (ADR-0007): `ui/XScreen.kt`, `ui/XStateHolder.kt` (+ `XUiState`/`XEvent` in the same file), `data/XRepository.kt` (interface + Impl together), `data/datasource/{local,remote,system}/`, `domain/XxxUseCase.kt`, `navigation/XNavigation.kt`. Start from the smallest set; add blocks only with a real reason.
- `core/` accepts code only when ≥2 features use it. `StateHolderCore`/`EventQueue` live in `core/ui`; `core/vehicle` owns the single shared CarService connection (ADR-0026); `core/weather` and `core/connectivity` are shared by home and the shell status bar. Features never import other features — cross-feature navigation goes through `coon://` deep links.
- DI is manual: `AppContainer` owns dependencies with `lazy` creation; the shell constructs StateHolders and wires listeners. No service locator.
- Day/night palette and dimensions are tokens in `core/designsystem/CoonTokens.kt`; UI work must follow the `coon-ui-design` skill (≥72 dp targets, ≥20 sp text, day/night mandatory, landscape only).
- ktlint `function-naming` is disabled in `.editorconfig` (UseCases use `operator fun invoke(...)`).

## Testing

- JUnit4, pure JVM, hand-written fakes over mock frameworks (mocks only to verify a specific interaction). No Android runtime needed.
- Mandatory coverage: StateHolders (state, listeners, event queue, lifecycle/late-result guards), datasource mappings, business rules. `*CharacterizationTest` files pin current behavior — update expectations deliberately, not silently.
- `src/main` chỉ dùng datasource thật của HU, không có nhánh thay datasource theo emulator. Fake kiểm thử đặt tại `src/test`; prototype giao diện đặt tại `prototype/`. Build/emulator không thay thế nghiệm thu visual, lifecycle và hiệu năng trên HU thật.

## Gotchas

- System owns theme/paint mode (ADR-0019): no in-app persistence or re-derivation; render only modes the system confirmed. Selected mode comes from a vendor Car property; effective palette from Android configuration.
- Density is 160 → 1 dp = 1 px. Full-screen assets go in `drawable-nodpi` at native 1920×1080; icons are VectorDrawables, never PNG.
- Device locale is `zh-CN`, timezone Asia/Shanghai; format time/date in-app, don't trust the system clock.
- Android 9 blocks cleartext HTTP by default at targetSdk 28.
- `scripts/run.sh` blocks until the emulator boots (timeout via `COON_BOOT_TIMEOUT`, default 300 s).

## Documentation map

| Doc | Use |
|---|---|
| `docs/architecture.md` | Code standard: structure, blocks, state/lifecycle, perf rules, gates. Read before writing any Kotlin. |
| `docs/adr/0001`–`0021` | Why the big decisions were made; ADRs win over everything else. |
| `GLOSSARY.md` | Canonical domain vocabulary (HU, Rail, Hub, Panel gốc, Chế độ lái…). Use these terms; don't invent synonyms. |
| `docs/IHU689G.md` | Full hardware/firmware spec of the head unit. |
| `docs/emulator-IHU689G.md` | QEMU emulator (real firmware) reference and verification protocol. |
| `docs/code-review-checklist.md` | Pre-commit review checklist (P0 blocks). |
| `docs/platform-install-verification.md`, `docs/theme-integration-verification.md` | Latest on-device verification state. |

## Agent workflow

### Issue tracker

Issues and specs are local markdown under `.scratch/<feature-slug>/` (`spec.md`, `issues/NN-<slug>.md`, `Status:` triage line). See `docs/agents/issue-tracker.md`.

### Triage labels

The five canonical labels are used as-is: `needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`. See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: `GLOSSARY.md` + `docs/adr/` at the repo root. Read before exploring; if they contradict your plan, surface the conflict instead of overriding. See `docs/agents/domain.md`.

## prototype/

`prototype/` is a throwaway Bun + React + Tailwind sandbox (dev server on port 5200, already running — don't start it) used to answer design questions before touching Android. It has its own `AGENTS.md`; its conventions (Tailwind tokens, iconify icons) apply only there and never leak into the Android app.
