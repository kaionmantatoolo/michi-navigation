package hk.michi.preview
import org.junit.Test
import org.junit.Assert.*

class GridTest {
    @Test fun deduplicateAndCull(){
        val items=listOf(114.17,114.18,114.51)
        val grid=Grid(items){doubleArrayOf(it-0.012,it+0.012,22.31,22.33)}
        assertEquals(items.take(2),grid.visible(Point(114.17,22.32),0.02,0.02).toList())
    }
    @Test fun keepUserZoom(){
        val camera=Camera()
        camera.transform(0.0,0.0,3.0)
        repeat(50){camera.move(Point(114.17+it*0.00001,22.32))}
        assertEquals(14400.0,camera.scale,0.001)
    }
}
