# Michi Drive v0.0.2 — verification

| Check | Result |
|---|---|
| Kotlin source compilation (bundled compiler 1.9.24) | PASS |
| aapt2 resources and manifest linking (Android 35) | PASS |
| D8 dex compilation (min API 28) | PASS |
| ZIP alignment and apksigner verification | PASS |
| APK manifest version/package and labels | PASS |
| APK permission allowlist | PASS: fine/coarse location only |
| Offline binary road data | PASS: 42,998 real OSM features; 27 synthetic features |
| Gradle AGP resolution | BLOCKED in workspace: Google plugin artifact resolution; standalone build used |
| Android lint / emulator / in-car runtime | NOT RUN |
| Real navigation, route safety, FPS | NOT IMPLEMENTED / NOT VERIFIED |

The APK is development-signed, not a production release. No actual navigation. Package io.github.kaionmantatoolo.michi, version 0.0.2 (2), target API 32, min API 28. APK signing certificate SHA256 and checksums in downloads for comparison. The app contains no native code or vehicle interfaces; no Internet permission. Test only while safely parked.
