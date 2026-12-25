package hk.michi.preview

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.*
import android.location.*
import android.os.*
import android.view.Surface
import androidx.car.app.*
import androidx.car.app.model.*
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import java.io.DataInputStream

class Projection:CarAppService() {
    override fun createHostValidator()=HostValidator.Builder(this)
        .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample).build()
    override fun onCreateSession():Session=object:Session() {
        override fun onCreateScreen(intent:Intent):Screen=MapScreen(carContext)
    }
}

private enum class Mode { MAP, GPS, DEMO }
private class MapScreen(private val ctx:CarContext):Screen(ctx),DefaultLifecycleObserver,SurfaceCallback,LocationListener {
    private val handler=Handler(Looper.getMainLooper())
    private val app=ctx.getCarService(AppManager::class.java)
    private val gps=ctx.getSystemService(LocationManager::class.java)!!
    private var surface:Surface?=null
    private val area=Rect()
    private var roads=listOf<Road>()
    private var failed=false
    private var active=false
    private var disposed=false
    private var mode=Mode.MAP
    private var fix:Location?=null
    private var message=""
    private var started=0L
    private val loader=Thread {
        val data=runCatching { readRoads(DataInputStream(ctx.assets.open("hk-roads.bin").buffered())) }
        handler.post {
            if(!disposed) {
                failed=data.isFailure
                roads=data.getOrDefault(emptyList())
                draw()
            }
        }
    }
    init { lifecycle.addObserver(this); loader.start() }
    override fun onGetTemplate():Template {
        val actions=ActionStrip.Builder()
        fun button(label:String,next:Mode) {
            actions.addAction(Action.Builder().setTitle(label).setOnClickListener { switch(next) }.build())
        }
        if(mode==Mode.MAP) {
            button("GPS 跟隨",Mode.GPS)
            button("模擬",Mode.DEMO)
        } else button("停止",Mode.MAP)
        return NavigationTemplate.Builder().setActionStrip(actions.build()).build()
    }
    override fun onStart(owner:LifecycleOwner) {
        active=true
        app.setSurfaceCallback(this)
        draw()
    }
    override fun onStop(owner:LifecycleOwner) {
        active=false
        stopTracking()
        mode=Mode.MAP
        app.setSurfaceCallback(null)
        surface?.release()
        surface=null
        area.setEmpty()
        invalidate()
    }
    override fun onDestroy(owner:LifecycleOwner) {
        disposed=true
        loader.interrupt()
        stopTracking()
    }
    override fun onSurfaceAvailable(container:SurfaceContainer) {
        val next=container.surface
        if(surface!==next) surface?.release()
        surface=next
        draw()
    }
    override fun onSurfaceDestroyed(container:SurfaceContainer) {
        surface?.release()
        surface=null
    }
    override fun onVisibleAreaChanged(visible:Rect) { area.set(visible); draw() }
    private fun stopTracking() {
        handler.removeCallbacks(tick)
        runCatching { gps.removeUpdates(this) }
        fix=null
    }
    private fun switch(next:Mode) {
        if(!active)return
        stopTracking()
        mode=next
        started=SystemClock.elapsedRealtime()
        message="等待手機 GPS"
        if(next==Mode.GPS) {
            try {
                if(ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)
                    message="請先在手機授權精確定位"
                else if(!gps.isProviderEnabled(LocationManager.GPS_PROVIDER)) message="手機 GPS 未開啟"
                else gps.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000L,2f,this,Looper.getMainLooper())
            } catch(e:SecurityException) { message="定位受限制" }
              catch(e:IllegalArgumentException) { message="GPS 不可用" }
        }
        invalidate()
        tick.run()
    }
    override fun onLocationChanged(location:Location) {
        if(active && mode==Mode.GPS) { fix=location; draw() }
    }
    override fun onProviderDisabled(provider:String) { fix=null; message="GPS 已關閉"; draw() }
    override fun onProviderEnabled(provider:String) { message="等待手機 GPS"; draw() }
    @Deprecated("Legacy Android callback")
    override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?) {}
    private fun progress()=((SystemClock.elapsedRealtime()-started)/100).toInt().coerceAtMost(Demo.total)
    private val tick=object:Runnable {
        override fun run() {
            if(!active)return
            draw()
            if(mode==Mode.GPS || (mode==Mode.DEMO && progress()<Demo.total)) handler.postDelayed(this,1000)
        }
    }
    private fun draw() {
        if(!active)return
        val s=surface?.takeIf { it.isValid } ?: return
        try {
            val c=s.lockCanvas(null)
            try { render(c) } finally { s.unlockCanvasAndPost(c) }
        } catch(_:Surface.OutOfResourcesException) {} catch(_:IllegalArgumentException) {} catch(_:IllegalStateException) {}
    }
    private val paths=Array(3){Path()}
    private val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap=Paint.Cap.ROUND; strokeJoin=Paint.Join.ROUND }
    private fun render(c:Canvas) {
        val r=Rect(0,0,c.width,c.height)
        if(!area.isEmpty) r.intersect(area)
        val unit=minOf(r.width()/560f,r.height()/300f).coerceAtLeast(0.3f)
        val cx=r.exactCenterX()
        val cy=r.top+r.height()*0.57f
        val demo=mode==Mode.DEMO
        val m=progress()
        val (leg,pos)=Demo.sample(m)
        val loc=fix
        val fresh=loc?.takeIf { (SystemClock.elapsedRealtimeNanos()-it.elapsedRealtimeNanos) in 0L..15000000000L }
        val point=fresh?.let { Point(it.longitude,it.latitude) }
        val live=point?.takeIf { it.inHK() && fresh!=null && fresh.hasAccuracy() && fresh.accuracy<=100 }
        val center=if(demo) pos else live?:Point(114.17,22.32)
        val scale=unit*if(demo) 30000f else if(live!=null) 22000f else 5500f
        fun x(lon:Double)=cx+((lon-center.x)*scale).toFloat()
        fun y(lat:Double)=cy+((center.y-lat)*scale*1.08).toFloat()
        c.drawColor(0xff10212d.toInt())
        ink.style=Paint.Style.STROKE
        if(demo) {
            val p=Path()
            Demo.route.forEachIndexed { i,a -> if(i==0)p.moveTo(x(a.x),y(a.y)) else p.lineTo(x(a.x),y(a.y)) }
            ink.strokeWidth=9*unit
            ink.color=0xff53dfba.toInt()
            c.drawPath(p,ink)
        } else {
            paths.forEach { it.rewind() }
            for(road in roads) {
                if((road.tier==0 && live==null) || x(road.east.toDouble())<0 || x(road.west.toDouble())>c.width ||
                    y(road.north.toDouble())>c.height || y(road.south.toDouble())<0) continue
                val path=paths[road.tier]
                val v=road.xy
                path.moveTo(x(v[0].toDouble()),y(v[1].toDouble()))
                for(i in 2 until v.size step 2)path.lineTo(x(v[i].toDouble()),y(v[i+1].toDouble()))
            }
            paths.forEachIndexed { i,p ->
                ink.strokeWidth=(1f+i)*unit
                ink.color=intArrayOf(0xff354e5e.toInt(),0xff567586.toInt(),0xff96b6c7.toInt())[i]
                c.drawPath(p,ink)
            }
        }
        ink.style=Paint.Style.FILL
        if(live!=null || demo) {
            ink.color=Color.WHITE
            c.drawCircle(cx,cy,11*unit,ink)
            ink.color=0xff008d84.toInt()
            c.drawCircle(cx,cy,7*unit,ink)
        }
        val title=when {
            demo -> "模擬  ·  "+when(leg) {
                0 -> "右轉  ${333-m} m"
                1 -> "左轉  ${745-m} m"
                2 -> "終點  ${Demo.total-m} m"
                else -> "已完成"
            }
            failed -> "圖資載入失敗"
            roads.isEmpty() -> "載入香港道路…"
            mode==Mode.MAP -> "香港  ·  離線預覽"
            loc==null -> message
            fresh==null -> "定位已過期"
            point?.inHK()!=true -> "超出香港圖幅"
            live==null -> "定位精度不足"
            else -> "GPS  ±${fresh.accuracy.toInt()} m"
        }
        fun label(value:String,right:Float,base:Float,size:Float) {
            ink.textSize=size*unit
            ink.textAlign=Paint.Align.RIGHT
            ink.color=0xf509161f.toInt()
            c.drawRoundRect(right-ink.measureText(value)-18*unit,base+ink.ascent()-6*unit,right+8*unit,base+ink.descent()+6*unit,8*unit,8*unit,ink)
            ink.color=Color.WHITE
            c.drawText(value,right,base,ink)
        }
        label(title,r.right-22*unit,r.top+42*unit,26f)
        label(if(demo)"示範路線 · 非真實指引" else "只供停車測試 · © OpenStreetMap contributors",r.right-20*unit,r.bottom-17*unit,13f)
    }
}
