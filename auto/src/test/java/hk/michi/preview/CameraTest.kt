package hk.michi.preview

import org.junit.Assert.*
import org.junit.Test

class CameraTest {
    @Test fun pinchKeepsAnchor(){
        val c=Camera()
        val a=c.ground(60.0,-30.0)
        c.transform(60.0,-30.0,1.9)
        val b=c.ground(60.0,-30.0)
        assertEquals(a.x,b.x,1e-9)
        assertEquals(a.y,b.y,1e-9)
    }
    @Test fun panAndBounds(){
        val c=Camera()
        c.transform(0.0,0.0,1.0,50.0,60.0)
        assertTrue(c.center.x<114.17 && c.center.y>22.32)
        c.move(Point(-1.0,85.0),1e8)
        assertTrue(c.center.inHK())
        assertEquals(120000.0,c.scale,0.0)
    }
}
