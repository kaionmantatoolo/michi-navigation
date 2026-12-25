package hk.michi.preview

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.*
import android.graphics.Bitmap
import android.graphics.RectF
import kotlin.math.*

class PhoneMap(context:Context, val onPan:()->Unit, val loaded:(Boolean)->Unit, val pin:(Point)->Unit={}):View(context) {
    val camera=Camera()
    var d=resources.displayMetrics.density
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {strokeJoin=Paint.Join.ROUND;strokeCap=Paint.Cap.ROUND}
    private val outline=Path()
    private var cachedPlan:Plan?=null
    private val projected=Path()
    private val matrix=android.graphics.Matrix()
    private val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
    private val main=android.os.Handler(android.os.Looper.getMainLooper())
    private val renderer=BaseRenderer()
    private var frame:Frame?=null
    private var busy=false
    private var moving=false
    private var ready=false
    var redraw:(()->Unit)?=null
    private fun refresh(){redraw?.invoke()?:postInvalidateOnAnimation()}
    private val settle=Runnable{moving=false;refresh()}
    private fun motion(){
        moving=true
        main.removeCallbacks(settle)
        main.postDelayed(settle,135)
        postInvalidateOnAnimation()
    }
    var marker:Point?=null
        set(value){field=value;invalidate()}
    private var closed=false
    private val loader=Thread {
        val result=runCatching { Shared.load(context.applicationContext) }
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            if(!closed) {
                ready=result.isSuccess
                loaded(result.isSuccess)
                invalidate()
            }
        }
    }.apply { start() }
    fun close(){closed=true;main.removeCallbacks(settle);worker.shutdownNow();frame=null;redraw=null}
    fun zoom(factor:Double){camera.transform(0.0,0.0,factor);motion()}
    private val pinch=ScaleGestureDetector(context,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
        override fun onScale(g:ScaleGestureDetector):Boolean {
            onPan()
            camera.transform((g.focusX-width/2.0)/d,(g.focusY-height/2.0)/d,g.scaleFactor.toDouble())
            motion()
            return true
        }
    })
    private val drag=GestureDetector(context,object:GestureDetector.SimpleOnGestureListener(){
        override fun onLongPress(e:MotionEvent){pin(camera.ground((e.x-width/2.0)/d,(e.y-height/2.0)/d))}
        override fun onDown(e:MotionEvent)=true
        override fun onSingleTapUp(e:MotionEvent)=performClick()
        override fun onDoubleTap(e:MotionEvent):Boolean {
            onPan()
            camera.transform((e.x-width/2.0)/d,(e.y-height/2.0)/d,2.0)
            motion()
            return true
        }
        override fun onScroll(a:MotionEvent?,b:MotionEvent,dx:Float,dy:Float):Boolean {
            if(!pinch.isInProgress && b.pointerCount==1) {
                onPan()
                camera.transform(0.0,0.0,1.0,-dx.toDouble()/d,-dy.toDouble()/d)
                motion()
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

    private data class Shot(val center:Point,val scale:Double,val density:Float,val w:Int,val h:Int,val day:Boolean,val preview:Boolean)
    private data class Frame(val shot:Shot,val image:Bitmap,val ratio:Float)
    private fun schedule(shot:Shot){
        val layers=Shared.layers?:return
        if(closed || !ready)return
        if(busy)return
        busy=true
        worker.execute {
            val ratio=minOf(if(shot.preview)0.52f else 1f,sqrt(3900000.0/(shot.w.toDouble()*shot.h)).toFloat())
            val image=Bitmap.createBitmap(max(1,(shot.w*ratio*1.12f).roundToInt()),max(1,(shot.h*ratio*1.12f).roundToInt()),Bitmap.Config.ARGB_8888)
            val camera=Camera().apply{move(shot.center,shot.scale)}
            try {
                renderer.draw(Canvas(image),camera,shot.day,shot.density*ratio,image.width,image.height,layers)
            } catch(_:InterruptedException){return@execute}
            main.post {
                busy=false
                if(!closed){
                    frame=Frame(shot,image,ratio)
                    refresh()
                }
            }
        }
    }
    override fun onDraw(c:Canvas) {
        if(width<1 || height<1 || closed)return
        val current=Shot(camera.center,camera.scale,d,width,height,Shared.day,moving)
        val old=frame
        val z=camera.scale*d
        val p=camera.center
        fun x(lon:Double)=(width/2.0+(lon-p.x)*z).toFloat()
        fun y(lat:Double)=(height/2.0+(p.y-lat)*z*1.08).toFloat()
        c.drawColor(if(Shared.day)0xffedf2ef.toInt() else 0xff0e202e.toInt())
        if(old!=null){
            val a=old.shot
            val factor=(z/(a.scale*a.density*old.ratio)).toFloat()
            val cx=x(a.center.x);val cy=y(a.center.y)
            val w=old.image.width*factor/2;val h=old.image.height*factor/2
            c.drawBitmap(old.image,null,RectF(cx-w,cy-h,cx+w,cy+h),paint)
        }
        if(old?.shot!=current)schedule(current)
        if(Shared.plan!==cachedPlan){
            cachedPlan=Shared.plan
            outline.rewind()
            cachedPlan?.points?.forEachIndexed { i,a ->
                val u=((a.x-114.17)*10000).toFloat()
                val v=((22.32-a.y)*10800).toFloat()
                if(i==0)outline.moveTo(u,v) else outline.lineTo(u,v)
            }
        }
        cachedPlan?.let { plan ->
            val k=(z/10000).toFloat()
            matrix.setScale(k,k)
            matrix.postTranslate(x(114.17),y(22.32))
            outline.transform(matrix,projected)
            paint.style=Paint.Style.STROKE
            paint.strokeWidth=5*d
            paint.color=if(current.day)0xff005bd2.toInt() else 0xff4de9ce.toInt()
            c.drawPath(projected,paint)
            paint.style=Paint.Style.FILL
            val start=plan.points.first()
            c.drawCircle(x(start.x),y(start.y),6*d,paint)
        }
        Shared.target?.p?.let {
            paint.style=Paint.Style.FILL
            paint.color=-1
            c.drawCircle(x(it.x),y(it.y),9*d,paint)
            paint.color=0xffee5941.toInt()
            c.drawCircle(x(it.x),y(it.y),6*d,paint)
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

private class BaseRenderer {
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

    fun draw(c:Canvas,camera:Camera,dayFlag:Boolean,d:Float,width:Int,height:Int,layers:Layers){
        val day=dayFlag
        val bg=if(day)0xffedf2ef.toInt() else 0xff0e202e.toInt()
        c.drawColor(bg)
        val z=camera.scale*d
        val p=camera.center
        fun x(lon:Double)=(width/2.0+(lon-p.x)*z).toFloat()
        fun y(lat:Double)=(height/2.0+(p.y-lat)*z*1.08).toFloat()
        val halfW=width/(2*z)
        val halfH=height/(2.16*z)
        val atlas=layers
        val outline=Path()
        val terrain=atlas.terrain.visible(p,halfW,halfH)
        val shapes=if(camera.scale>=18000)atlas.buildings.visible(p,halfW,halfH)+terrain else terrain
        for(shape in shapes){
            if(Thread.interrupted())throw InterruptedException()
            if(shape.kind==4 && camera.scale<18000)continue
            val r=shape.road
            if(r.east<p.x-halfW || r.west>p.x+halfW || r.north<p.y-halfH || r.south>p.y+halfH)continue
            val v=r.xy
            outline.rewind()
            outline.moveTo(x(v[0].toDouble()),y(v[1].toDouble()))
            for(i in 2 until v.size step 2)outline.lineTo(x(v[i].toDouble()),y(v[i+1].toDouble()))
            paint.style=if(shape.kind==1)Paint.Style.STROKE else Paint.Style.FILL
            paint.strokeWidth=1.6f*d
            paint.color=when(shape.kind){
                1 -> if(day)0xff509cc4.toInt() else 0xff3475a1.toInt()
                2 -> if(day)0xffb8dbf5.toInt() else 0xff123c59.toInt()
                3 -> if(day)0xffc3e3ca.toInt() else 0xff153e39.toInt()
                else -> if(day)0xffd6dddf.toInt() else 0xff213642.toInt()
            }
            c.drawPath(outline,paint)
        }
        paths.forEach { it.rewind() }
        for(road in atlas.streets.visible(p,halfW,halfH)) {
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
            paint.color=if(day)intArrayOf(0xffc2c9ca.toInt(),0xff91a8af.toInt(),0xff587790.toInt())[tier] else palette[tier]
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
            paint.color=bg
            c.drawText(name,px,py,paint)
            paint.style=Paint.Style.FILL
            paint.color=if(day)0xff203541.toInt() else 0xffe2f0fa.toInt()
            c.drawText(name,px,py,paint)
        }
        paint.textSize=12*d
        if(camera.scale>=6500)for(a in atlas.labels.visible(p,halfW,halfH)){
            if(placed.size>38)break
            if(a.rank==3 && camera.scale<27000 || a.rank==2 && camera.scale<11000)continue
            if(abs(a.p.x-p.x)>halfW || abs(a.p.y-p.y)>halfH)continue
            val px=x(a.p.x);val py=y(a.p.y)
            if(placed.any{abs(x(it.x)-px)<115*d && abs(y(it.y)-py)<29*d})continue
            val name=a.name.substringBefore(" · ").take(14)
            if(px<paint.measureText(name)/2 || px>width-paint.measureText(name)/2)continue
            placed.add(a.p)
            paint.style=Paint.Style.STROKE;paint.strokeWidth=4*d;paint.color=bg
            c.drawText(name,px,py,paint)
            paint.style=Paint.Style.FILL
            paint.color=if(day)0xff183943.toInt() else 0xffcce0ea.toInt()
            c.drawText(name,px,py,paint)
        }
    }
}
