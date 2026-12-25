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

private enum class Mode { MAP, GPS, DEMO, ROUTE }
private class MapScreen(private val ctx:CarContext):Screen(ctx),DefaultLifecycleObserver,SurfaceCallback {
    private val handler=Handler(Looper.getMainLooper())
    private val app=ctx.getCarService(AppManager::class.java)

    private var surface:Surface?=null
    private val area=Rect()
    private var ready=false
    private var failed=false
    private var active=false
    private var mode=Mode.MAP
    private var message=""
    private var started=0L
    private val map=PhoneMap(ctx,{}, {ok->ready=ok;failed=!ok;draw()})
    private val tracker=Tracker(ctx){f,msg->
        message=msg
        map.marker=f?.point
        if(f!=null)map.camera.move(f.point)
        draw()
    }
    private val sync:()->Unit={
        if(mode!=Mode.DEMO && mode!=Mode.GPS)mode=if(Shared.target!=null)Mode.ROUTE else Mode.MAP
        draw();invalidate()
    }
    init { map.redraw={draw()}; lifecycle.addObserver(this) }
    override fun onGetTemplate():Template {
        val actions=ActionStrip.Builder()
        fun button(label:String,next:Mode) {
            actions.addAction(Action.Builder().setTitle(label).setOnClickListener { switch(next) }.build())
        }
        if(mode==Mode.MAP || mode==Mode.ROUTE) {
            button("GPS 跟隨",Mode.GPS)
            if(Shared.target==null)button("模擬",Mode.DEMO)
            else button(if(mode==Mode.ROUTE)"全圖" else "路線",if(mode==Mode.ROUTE)Mode.MAP else Mode.ROUTE)
        } else button("停止",Mode.MAP)
        return NavigationTemplate.Builder().setActionStrip(actions.build()).build()
    }
    override fun onStart(owner:LifecycleOwner) {
        active=true
        Shared.listeners.add(sync)
        sync()
        app.setSurfaceCallback(this)
        draw()
    }
    override fun onStop(owner:LifecycleOwner) {
        active=false
        Shared.listeners.remove(sync)
        stopTracking()
        mode=Mode.MAP
        app.setSurfaceCallback(null)
        surface?.release()
        surface=null
        area.setEmpty()
        invalidate()
    }
    override fun onDestroy(owner:LifecycleOwner) {
        map.close()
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
        tracker.stop()
        map.marker=null
    }
    private fun switch(next:Mode) {
        if(!active)return
        stopTracking()
        mode=if(next==Mode.MAP && mode==Mode.GPS && Shared.target!=null)Mode.ROUTE else next
        started=SystemClock.elapsedRealtime()
        if(next==Mode.GPS){map.camera.move(map.camera.center,16000.0);tracker.start()}
        invalidate()
        tick.run()
    }
    private fun progress()=((SystemClock.elapsedRealtime()-started)/100).toInt().coerceAtMost(Demo.total)
    private val tick=object:Runnable {
        override fun run() {
            if(!active)return
            draw()
            if((mode==Mode.DEMO && progress()<Demo.total)) handler.postDelayed(this,1000)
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
    private val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap=Paint.Cap.ROUND; strokeJoin=Paint.Join.ROUND }
    private fun render(c:Canvas) {
        val r=Rect(0,0,c.width,c.height)
        if(!area.isEmpty)r.intersect(area)
        val unit=minOf(r.width()/560f,r.height()/300f).coerceAtLeast(0.3f)
        val demo=mode==Mode.DEMO
        val m=progress()
        val (leg,pos)=Demo.sample(m)
        if(demo){
            c.drawColor(0xff10212d.toInt())
            val p=Path()
            val cx=r.exactCenterX();val cy=r.exactCenterY()
            Demo.route.forEachIndexed { i,a ->
                val x=cx+((a.x-pos.x)*30000*unit).toFloat()
                val y=cy+((pos.y-a.y)*32400*unit).toFloat()
                if(i==0)p.moveTo(x,y) else p.lineTo(x,y)
            }
            ink.style=Paint.Style.STROKE;ink.strokeWidth=9*unit;ink.color=0xff53dfba.toInt()
            c.drawPath(p,ink)
            ink.style=Paint.Style.FILL;ink.color=-1;c.drawCircle(cx,cy,10*unit,ink)
        }else{
            val save=c.save()
            c.drawColor(0xff10212d.toInt())
            c.translate(r.left.toFloat(),r.top.toFloat())
            map.d=unit
            map.layout(0,0,r.width(),r.height())
            if(mode==Mode.ROUTE)Shared.fit(map.camera,r.width()/unit.toDouble(),r.height()/unit.toDouble())
            else if(mode==Mode.MAP)map.camera.move(Point(114.17,22.32),4800.0)
            map.draw(c)
            c.restoreToCount(save)
        }
        val title=when {
            demo -> "模擬  ·  "+when(leg) {
                0 -> "右轉  ${333-m} m"
                1 -> "左轉  ${745-m} m"
                2 -> "終點  ${Demo.total-m} m"
                else -> "已完成"
            }
            failed -> "圖資載入失敗"
            !ready -> "載入香港圖資…"
            mode==Mode.MAP -> "香港 · 離線預覽"
            mode==Mode.ROUTE -> (Shared.target?.name?:"").take(11)+(Shared.plan?.let{" · ${it.metres} m"}?:"")
            else -> message
        }
        fun label(value:String,right:Float,base:Float,size:Float) {
            ink.textSize=size*unit
            if(ink.measureText(value)>r.width()*0.88f)ink.textSize*=r.width()*0.88f/ink.measureText(value)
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
