# Michi Drive 0.0.4 • Android Auto 停車預覽

手機開啟即見香港離線地圖，毋須連車。雙指縮放、雙擊放大、拖動平移。「全港」重設視野。「我的位置」要求精確定位，拖動或離開前台會停止手機跟隨。摺疊改變視窗時保存中心和比例，重建畫面後須手動重開定位。12 個地區標籤為近似位置，沒有街道名或搜尋。點底部署名可查看圖資說明。

手機套件 `io.github.kaionmantatoolo.michi.auto`。原有 `:app` 維持 0.0.2，只供 App Lab 停車測試。兩個安裝檔不可互換。沒有實車驗證，請停泊後才試。不能用作道路導航。

## Pixel 10 Pro Fold

1. 在 Android Studio SDK Manager 安裝 Android Auto Desktop Head Unit emulator，或使用 [官方 DHU 步驟](https://developer.android.com/training/cars/testing/dhu)。手機安裝預覽 APK，開啟 Michi Drive Preview。精確定位可選。開發連線只涉及手機和電腦，毋須在 7X 開啟 ADB。
2. 在 DHU 開啟 Michi Drive Preview。確認香港道路、右上角資訊及底部圖資署名清楚。分別試闊屏、窄屏及右軚配置，記錄 host 遮擋情況。
3. 按「模擬」應見獨立示意線，約 33 秒右轉、75 秒左轉、108 秒完成。按「停止」回香港圖。模擬不用 GPS，不輸出真實導航指令。
4. 試「GPS 跟隨」。拒絕授權亦可看圖。定位超過 15 秒、精度差於 100 米或超出預覽範圍會隱藏圓點。僅在投影頁啟用期間要求 GPS，手機背景限制或室內環境可能導致無定位。離頁、重連後應回到地圖。
5. 在 7X 測試前，經 Google Play Console Internal App Sharing 上傳測試 APK，Pixel 開啟內部分享後經分享連結安裝。如之前已側載相同預覽套件，簽章不同時先移除手機預覽版。毋須移除車機版。連接 Android Auto，在停車狀態檢查 launcher、圖面及斷線重連。[官方實車測試說明](https://developer.android.com/training/cars/testing)

## Build

JDK 17, Android SDK 35. From repository root run
`bash gradlew :auto:testDebugUnitTest :auto:lintDebug :auto:assembleDebug`.
Output at `auto/build/outputs/apk/debug/auto-debug.apk`. CI debug signing keys can change. No Play submission or production signing is automated.

## Scope

North-up geometry from [HK OSM data](../DATA_LICENSE.md), no geocoding, routing, lane logic, traffic or voice. The GPS viewport uses a coarse rectangular HK extent. The host selects its own control positions. No network or background location permission. No vehicle APIs, overlays or dashboard sessions.

[NavigationManager.updateTrip](https://developer.android.com/reference/androidx/car/app/navigation/NavigationManager#updateTrip(androidx.car.app.navigation.model.Trip)) is for active navigation only. This preview does not request navigation focus or send simulated instructions to the instrument cluster. A future real route needs guidance lifecycle, stop handling, and checks of the host's cluster support. OEM ADAS hints and map priority are unverified.
