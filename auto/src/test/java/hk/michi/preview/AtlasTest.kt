package hk.michi.preview

import org.junit.Test
import org.junit.Assert.*
import java.io.*

class AtlasTest {
    @Test fun locationPolicy(){
        val here=Point(114.17,22.32)
        assertFalse(Fix(here,1000,12f,true).precise())
        assertFalse(Fix(here,120001,12f,true).valid())
        assertFalse(Fix(here,15001,10f,false).valid())
        assertTrue(Fix(here,1000,12f,false).precise())
        assertFalse(Fix(here,500,200f,false).precise())
    }
    @Test fun hongKong(){
        val atlas=DataInputStream(File("src/main/assets/atlas.bin").inputStream().buffered()).use {Atlas(it)}
        val start=Point(114.169,22.319)
        assertTrue(atlas.search("旺角",start).isNotEmpty())
        assertTrue(atlas.search("Nathan Road",start).isNotEmpty())
        val plan=atlas.route(start,Point(114.172,22.298))
        assertNotNull(plan)
        assertTrue(plan!!.metres in 2000..15000)
        assertTrue(plan.streets.isNotEmpty())
        val a=atlas.search("旺角",start).first()
        val b=atlas.search("尖沙咀",start).first()
        assertNotNull(atlas.route(a.p,b.p))
        assertNull(atlas.route(a.p,a.p))
        assertNull(atlas.route(Point(0.0,0.0),start))
    }
}
