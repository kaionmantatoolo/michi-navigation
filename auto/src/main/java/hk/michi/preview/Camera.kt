package hk.michi.preview

class Camera {
    var center = Point(114.17,22.32)
        private set
    var scale = 4800.0
        private set
    fun move(p:Point, zoom:Double=scale) {
        center=Point(p.x.coerceIn(113.8,114.52),p.y.coerceIn(22.14,22.58))
        scale=zoom.coerceIn(550.0,120000.0)
    }
    // Offsets from screen centre in dp. Preserve the ground point under the pinch.
    fun ground(x:Double,y:Double)=Point(center.x+x/scale,center.y-y/(scale*1.08))
    fun transform(x:Double,y:Double,factor:Double,dx:Double=0.0,dy:Double=0.0) {
        val anchor=ground(x,y)
        val next=(scale*factor).coerceIn(550.0,120000.0)
        move(Point(anchor.x-(x+dx)/next,anchor.y+(y+dy)/(next*1.08)),next)
    }
}
