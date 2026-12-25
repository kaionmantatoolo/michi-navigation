package hk.michi.preview

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import androidx.core.graphics.PathParser

class Glyph(key:String,private val size:Int):Drawable(){
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        strokeWidth=2f;style=Paint.Style.STROKE;strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND
    }
    private val path=PathParser.createPathFromPathData(when(key){
        "search"->"M17 10 A7 7 0 1 1 3 10 A7 7 0 1 1 17 10 M15 15 L21 21"
        "gps"->"M20 12 A8 8 0 1 1 4 12 A8 8 0 1 1 20 12 M12 1 V5 M12 19 V23 M1 12 H5 M19 12 H23 M14 12 A2 2 0 1 1 10 12 A2 2 0 1 1 14 12"
        "star"->"M12 2 L15 8.5 L22 9.5 L17 14.5 L18 22 L12 18.5 L6 22 L7 14.5 L2 9.5 L9 8.5 Z"
        "route"->"M3 18 H16 Q22 18 22 14 Q22 10 16 10 H8 Q3 10 3 6 Q3 3 8 3 H15 M13 15 L17 18 L13 21"
        "plus"->"M5 12 H19 M12 5 V19"
        "minus"->"M5 12 H19"
        "fit"->"M3 9 V3 H9 M15 3 H21 V9 M21 15 V21 H15 M9 21 H3 V15"
        "moon"->"M20 15 A9 9 0 0 1 9 3 A9.5 9.5 0 1 0 20 15 Z"
        else->"M17 12 A5 5 0 1 1 7 12 A5 5 0 1 1 17 12 M12 1 V3 M12 21 V23 M1 12 H3 M21 12 H23 M4 4 L6 6 M18 18 L20 20 M4 20 L6 18 M18 6 L20 4"
    })
    override fun draw(c:Canvas){val s=c.save();c.translate(bounds.left.toFloat(),bounds.top.toFloat());c.scale(bounds.width()/24f,bounds.height()/24f);c.drawPath(path,pen);c.restoreToCount(s)}
    override fun getIntrinsicWidth()=size
    override fun getIntrinsicHeight()=size
    override fun setAlpha(a:Int){pen.alpha=a}
    override fun setColorFilter(f:ColorFilter?){pen.colorFilter=f}
    @Deprecated("Deprecated in API 29")
    override fun getOpacity()=PixelFormat.TRANSLUCENT
}
