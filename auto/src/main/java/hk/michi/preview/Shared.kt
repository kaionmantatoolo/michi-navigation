package hk.michi.preview

import android.content.Context
import java.io.DataInputStream

object Shared {
    @Volatile var layers:Layers?=null
        private set
    private var roads:List<Road>?=null
    @Volatile var atlas:Atlas?=null
        private set
    @Synchronized fun load(ctx:Context):List<Road> {
        roads?.let{return it}
        val base=readRoads(DataInputStream(ctx.assets.open("hk-roads.bin").buffered()))
        atlas=DataInputStream(ctx.assets.open("atlas.bin").buffered()).use { Atlas(it) }
        layers=Layers(base,requireNotNull(atlas))
        roads=base
        return base
    }
    var target:Place?=null
    var plan:Plan?=null
    var day=false
    val listeners=mutableSetOf<()->Unit>()
    fun notifyViews(){listeners.toList().forEach{it()}}
    fun select(place:Place?,route:Plan?=null){
        target=place
        plan=route
        notifyViews()
    }
    fun fit(camera:Camera,w:Double,h:Double){
        val points=plan?.points
        if(points==null){target?.let{camera.move(it.p,17000.0)};return}
        val left=points.minOf{it.x};val right=points.maxOf{it.x}
        val top=points.maxOf{it.y};val bottom=points.minOf{it.y}
        camera.move(Point((left+right)/2,(top+bottom)/2),minOf(w/(right-left+0.002),h/(1.08*(top-bottom)+0.002))*0.72)
    }
}
