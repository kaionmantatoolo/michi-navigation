package hk.michi.preview

import android.Manifest.permission.*
import android.content.Context
import android.content.pm.PackageManager
import android.location.*
import android.os.*

data class Fix(val point:Point,val age:Long,val accuracy:Float,val cached:Boolean) {
    fun valid()=point.inHK() && age in 0..(if(cached)120000L else 15000L) && accuracy in 0f..(if(cached)500f else 250f)
    fun precise()=!cached && valid() && accuracy<=60
}
class Tracker(private val ctx:Context,private val send:(Fix?,String)->Unit):LocationListener {
    private val manager=ctx.getSystemService(LocationManager::class.java)!!
    private val handler=Handler(Looper.getMainLooper())
    private var last:Location?=null
    private var cached=false
    var active=false
        private set
    private fun fix(l:Location,old:Boolean)=Fix(Point(l.longitude,l.latitude),
        (SystemClock.elapsedRealtimeNanos()-l.elapsedRealtimeNanos)/1000000,
        if(l.hasAccuracy())l.accuracy else Float.MAX_VALUE,old)
    private val refresh=object:Runnable {
        override fun run(){
            if(!active)return
            val f=last?.let { fix(it,cached) }?.takeIf { it.valid() }
            if(f==null)last=null
            val label=when {
                f==null -> "等待定位 · 請到開揚位置"
                f.cached -> "上次位置 · ${f.age/1000} 秒前"
                f.precise() -> "跟隨 · ±${f.accuracy.toInt()} m"
                else -> "粗略位置 · ±${f.accuracy.toInt()} m"
            }
            send(f,label)
            handler.removeCallbacks(this)
            handler.postDelayed(this,2000)
        }
    }
    fun start(){
        stop()
        if(ctx.checkSelfPermission(ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){
            send(null,"請在手機授權精確定位");return
        }
        val providers=listOf("fused","network","gps").filter { it in manager.getProviders(true) }
        for(provider in providers)try {
            manager.requestLocationUpdates(provider,1000L,0f,this,Looper.getMainLooper())
            active=true
            val l=manager.getLastKnownLocation(provider)?:continue
            if(fix(l,true).valid() && l.elapsedRealtimeNanos>(last?.elapsedRealtimeNanos?:0L)){
                last=l;cached=true
            }
        } catch(_:SecurityException){} catch(_:IllegalArgumentException){}
        if(active)refresh.run() else send(null,"請檢查手機定位設定")
    }
    fun stop(){
        active=false
        handler.removeCallbacks(refresh)
        runCatching { manager.removeUpdates(this) }
        last=null
        cached=false
    }
    override fun onLocationChanged(location:Location){
        if(!active)return
        val current=fix(location,false)
        if(!current.valid())return
        val prev=last?.let { fix(it,cached) }
        if(prev!=null && !cached && (prev.age<current.age || prev.age<5000 && prev.accuracy*2<current.accuracy))return
        cached=false;last=location;refresh.run()
    }
    override fun onProviderEnabled(provider:String){}
    override fun onProviderDisabled(provider:String){if(active && !manager.isLocationEnabled){stop();send(null,"定位已關閉")}}
    @Deprecated("Legacy")
    override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?){}
}
