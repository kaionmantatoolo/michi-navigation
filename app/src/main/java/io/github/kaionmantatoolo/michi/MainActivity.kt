package io.github.kaionmantatoolo.michi

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.Locale

class MainActivity : Activity() {
    private var mapView: RoadMapView? = null
    private lateinit var root: LinearLayout
    private lateinit var rail: LinearLayout
    private lateinit var body: FrameLayout
    private lateinit var status: TextView
    private lateinit var title: TextView
    private lateinit var maneuver: TextView
    private lateinit var distance: TextView
    private lateinit var summary: TextView
    private lateinit var lanes: TextView
    private lateinit var dayButton: TextView
    private lateinit var demoButton: TextView
    private lateinit var gpsButton: TextView
    private lateinit var gpsResult: TextView
    private lateinit var mapBadge: TextView
    private lateinit var mapButton: TextView
    private lateinit var mapStatus: TextView
    private var realMap = true
    private val handler = Handler(Looper.getMainLooper())
    private val locationManager by lazy { getSystemService(Context.LOCATION_SERVICE) as LocationManager }
    private var listening = false
    private var resumed = false
    private var destroyed = false
    private var day = false
    private var step = 0
    private var playing = false
    private var fixtureName = "示範路線 A"
    private val sample = listOf(
        DemoStep("800 m", "前方左轉", "↑  ↑  ↰", "18 分鐘  ·  15 km"),
        DemoStep("300 m", "保持左線", "↖  ↑  ↑", "17 分鐘  ·  14 km"),
        DemoStep("100 m", "下一個出口", "↖  ↖  ↑", "16 分鐘  ·  13 km"),
        DemoStep("完成", "示範行程結束", "—", "模擬結束")
    )
    data class DemoStep(val distance: String, val instruction: String, val lane: String, val eta: String)
    private val tick = object : Runnable {
        override fun run() {
            if (!playing || !resumed || destroyed) return
            step = (step + 1).coerceAtMost(sample.lastIndex)
            renderDemo()
            if (step == sample.lastIndex) stopDemo() else handler.postDelayed(this, 4500)
        }
    }
    private val timeout = Runnable {
        if (listening) {
            stopGps()
            gpsResult.text = "20 秒內未取得定位。可能停車場訊號弱、權限限制或容器未提供定位。"
        }
    }
    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (!listening || !resumed) return
            val age = (SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos)
                .coerceAtLeast(0L) / 1_000_000_000
            gpsResult.text = "定位已收到 · " + (location.provider ?: "unknown") +
                "\n精度 " + (if (location.hasAccuracy()) String.format(Locale.US, "%.0f m", location.accuracy) else "未知") +
                " · " + age + " 秒前"
            if (realMap && location.latitude in 22.10..22.58 && location.longitude in 113.80..114.50) {
                mapView?.center(location.latitude, location.longitude, 14.0)
                gpsResult.append("\n已將道路預覽置中（不顯示定位標記）")
            }
            stopGps()
        }
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
        @Deprecated("Deprecated in Android API 29")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        day = savedInstanceState?.getBoolean("day") ?: false
        realMap = savedInstanceState?.getBoolean("realMap") ?: true
        buildUi()
        initMap(savedInstanceState)
        renderTheme()
        renderDemo()
    }
    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()
    private fun color(s: String) = Color.parseColor(s)
    private fun rounded(c: Int, r: Int = 14): GradientDrawable =
        GradientDrawable().apply { setColor(c); cornerRadius = dp(r).toFloat() }
    private fun label(s: String, sp: Float, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = s; textSize = sp; setTextColor(Color.WHITE)
            if (bold) setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
            includeFontPadding = true
        }
    private fun button(s: String, onClick: () -> Unit): TextView =
        label(s, 18f, true).apply {
            gravity = Gravity.CENTER; minHeight = dp(52)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            isClickable = true; isFocusable = true
            setOnClickListener { onClick() }
        }
    private fun LinearLayout.addRow(v: View, gap: Int = 8) {
        addView(v, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(gap) })
    }
    private fun buildUi() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        title = label("MICHI  /  DRIVE", 24f, true)
        header.addView(title, LinearLayout.LayoutParams(0,-2,1f))
        status = label("泊車測試 · 不可作道路導航", 16f, true).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL }
        header.addView(status, LinearLayout.LayoutParams(-2,-2))
        root.addRow(header, 8)

        val content = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        root.addView(content, LinearLayout.LayoutParams(-1,0,1f))
        val railScroll = ScrollView(this).apply { isFillViewport = true; isVerticalScrollBarEnabled = false }
        content.addView(railScroll, LinearLayout.LayoutParams(0,-1,0.38f).apply { rightMargin = dp(12) })
        rail = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14),dp(12),dp(14),dp(12)) }
        railScroll.addView(rail, FrameLayout.LayoutParams(-1,-2))
        mapButton = button("切換模擬路線") { switchMap(!realMap) }
        rail.addRow(mapButton, 10)
        distance = label("", 42f, true); rail.addRow(distance, 0)
        maneuver = label("", 25f, true); rail.addRow(maneuver, 6)
        lanes = label("", 25f,true); rail.addRow(lanes, 8)
        summary = label("", 18f,true); rail.addRow(summary, 12)
        demoButton = button("播放模擬") { toggleDemo() }; rail.addRow(demoButton)
        gpsButton = button("定位測試（泊車）") { requestGps() }; rail.addRow(gpsButton)
        gpsResult = label("定位未測試 · 不記錄座標", 15f)
        rail.addRow(gpsResult)
        mapStatus = label("地圖引擎初始化中…", 14f)
        rail.addRow(mapStatus)
        rail.addRow(button("資料來源 / 版本") {
            AlertDialog.Builder(this).setTitle("Michi Drive 0.0.2")
                .setMessage("泊車測試版本，沒有導航功能。\n香港道路樣本：© OpenStreetMap contributors\nODbL 1.0 · https://www.openstreetmap.org/copyright\n資料：Geofabrik Hong Kong\n模擬路線為虛構。")
                .setPositiveButton("關閉", null).show()
        })
        body = FrameLayout(this).apply { clipChildren = true; clipToOutline = true }
        content.addView(body, LinearLayout.LayoutParams(0,-1,0.62f))

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        dayButton = button("日間") { day = !day; renderTheme(); mapView?.palette(day) }
        val center = button("重置地圖") { centerMap() }
        controls.addView(dayButton, LinearLayout.LayoutParams(0,-2,1f).apply { rightMargin = dp(8) })
        controls.addView(center, LinearLayout.LayoutParams(0,-2,1f))
        // Controls stay left of center, away from the steering wheel obscured edge.
        val controlParams = FrameLayout.LayoutParams(dp(255), -2, Gravity.BOTTOM or Gravity.START)
        controlParams.setMargins(dp(12),0,0,dp(12))
        body.addView(controls,controlParams)
        mapBadge = label("", 16f,true).apply {
            setPadding(dp(12),dp(8),dp(12),dp(8))
            background = rounded(color("#CC10171E"), 8)
        }
        body.addView(mapBadge,FrameLayout.LayoutParams(-2,-2,Gravity.TOP or Gravity.START).apply { setMargins(dp(12),dp(12),0,0) })
        setContentView(root)
    }
    private fun initMap(saved: Bundle?) {
        try {
            val mv = RoadMapView(this)
            mapView = mv
            body.addView(mv,0,FrameLayout.LayoutParams(-1,-1))
            centerMap()
            loadStyle()
        } catch(e: Exception) {
            mapStatus.text = "地圖初始化失敗 · " + e.javaClass.simpleName
        }
    }
    private fun centerMap() {
        if (realMap) mapView?.center(22.32,114.17,11.4)
        else mapView?.center(22.300,114.150,13.3)
    }
    private fun loadStyle() {
        mapStatus.text = "離線道路載入中…"
        mapView?.palette(day)
        mapView?.load(realMap) { count, elapsed, error ->
            mapStatus.text = if(error==null) "資料已載入 · $count 個圖形 · $elapsed ms（非 FPS）"
                else "地圖載入失敗 · $error"
        }
    }
    private fun switchMap(real: Boolean) {
        stopDemo()
        realMap = real
        step = 0
        centerMap()
        loadStyle()
        renderDemo()
    }
    private fun renderTheme() {
        val fg = color(if (day) "#16232D" else "#F1F5F7")
        val muted = color(if (day) "#415763" else "#ADC2CC")
        val surface = color(if (day) "#F7FAFA" else "#202D36")
        root.setBackgroundColor(color(if(day) "#E2EBED" else "#10171E"))
        rail.background = rounded(surface)
        title.setTextColor(fg); status.setTextColor(if(day) color("#854A08") else color("#FFCF86"))
        listOf(distance,maneuver,lanes,summary,gpsResult,mapStatus).forEach { it.setTextColor(fg) }
        gpsResult.setTextColor(muted)
        mapStatus.setTextColor(muted)
        for (i in 0 until rail.childCount) {
            val child = rail.getChildAt(i)
            if (child is TextView && child.isClickable) {
                child.background = rounded(color(if(day) "#D8EAE5" else "#304A50"),10)
                child.setTextColor(fg)
            }
        }
        val controls = dayButton.parent as LinearLayout
        for (i in 0 until controls.childCount) {
            val child = controls.getChildAt(i) as TextView
            child.background = rounded(color(if(day) "#F4F8FA" else "#202D36"),10)
            child.setTextColor(fg)
        }
        dayButton.text = if(day) "夜間" else "日間"
    }
    private fun renderDemo() {
        mapButton.text = if (realMap) "切換模擬路線" else "返回香港道路"
        mapBadge.text = if (realMap) "香港道路樣本 · 非導航\n© OpenStreetMap contributors · ODbL" else "離線示意地圖 · 非真實道路"
        if (realMap) {
            distance.text = "香港"
            maneuver.text = "離線道路預覽"
            lanes.text = "—"
            summary.text = "縮放 · 拖動地圖\n無路線規劃"
            demoButton.text = "播放模擬路線"
            return
        }
        val s = sample[step]
        distance.text = s.distance
        maneuver.text = s.instruction
        lanes.text = s.lane
        summary.text = fixtureName + "\n" + s.eta
        demoButton.text = if(playing) "停止模擬" else "播放模擬"
        if (step == sample.lastIndex) demoButton.text = "重新播放"
        if (playing) {
            val centers = listOf(22.295 to 114.142,22.297 to 114.15,22.303 to 114.155,22.311 to 114.158)
            mapView?.move(centers[step].first,centers[step].second)
        }
    }
    private fun toggleDemo() {
        if (!resumed) return
        if (playing) { stopDemo(); return }
        if (realMap) switchMap(false)
        step=0; playing=true; renderDemo(); handler.postDelayed(tick,4500)
    }
    private fun stopDemo() {
        playing=false; handler.removeCallbacks(tick); if (::demoButton.isInitialized) renderDemo()
    }
    private fun requestGps() {
        if (listening) { stopGps(); gpsResult.text="定位測試已停止"; return }
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION),10)
        } else startGps()
    }
    @Suppress("MissingPermission")
    private fun startGps() {
        if (!resumed || destroyed) return
        stopGps()
        try {
            val providers = locationManager.getProviders(true).filter { it == LocationManager.GPS_PROVIDER || it == LocationManager.NETWORK_PROVIDER }
            if (providers.isEmpty()) { gpsResult.text="未見啟用嘅定位 provider"; return }
            var count=0
            listening=true
            for (p in providers) {
                try { locationManager.requestLocationUpdates(p,1000L,0f,listener,Looper.getMainLooper()); count++ }
                catch (_: SecurityException) { }
                catch (_: IllegalArgumentException) { }
            }
            if(count == 0) { stopGps(); gpsResult.text="定位未獲授權或 provider 不可用"; return }
            gpsButton.text="停止定位測試"
            gpsResult.text="等待定位 · 最多 20 秒"
            handler.postDelayed(timeout,20_000)
        } catch (e: Exception) { stopGps(); gpsResult.text="定位錯誤 · "+e.javaClass.simpleName }
    }
    private fun stopGps() {
        handler.removeCallbacks(timeout)
        if (listening) try { locationManager.removeUpdates(listener) } catch (_: Exception) {}
        listening=false
        if (::gpsButton.isInitialized) gpsButton.text="定位測試（泊車）"
    }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode == 10) {
            if(grantResults.any { it == PackageManager.PERMISSION_GRANTED }) {
                gpsResult.text="定位已獲授權 · 請再次按定位測試"
            } else gpsResult.text="定位權限被拒絕 · 地圖示範仍可用"
        }
    }
    override fun onStart() { super.onStart() }
    override fun onResume() { super.onResume(); resumed=true }
    override fun onPause() {
        resumed=false; stopDemo()
        if(listening) { stopGps(); gpsResult.text="已離開前景 · 停止定位" }
        super.onPause()
    }
    override fun onStop() { super.onStop() }
    override fun onLowMemory() { super.onLowMemory() }
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState); outState.putBoolean("day",day); outState.putBoolean("realMap",realMap)
    }
    override fun onDestroy() { destroyed=true; stopGps(); stopDemo(); handler.removeCallbacksAndMessages(null); mapView?.close(); super.onDestroy() }
}
