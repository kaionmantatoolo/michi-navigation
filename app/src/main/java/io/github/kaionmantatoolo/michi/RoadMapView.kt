package io.github.kaionmantatoolo.michi

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import java.io.BufferedInputStream
import java.io.DataInputStream
import kotlin.math.pow
import kotlin.math.min
import kotlin.math.max

/** Offline road geometry renderer. No routing, location, network or vehicle API. */
class RoadMapView(context: Context) : View(context) {
    private data class Feature(val tier: Int, val xy: FloatArray, val minX: Float, val minY: Float, val maxX: Float, val maxY: Float)
    private var features: List<Feature> = emptyList()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val paths = Array(8) { Path() }
    private var centerLon=114.17
    private var centerLat=22.32
    private var zoom=11.4
    private var day=false
    private var real=true
    private var lastX=0f
    private var lastY=0f
    private var generation=0
    private var active=true
    private var openThread: Thread?=null
    private val detector=ScaleGestureDetector(context,object: ScaleGestureDetector.SimpleOnScaleGestureListener(){
        override fun onScale(d: ScaleGestureDetector): Boolean {
            val old=scale()
            val x=d.focusX-width/2f
            val y=d.focusY-height/2f
            val oldLon=centerLon+x/old
            val oldLat=centerLat-y/(old*1.08)
            zoom=(zoom+kotlin.math.log2(d.scaleFactor.toDouble())).coerceIn(9.0,18.0)
            val new=scale()
            centerLon=oldLon-x/new
            centerLat=oldLat+y/(new*1.08)
            clamp(); invalidate()
            return true
        }
    })
    private fun scale()= (256.0 * 2.0.pow(zoom) / 360.0).toFloat()
    private fun clamp(){
        centerLon=centerLon.coerceIn(113.65,114.70)
        centerLat=centerLat.coerceIn(22.05,22.65)
    }
    fun center(lat:Double,lon:Double,z:Double){
        centerLat=lat; centerLon=lon; zoom=z.coerceIn(9.0,18.0); clamp(); invalidate()
    }
    fun move(lat:Double,lon:Double){ center(lat,lon,zoom) }
    fun palette(isDay:Boolean){ day=isDay; invalidate() }
    fun load(realRoads:Boolean, callback:(Int,Long?,String?)->Unit){
        real=realRoads; val thisGen=++generation
        val start=android.os.SystemClock.elapsedRealtime()
        features=emptyList(); invalidate()
        openThread?.interrupt()
        openThread=Thread {
            try {
                val out=ArrayList<Feature>()
                DataInputStream(BufferedInputStream(context.assets.open(if(realRoads) "hk-roads.bin" else "demo-roads.bin"))).use { r ->
                    require(r.readInt()==0x4d434831)
                    val count=r.readInt(); require(count in 1..100000)
                    repeat(count) {
                        if(Thread.currentThread().isInterrupted) return@Thread
                        val tier=r.readUnsignedByte(); require(tier in 0..7)
                        val size=r.readInt(); require(size in 1..20000)
                        val xy=FloatArray(size*2)
                        var minX=Float.POSITIVE_INFINITY; var minY=Float.POSITIVE_INFINITY
                        var maxX=Float.NEGATIVE_INFINITY; var maxY=Float.NEGATIVE_INFINITY
                        for(i in 0 until size){
                            val x=r.readFloat(); val y=r.readFloat()
                            require(x.isFinite() && y.isFinite())
                            xy[i*2]=x; xy[i*2+1]=y
                            minX=min(minX,x); minY=min(minY,y); maxX=max(maxX,x); maxY=max(maxY,y)
                        }
                        out.add(Feature(tier,xy,minX,minY,maxX,maxY))
                    }
                    require(r.read()==-1)
                }
                post { if(active && generation==thisGen) {features=out; invalidate(); callback(out.size,android.os.SystemClock.elapsedRealtime()-start,null)} }
            } catch(e:Exception){ post { if(active && generation==thisGen) callback(0,null,e.javaClass.simpleName) } }
        }.also{it.start()}
    }
    override fun onTouchEvent(e:MotionEvent):Boolean {
        detector.onTouchEvent(e)
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{lastX=e.x; lastY=e.y; parent?.requestDisallowInterceptTouchEvent(true);return true}
            MotionEvent.ACTION_MOVE->{
                if(!detector.isInProgress && e.pointerCount==1){
                    centerLon-=(e.x-lastX)/scale()
                    centerLat+=(e.y-lastY)/(scale()*1.08)
                    clamp(); invalidate()
                }
                lastX=e.x;lastY=e.y
            }
            MotionEvent.ACTION_POINTER_UP->{val i=if(e.actionIndex==0) 1 else 0; if(i<e.pointerCount){lastX=e.getX(i);lastY=e.getY(i)}}
            MotionEvent.ACTION_UP->{parent?.requestDisallowInterceptTouchEvent(false);performClick()}
            MotionEvent.ACTION_CANCEL->parent?.requestDisallowInterceptTouchEvent(false)
        }
        return true
    }
    override fun performClick():Boolean{super.performClick();return true}
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        c.drawColor(Color.parseColor(if(day) "#E8EFEE" else "#182630"))
        val z=scale(); val sy=z*1.08f
        val left=centerLon-width/(2*z); val right=centerLon+width/(2*z)
        val bottom=centerLat-height/(2*sy); val top=centerLat+height/(2*sy)
        paths.forEach{it.rewind()}
        var markerX=0f;var markerY=0f;var hasMarker=false
        for(f in features){
            if(f.maxX<left || f.minX>right || f.maxY<bottom || f.minY>top)continue
            if(real && ((f.tier==0 && zoom<13.1)||(f.tier==1&&zoom<10.4)))continue
            val p=paths[f.tier]
            var i=0
            while(i<f.xy.size){
                val x=((f.xy[i]-centerLon)*z+width/2f).toFloat()
                val y=((centerLat-f.xy[i+1])*sy+height/2f).toFloat()
                if(f.tier==4){markerX=x;markerY=y;hasMarker=true}
                else if(i==0)p.moveTo(x,y) else p.lineTo(x,y)
                i+=2
            }
            if(f.tier>=5)p.close()
        }
        val palette=if(day) arrayOf("#B5C3C4","#899DA4","#526E80","#176BC4","#FFFFFF","#F4F1E9","#B7DAEA","#D3E7D1")
              else arrayOf("#3F5660","#617B89","#91AAB7","#63C8FF","#FFFFFF","#25343D","#182A39","#29483E")
        for(t in intArrayOf(5,6,7,0,1,2,3)){
            paint.color=Color.parseColor(palette[t])
            paint.style=if(t>=5)Paint.Style.FILL else Paint.Style.STROKE
            paint.strokeWidth=(when(t){0->1.2f;1->2f;2->3.4f;else->6f})*resources.displayMetrics.density
            c.drawPath(paths[t],paint)
        }
        if(hasMarker){paint.style=Paint.Style.FILL;paint.color=Color.parseColor(palette[3]);c.drawCircle(markerX,markerY,10f*resources.displayMetrics.density,paint);paint.color=Color.WHITE;c.drawCircle(markerX,markerY,6f*resources.displayMetrics.density,paint)}
    }
    fun close(){ active=false; generation++;openThread?.interrupt();features=emptyList() }
}
