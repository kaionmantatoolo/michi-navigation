# Michi Drive

[Android Auto v0.0.4 preview · Pixel setup and parked tests](auto/README.md) | [Releases](https://github.com/kaionmantatoolo/michi-navigation/releases)

The projected phone app and the older App Lab build below are separate packages. Neither provides real route guidance.

# Michi Drive — v0.0.2 HK RHD Edition

Former Z-Nav project, independent Android Studio Kotlin application for Hong Kong Zeekr 7X RHD base (OS 2.1.2; reported API 32). Package: `io.github.kaionmantatoolo.michi`.

**Parked evaluation only. Not a navigation app yet.** No routes, turn instructions or road decisions based on real data. The demo route and figures are invented. No CarPlay instrument cluster integration, ADAS changes or vehicle control.

## What's new
- MICHI brand, app icon, build/project/package naming.
- Real HK offline road-layer preview, 42,998 OSM road features from a Geofabrik extract. 2.49 MB packed road data. No full cartography, road labels, search, turn restrictions, lane data or routing yet. Visible attribution, separate ODbL data license; data source and generator in `data/` and `tools/`.
- Native Android Canvas renderer, no external runtime SDKs. This is a deliberate interim deviation from the planned MapLibre SDK: Google Gradle plugin resolution did not work in the current environment. The native renderer allows a small locally compiled APK and compatibility testing before adopting a full map engine.
- Pan/zoom, reset, day/night modes, synthetic route playback, explicit map mode switch.
- Left rail (38%) leaves critical prototype UI away from the partially obscured right edge. Right pane (62%) road preview. Original Android system bars preserved.
- Optional explicit foreground location test, max 20 seconds; stops on first fix, timeout, leaving foreground or stop button. Displays provider, estimated accuracy and age (not proof of host GPS). In HK, valid-range fix recenters real road preview, without drawing a location marker or storing coordinates. No network permission.
- Load time measures binary data parsing, not GPU frame time or startup benchmark.
- No ADB/root, overlays, Presentation, car APIs, Binder probing, background location, service writes or firmware alterations.

## Build
Android Studio / JDK 17+ / SDK platform 35 / Gradle 8.10.2; open the project and run `./gradlew :app:lintDebug :app:assembleDebug`. Gradle build has not been verified in the current environment due plugin resolution; the same Kotlin source is compiled using the documented standalone build.

For direct standalone build (same source, no AGP):
```bash
export ANDROID_SDK_ROOT=/path/to/android-sdk
export GRADLE_HOME=/path/to/gradle-8.10.2
./tools/build_standalone.sh
```
Uses official SDK aapt2, D8, zipalign, apksigner and Gradle-bundled Kotlin 1.9.24 compiler/stdlib. The direct APK is development-signed; the signing key is deliberately not included. Gradle CI uses its own debug signing key. Different signatures cannot update each other; uninstall only Michi Drive first if switching signing origins. Future release signing continuity needs a proper private-key arrangement.

## Parked testing
1. Download the signed APK from the trusted delivery. Verify SHA256 if possible. Use the existing Brave / App Lab workflow. No changes to vehicle security configuration. If Android blocks it, stop and report the message rather than override vehicle restrictions.
2. Open Michi Drive while parked. Confirm HK roads appear, original system bars remain visible and map info is readable from normal posture.
3. Zoom/pan; click 重置地圖 and switch 日間/夜間. Switch to 模擬路線 and play/stop (not usable for road guidance).
4. Tap 定位測試（泊車）. Approve regular location permissions if desired; tap again after granting. Wait at most 20s. Send the provider, accuracy and age or error, no coordinates. Return Home during a test to confirm it stops.
5. Record perceived startup, map load time, responsiveness, left/right occlusion, if buttons work, and if original vehicle features are unchanged. Do not test while moving or use as road guidance.
6. Return Home; use normal vehicle controls. Remove Michi Drive only via normal app uninstall if needed, never OEM apps.

## Next gates
- Validate APK launches and GPS works in App Lab; tune projected map geometry and UI from parked feedback.
- MapLibre + actual offline vector tiles, complete OSM cartography, bilingual labels.
- Add offline/search adapter and Valhalla/Ferrostar routing after benchmarking, with tested turn restrictions and HK roads; next-stage safety validation required.
- Later: government traffic overlay and traffic-aware routing after road-segment mapping, iOS/official CarPlay entitlement. No unverified cluster access.

## Data and licensing
See DATA_LICENSE.md. Source and APK contain no user car photos or inspector reports. The bundled road database is ODbL, separate from app source; see the source in data/hk-roads.geojson.gz and compact representation in app/src/main/assets/hk-roads.bin. The demo fixture is invented. The preview does not show road closures, lane instructions or complete real topology.

Research: https://github.com/maplibre/maplibre-native · https://github.com/stadiamaps/ferrostar · https://github.com/valhalla/valhalla · https://download.geofabrik.de/asia/china/hong-kong.html
