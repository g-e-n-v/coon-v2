# Pre-migration characterization

Baseline captured and executed against the preserved Compose release before cutover. No application source or build files modified by this harness task.

## Identity

- APK copied unchanged from `/tmp/coon-release-hu.apk`; SHA-256 `11e8ca0a5198aaa85a09ffba580b3f1635c64c19375d0bd2b68dd9842bc067f0`.
- `source.tar.gz` preserves working-tree source, resources, tests, build configuration, version catalog, ADRs and architecture at capture time. Source identity is a working-tree snapshot, not a clean commit and not a claim that every file was used to build the pre-existing APK. `source-inventory.json`, `revision.txt`, `working-tree-status.txt` identify it. Explicit paths exclude signing keys, local properties, environment files, credentials and Git internals.
- `signing.txt` contains public certificate identity only; APK inventory is in `apk-inventory.txt`.
- HU was absent from `adb devices -l`; no HU firmware or theme settings were changed. Existing `coon-ihu689g` AVD was available and started headless with no snapshot. Baseline installed successfully using `adb install -r`, without uninstall or clearing app data.
- `emulator-verified/device.json` records API, ABI, size, density, JIT and installed-package metadata. This emulator is not a substitute for Flyme Auto integration or HU performance acceptance.

## Executed results

Command: `python3 scripts/native-parity.py --serial emulator-5554 --output .scratch/native-framework-migration/baseline/emulator-verified --emulator-themes`

30 assertions PASS, exit 0. Every checkpoint saves both screenshot and XML hierarchy. Scenarios cover default white, all five exclusive checked selections, four rail destinations and Back retaining silver, background/kill/relaunch retaining silver, force-stop resetting white, all five cold and live explicit deep links, unknown/malformed explicit links falling back Home, and Home under emulator system night yes/no. Original emulator night mode restored.

Important observability limit: the four non-Home destinations are genuinely empty stubs. XML exposes rail descriptions but no selected state and no destination title. Tests prove Home disappears and rail remains; they cannot distinguish one empty stub from another. Screenshots preserve their actual appearance. Existing rail selected semantics are not accessible. Do not add title assertions to an empty baseline or report unique route discrimination as proven.

First run (`emulator/`) deliberately retained: 12 false failures expected nonexistent stub title text. Source inspection confirmed empty composables; corrected to externally observable blank-content/rail contract, then reran successfully. This was a harness expectation correction, not an application change.

`python3 scripts/native-parity-test.py`: 3 PASS, including lost and duplicate paint-selection mutation detection.

`startup.txt` contains one launch sample only; this is not a ten-sample benchmark, not a HU measurement and not a performance gate pass.

## Existing theme failures replayed

`theme-replay/` contains unmodified preserved test and ThemeMode files plus exact extracted old pure functions. Standalone Kotlin 2.1.20/JUnit 4.13.2 replay against installed Android SDK constants, without rebuilding the application: 8 tests, 3 failures; full output `theme-replay/junit.txt`.

- `mapsDeviceModesWithoutResolvingAutoToBrightness`: expects vendor values 538247425/426/429; production maps UiModeManager values 1/2/0. Returns null for vendor input.
- `cyclesFromTheCurrentDeviceModeAndVerifiesReadback`: vendor starting value is unknown to production mapper, so cycle exits false before write.
- `rejectsSecurityExceptionWhileVerifyingReadback`: same vendor input exits before verification, producing one read instead of expected two.

Classification: deterministic test/integration-domain mismatch, not emulator flakiness. Tests use vendor theme identifiers while production integrates UiModeManager standard mode identifiers. The replay does not prove vendor identifiers are valid UiModeManager return values on HU. Separately, Flyme selected/effective-theme integration is a documented pre-existing product limitation and remains a release prerequisite; no firmware integration fix or expectation rewrite was made. Full Gradle check is not claimed green.

## Remaining gates / precise limits

HU day/night/insets and rejected/unknown theme states, one-shot rejection event, repeated observer lifetime/race checks, true Activity recreation, verified process-death saved-state restoration and HU timing remain unverified. Background `am kill` preservation is characterized but PID death was not asserted, so do not promote it to verified process-death restoration. XML cannot establish artwork pixel/color parity; screenshots are the visual reference. System theme commands are guarded to emulator serials only. Day/night assertions check Home presence, not palette equality. No theme tile press on HU occurred.

Deep links are launched with explicit component, exercising in-app URI handling; implicit resolver behavior is not asserted. Source snapshot and old APK remain available for additional characterization after cutover.
