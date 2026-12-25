# Michi Drive v0.0.6 • 香港離線地圖

按「路線」可先搜尋起點，再選目的地。選定目的地後按「從…規劃路線」；「只在地圖顯示」不計路。按「路線」可更改起點或查看全程。GPS 更新保留縮放，不會自動重算。
手機安裝 GitHub Release 的 APK。CI 使用臨時 debug 金鑰，若有簽章衝突，移除舊手機預覽版會一併清除本機收藏。App Lab 版本不受影響。僅供停車預覽，沒有逐向指引或儀錶板輸出。

- 點「我的位置」授權。近期位置最長 120 秒，另標示秒數，不能作為精確即時起點。新定位限 15 秒，精度 60 米內才用作目前位置。其他情況預覽會寫明「從地圖中心」。拖動會暫停跟隨，仍可用目前位置計路。長按定位按鈕或離開前台可停止定位。系統定位服務可能自行使用網絡，App 無網絡權限。
- 搜尋中英文地名、街名或長按選點，可收藏、顯示或預覽。點「路線」看路名、重新選擇或清除。紅色是目的地，路線兩端為附近道路節點，可能與實際入口不同。搜尋同名結果只保留較近的一項。
- 同一手機程序內，Android Auto 共用圖資、目的地、路線和日夜配色。車端 GPS 跟隨及模擬獨立控制，搜尋、管理收藏、長按選點請在停車時用手機。程序結束清除路線；收藏保存在本機。實車須透過可信安裝來源如 Google Play Internal App Sharing。參閱 https://developer.android.com/training/cars/testing 。
- A* 按估算道路長度，最近節點上限 500 米，考慮部分單程路、通行限制及單節點轉向限制。沒有完整條件限制、跨路段限制、私人入口、交通、收費、車道、語音、重算或路線安全驗證。可能選錯方向或樓層。請勿據此駕駛。

## Build

JDK 17, SDK 36. Download atlas.bin from release v0.0.5 into auto/src/main/assets/ (SHA-256 in .github/workflows/auto.yml), then run bash gradlew :auto:testDebugUnitTest :auto:assembleDebug :auto:lintDebug. Alternatively pip install osmium and run python tools/atlas.py hk.pbf at repository root with Geofabrik Hong Kong data. See DATA_LICENSE.md. The GitHub source ZIP excludes generated data, which is separately attached to the release.
