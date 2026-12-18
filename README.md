# PS4 JB Toolkit V4.4 — Android build pipeline

This is an Android Studio/Gradle project. V4.4 adds a reproducible GitHub Actions workflow that builds a debug APK and publishes it as a downloadable workflow artifact.

## Build APK with GitHub Actions

1. Create a GitHub repository and upload the contents of this project to its `main` branch.
2. Open the repository's **Actions** tab.
3. Run **Build Android APK** using **Run workflow**, or push a commit to `main`.
4. When the workflow succeeds, open its run and download the `ps4-jb-toolkit-debug-apk` artifact.

The artifact is a debug APK, not a Play Store release. It is not signed with a release key.

## Important execution status

The project currently contains the toolkit UI, firmware selection, profile/host management, file selection and prerequisite checks. It does **not** include the PPPwn native executable or per-firmware stage files. The bundle inspector deliberately reports the engine as unavailable until the required assets, hashes, source revision and redistribution licence information are supplied. Therefore this APK is a functional toolkit shell, **not a self-contained jailbreak runner**.

The upstream DroidPPPwn project documents Android PPPwn binaries and stages for PS4 firmware 7.00–11.00 and requires root, USB OTG, a compatible USB Ethernet adapter and an Ethernet cable. Upstream assets must be reviewed for licence and redistribution terms before bundling.

## Project settings

- Application ID: `com.example.ps4jbtoolkit`
- Version: `4.4`
- Compile SDK: `35`
- Minimum SDK: `26`
- Unknown firmware default: `00.00`
