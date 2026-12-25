package hk.michi.preview

import org.junit.Test
import org.junit.Assert.*
import java.io.*

class RoadTest {
    @Test fun turns() {
        assertEquals(0,Demo.sample(332).first)
        assertEquals(1,Demo.sample(333).first)
        assertEquals(2,Demo.sample(745).first)
        assertEquals(3,Demo.sample(1078).first)
        assertEquals(Demo.route.last(),Demo.sample(9999).second)
    }
    @Test fun bounds() {
        assertTrue(Point(114.17,22.32).inHK())
        assertFalse(Point(0.0,0.0).inHK())
    }
    @Test fun roads() {
        val data=File("../app/src/main/assets/hk-roads.bin").inputStream().buffered()
        assertEquals(42998,readRoads(DataInputStream(data)).size)
    }
    @Test(expected=IllegalArgumentException::class) fun malformed() {
        readRoads(DataInputStream(ByteArray(8).inputStream()))
    }
}
