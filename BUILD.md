# Building Dawaya

Dawaya is a plain Java Android app with **no Gradle**. Everything goes through `build.sh`:
aapt2 compile/link → javac → d8 → zipalign → apksigner.

Package: `com.eslam.dawaya`
Baseline in this folder: versionCode 70, versionName 2.56-baseline (built 22 Dec 2026).

## Toolchain

Set up once per machine, outside the project folder:

| What | Path | Version |
|---|---|---|
| JDK | `/workspace/dawaya/toolchain/jdk` | Temurin 17.0.21.1 |
| Android SDK build-tools | `/workspace/dawaya/toolchain/sdk/build-tools/android-14` | 34.0.0 (aapt2 2.19) |
| Android platform | `/workspace/dawaya/toolchain/sdk/platforms/android-34/android.jar` | API 34 |

To recreate them from scratch:

```bash
mkdir -p /workspace/dawaya/toolchain/dl && cd /workspace/dawaya/toolchain/dl
curl -sSL -o jdk17.tar.gz "https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse?project=jdk"
curl -sSL -o bt34.zip "https://dl.google.com/android/repository/build-tools_r34-linux.zip"
curl -sSL -o platform34.zip "https://dl.google.com/android/repository/platform-34-ext7_r03.zip"
cd /workspace/dawaya/toolchain
mkdir -p jdk sdk/build-tools sdk/platforms
tar xzf dl/jdk17.tar.gz -C jdk --strip-components=1
unzip -q dl/bt34.zip -d sdk/build-tools/          # lands in sdk/build-tools/android-14
unzip -q dl/platform34.zip -d sdk/platforms/      # lands in sdk/platforms/android-34
```

`build.sh` finds the toolchain at those paths. If the box changes, override with
`DAWAYA_SDK=/path/to/sdk DAWAYA_JDK=/path/to/jdk bash build.sh ...` — no need to edit the script.

## Build

```bash
cd /workspace/dawaya/dawaya
bash build.sh 70 2.56-baseline        # bash build.sh <versionCode> <versionName>
```

Output: `out/Dawaya-<versionName>.apk` (signed, aligned, ~2.9 MB).

`versionCode` must go **up** for every build that installs over an older one. Never reuse it.

## Signing

| Item | Path |
|---|---|
| Keystore | `keystore.jks` (in this folder, alias `dawaya`, RSA 2048, SHA256withRSA, valid until 2056) |
| Password | `keystore.pass` (in this folder, one line, read by `build.sh`) |

`build.sh` reads the password from `keystore.pass`; the password is not written anywhere else.
Keystore SHA-256 (check it after copying): `f9eb4b3406b5df6e05684b2016aef314fea7746b648c211945414d3f26dd82b4`

The original pre-2.76 keystore is lost. This is a new key, so builds signed with it cannot
install over an older Dawaya on a phone: one uninstall is needed first, which wipes app data
(so an in-app backup must be exported before uninstalling).

## What must never be lost

1. **`keystore.jks` + `keystore.pass`** — lose these and every future update needs another
   uninstall on every phone that installed the app. Keep an off-machine copy.
2. **This source tree** — the app exists nowhere else. Keep the Drive copy current.

## Checks after a build

```bash
BT=/workspace/dawaya/toolchain/sdk/build-tools/android-14
$BT/aapt2 dump badging out/Dawaya-<ver>.apk | head -5      # package, versionCode, versionName
$BT/apksigner verify --verbose out/Dawaya-<ver>.apk        # must print "Verifies"
python3 check.py 70 2.56-baseline                          # APK + source harness, must say 0 problems
python3 prn_test.py; python3 stock_units_test.py; python3 unit_guard_test.py
python3 widget_path_test.py; python3 medform_states.py; python3 widget_states.py
```

Note: `aapt2 dump badging` prints no `launchable-activity` line for this app because the launcher
entry is an `activity-alias` (`.IconGreen`, enabled; `.IconRamadan` and `.IconEid` are disabled),
not the activity itself. Check it with
`aapt2 dump xmltree --file AndroidManifest.xml out/Dawaya-<ver>.apk | grep -A12 IconGreen`.

The Python harness reads the toolchain through `DAWAYA_SDK` (default
`/workspace/dawaya/toolchain/sdk`) and its own folder for `schema.sql`; it used to hardcode
`/downloads/med`, which no longer exists.
