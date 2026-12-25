package hk.michi.preview

import android.Manifest.permission.*
import android.app.Activity
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.graphics.drawable.GradientDrawable
import android.location.*
import android.os.*
import android.view.*
import android.widget.*
import android.view.ViewGroup.LayoutParams.*

class Setup:Activity(),LocationListener {
    private lateinit var map:PhoneMap
    private lateinit var status:TextView
    private lateinit var gpsButton:Button
    private val gps by lazy { getSystemService(LocationManager::class.java)!! }
    private val handler=Handler(Looper.getMainLooper())
    private var following=false
    private var tracking=false
    private var visible=false
    private var loadState="載入香港道路…"
    private var note="香港 · 離線瀏覽"
    private val expire=Runnable { map.marker=null; update("定位已過期") }
    private fun dp(n:Int)=(resources.displayMetrics.density*n).toInt()
    private fun update(value:String) {
        note=value
        status.text=loadState.ifEmpty { value }
        gpsButton.text=if(tracking)"停止定位" else "我的位置"
    }
    private fun button(title:String,action:()->Unit)=Button(this).apply {
        text=title
        textSize=15f
        setTextColor(0xff092530.toInt())
        background=GradientDrawable().apply { cornerRadius=dp(18).toFloat();setColor(0xff72e6ce.toInt()) }
        setPadding(dp(12),0,dp(12),0)
        setOnClickListener { action() }
    }
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        val root=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setBackgroundColor(0xff091822.toInt())
            setOnApplyWindowInsetsListener { v,i ->
                @Suppress("DEPRECATION")
                v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom)
                i
            }
        }
        fun label(value:String,size:Float)=TextView(this).apply {
            text=value; textSize=size
            setTextColor(0xffe3f5fc.toInt())
            setPadding(dp(12),dp(5),dp(6),dp(5))
        }
        val bar=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL;setPadding(0,dp(6),dp(10),dp(6)) }
        val title=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        title.addView(label("Michi Drive",18f))
        status=label(loadState,13f).apply { setTextColor(0xff72e6ce.toInt()) }
        title.addView(status)
        bar.addView(title,LinearLayout.LayoutParams(0,WRAP_CONTENT,1f))
        gpsButton=button("我的位置") { if(tracking)stop() else startGps() }
        bar.addView(gpsButton)
        root.addView(bar)
        val frame=FrameLayout(this)
        map=PhoneMap(this,{if(tracking)stop()},{ok ->
            loadState=if(ok)"" else "圖資載入失敗"
            update(note)
        })
        if(state!=null)map.camera.move(Point(state.getDouble("x"),state.getDouble("y")),state.getDouble("zoom"))
        frame.addView(map,FrameLayout.LayoutParams(MATCH_PARENT,MATCH_PARENT))
        val controls=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        fun control(text:String,desc:String,action:()->Unit) {
            controls.addView(button(text,action).apply { contentDescription=desc },LinearLayout.LayoutParams(dp(56),dp(48)).apply { topMargin=dp(6) })
        }
        control("＋","放大"){map.zoom(1.7)}
        control("−","縮小"){map.zoom(1/1.7)}
        control("全港","查看全港"){
            stop()
            val d=resources.displayMetrics.density
            map.camera.move(Point(114.15,22.36),minOf(map.width/(0.76*d),map.height/(0.55*d)))
            map.invalidate()
        }
        frame.addView(controls,FrameLayout.LayoutParams(WRAP_CONTENT,WRAP_CONTENT,Gravity.END or Gravity.CENTER_VERTICAL).apply { marginEnd=dp(12) })
        root.addView(frame,LinearLayout.LayoutParams(MATCH_PARENT,0,1f))
        root.addView(label("停車預覽  ·  © OpenStreetMap contributors  ·  ODbL",11f).apply {
            setOnClickListener {
                android.app.AlertDialog.Builder(this@Setup).setTitle("Michi Drive 0.0.4")
                    .setMessage("香港道路 · openstreetmap.org/copyright\n地區標籤只供參考。拖動會停止手機定位。\nAndroid Auto 請在投影主機開啟 Michi Drive Preview。僅供停車測試。")
                    .setPositiveButton("關閉",null).show()
            }
        })
        setContentView(root)
    }
    override fun onSaveInstanceState(outState:Bundle) {
        super.onSaveInstanceState(outState)
        outState.putDouble("x",map.camera.center.x)
        outState.putDouble("y",map.camera.center.y)
        outState.putDouble("zoom",map.camera.scale)
    }
    private fun startGps() {
        if(!visible)return
        if(checkSelfPermission(ACCESS_FINE_LOCATION)!=PERMISSION_GRANTED) {
            requestPermissions(arrayOf(ACCESS_FINE_LOCATION,ACCESS_COARSE_LOCATION),3)
            return
        }
        try {
            if(!gps.isProviderEnabled(LocationManager.GPS_PROVIDER)) { update("請開啟手機 GPS");return }
            gps.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000L,0f,this,Looper.getMainLooper())
            tracking=true
            update("等待 GPS…")
        } catch(e:SecurityException){stop("定位受限制")}
          catch(e:IllegalArgumentException){stop("GPS 不可用")}
    }
    override fun onRequestPermissionsResult(code:Int,permissions:Array<out String>,results:IntArray) {
        super.onRequestPermissionsResult(code,permissions,results)
        if(code==3 && results.firstOrNull()==PERMISSION_GRANTED)startGps()
        else update("未授權精確定位 · 可瀏覽")
    }
    private fun stop(msg:String="香港 · 離線瀏覽") {
        if(tracking)runCatching { gps.removeUpdates(this) }
        handler.removeCallbacks(expire)
        tracking=false
        following=false
        map.marker=null
        update(msg)
    }
    override fun onLocationChanged(location:Location) {
        if(!tracking)return
        val point=Point(location.longitude,location.latitude)
        val age=(SystemClock.elapsedRealtimeNanos()-location.elapsedRealtimeNanos)/1000000
        handler.removeCallbacks(expire)
        map.marker=null
        if(age !in 0L..14999L){update("定位已過期");return}
        if(!point.inHK()){update("超出香港圖幅");return}
        if(!location.hasAccuracy() || location.accuracy>100){update("定位精度不足");return}
        map.camera.move(point,if(following)map.camera.scale else 19000.0)
        following=true
        map.marker=point
        handler.postDelayed(expire,15000L-age)
        update("GPS 跟隨 · ±${location.accuracy.toInt()} m")
    }
    override fun onProviderDisabled(provider:String){if(tracking)stop("GPS 已關閉")}
    override fun onProviderEnabled(provider:String){}
    @Deprecated("Android 9")
    override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?){}
    override fun onStart(){super.onStart();visible=true}
    override fun onStop(){visible=false;stop();super.onStop()}
    override fun onDestroy(){map.close();super.onDestroy()}
}
