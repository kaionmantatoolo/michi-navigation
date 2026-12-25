package hk.michi.preview

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.*
import java.io.DataInputStream
import kotlin.math.*

class PhoneMap(context:Context, val onPan:()->Unit, val loaded:(Boolean)->Unit):View(context) {
    val camera=Camera()
    private val d=resources.displayMetrics.density
    private var roads=emptyList<Road>()
    private val paths=Array(3){Path()}
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeJoin=Paint.Join.ROUND
        strokeCap=Paint.Cap.ROUND
        textAlign=Paint.Align.CENTER
    }
    private val palette=intArrayOf(0xff304858.toInt(),0xff507083.toInt(),0xff95bace.toInt())
    private val labels=listOf(
        "旺角" to Point(114.169,22.319),"尖沙咀" to Point(114.172,22.298),
        "中環" to Point(114.158,22.282),"觀塘" to Point(114.225,22.312),
        "沙田" to Point(114.188,22.382),"荃灣" to Point(114.117,22.37),
        "元朗" to Point(114.03,22.444),"屯門" to Point(113.976,22.393),
        "東涌" to Point(113.941,22.29),"將軍澳" to Point(114.26,22.308),
        "北角" to Point(114.20,22.291),"大埔" to Point(114.166,22.45)
    )
    var marker:Point?=null
        set(value){field=value;invalidate()}
    private var closed=false
    private val loader=Thread {
        val result=runCatching { readRoads(DataInputStream(context.assets.open("hk-roads.bin").buffered())) }
        post {
            if(!closed) {
                roads=result.getOrDefault(emptyList())
                loaded(result.isSuccess)
                invalidate()
            }
        }
    }.apply { start() }
    fun close(){closed=true;loader.interrupt()}
    fun zoom(factor:Double){camera.transform(0.0,0.0,factor);invalidate()}
    private val pinch=ScaleGestureDetector(context,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
        override fun onScale(g:ScaleGestureDetector):Boolean {
            onPan()
            camera.transform((g.focusX-width/2.0)/d,(g.focusY-height/2.0)/d,g.scaleFactor.toDouble())
            invalidate()
            return true
        }
    })
    private val drag=GestureDetector(context,object:GestureDetector.SimpleOnGestureListener(){
        override fun onDown(e:MotionEvent)=true
        override fun onSingleTapUp(e:MotionEvent)=performClick()
        override fun onDoubleTap(e:MotionEvent):Boolean {
            onPan()
            camera.transform((e.x-width/2.0)/d,(e.y-height/2.0)/d,2.0)
            invalidate()
            return true
        }
        override fun onScroll(a:MotionEvent?,b:MotionEvent,dx:Float,dy:Float):Boolean {
            if(!pinch.isInProgress && b.pointerCount==1) {
                onPan()
                camera.transform(0.0,0.0,1.0,-dx.toDouble()/d,-dy.toDouble()/d)
                invalidate()
            }
            return true
        }
    })
    override fun performClick():Boolean { super.performClick();return true }
    override fun onTouchEvent(event:MotionEvent):Boolean {
        pinch.onTouchEvent(event)
        drag.onTouchEvent(event)
        return true
    }
    override fun onDraw(c:Canvas) {
        c.drawColor(0xff0e202e.toInt())
        val z=camera.scale*d
        val p=camera.center
        fun x(lon:Double)=(width/2.0+(lon-p.x)*z).toFloat()
        fun y(lat:Double)=(height/2.0+(p.y-lat)*z*1.08).toFloat()
        val halfW=width/(2*z)
        val halfH=height/(2.16*z)
        paths.forEach { it.rewind() }
        for(road in roads) {
            if(road.east<p.x-halfW || road.west>p.x+halfW || road.north<p.y-halfH || road.south>p.y+halfH)continue
            if(road.tier==0 && camera.scale<7000 || road.tier==1 && camera.scale<1400)continue
            val path=paths[road.tier]
            val v=road.xy
            path.moveTo(x(v[0].toDouble()),y(v[1].toDouble()))
            for(i in 2 until v.size step 2)path.lineTo(x(v[i].toDouble()),y(v[i+1].toDouble()))
        }
        paint.style=Paint.Style.STROKE
        val weight=(camera.scale/4800).pow(0.42).coerceIn(0.32,2.5).toFloat()
        paths.forEachIndexed { tier,path ->
            paint.color=palette[tier]
            paint.strokeWidth=(1f+0.65f*tier)*weight*d
            c.drawPath(path,paint)
        }
        paint.textSize=14*d
        val placed=mutableListOf<Point>()
        for((name,at) in labels) {
            val px=x(at.x);val py=y(at.y)
            if(px !in 24*d..width-24*d || py !in 16*d..height-10*d)continue
            if(placed.any { abs(x(it.x)-px)<60*d && abs(y(it.y)-py)<26*d })continue
            placed.add(at)
            paint.style=Paint.Style.STROKE
            paint.strokeWidth=4*d
            paint.color=0xff0e202e.toInt()
            c.drawText(name,px,py,paint)
            paint.style=Paint.Style.FILL
            paint.color=0xffe2f0fa.toInt()
            c.drawText(name,px,py,paint)
        }
        marker?.let {
            paint.style=Paint.Style.FILL
            val px=x(it.x);val py=y(it.y)
            paint.color=0x554ce6ca
            c.drawCircle(px,py,21*d,paint)
            paint.color=-1
            c.drawCircle(px,py,10*d,paint)
            paint.color=0xff00a98b.toInt()
            c.drawCircle(px,py,7*d,paint)
        }
    }
}
