# PPPwn embedded-engine integration status — V4.3

This source revision verifies a future embedded asset bundle. It does not include or execute PPPwn.

## Required asset layout

- `app/src/main/assets/pppwn/arm64-v8a/pppwn`
- `app/src/main/assets/pppwn/firmware/<exact-firmware>/stage1.bin`
- `app/src/main/assets/pppwn/firmware/<exact-firmware>/stage2.bin`
- `app/src/main/assets/pppwn/manifest.json`

The manifest must contain `sourceRevision`, `license`, and a `files` array of `{ "path": "...", "sha256": "64 lowercase hex characters" }` entries. The verifier checks all three required assets for the selected exact firmware. It fails closed on missing assets, malformed hashes, or mismatches.

## Upstream facts

DroidPPPwn documents Android ARM64 binaries and stage files for PS4 firmware 7.00–11.00. It requires root, OTG, a USB Ethernet adapter and an Ethernet cable. The upstream README describes its packaged binaries and stages, but the repository page inspected for this revision did not establish redistribution terms for every bundled component. Do not copy release binaries or stage payloads into this project until their individual licences and redistribution permissions are confirmed.

## Status

No native executable or stage files are bundled. No APK build or device test has been performed. Even a successful checksum check intentionally does not enable execution; licence review and hardware validation remain separate gates.


## V4.4 build pipeline

A GitHub Actions workflow at `.github/workflows/android-apk.yml` builds `assembleDebug` on a GitHub-hosted runner and uploads the APK artifact. This removes the need for a local PC/Android SDK, but requires the source to be uploaded to a GitHub repository and the workflow to run. It does not add the missing PPPwn engine or stage files.
