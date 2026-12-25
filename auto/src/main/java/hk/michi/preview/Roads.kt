package hk.michi.preview

import java.io.DataInputStream
import kotlin.math.*

data class Point(val x: Double, val y: Double) {
    fun inHK() = x in 113.80..114.52 && y in 22.14..22.58
}
data class Road(val tier:Int, val xy:FloatArray) {
    val west = xy.indices.step(2).minOf { xy[it] }
    val east = xy.indices.step(2).maxOf { xy[it] }
    val south = xy.indices.step(2).minOf { xy[it+1] }
    val north = xy.indices.step(2).maxOf { xy[it+1] }
}
fun readRoads(input:DataInputStream):List<Road> = input.use { stream ->
    require(stream.readInt()==0x4d434831)
    List(stream.readInt().also { require(it in 1..100000) }) {
        check(!Thread.currentThread().isInterrupted)
        val tier=stream.readUnsignedByte()
        require(tier in 0..2)
        val size=stream.readInt()
        require(size in 1..20000)
        Road(tier,FloatArray(size*2){stream.readFloat().also { require(it.isFinite()) }})
    }.also { require(stream.read()==-1) }
}

// Synthetic north-up exercise, independent of the OSM geometry.
object Demo {
    val route=listOf(Point(114.17,22.31),Point(114.17,22.313),Point(114.174,22.313),Point(114.174,22.316))
    val lengths=listOf(333,412,333)
    val total=lengths.sum()
    fun sample(metres:Int):Pair<Int,Point> {
        var remaining=metres.coerceIn(0,total)
        for ((i,len) in lengths.withIndex()) {
            if(remaining<len) {
                val a=route[i]
                val b=route[i+1]
                val f=remaining.toDouble()/len
                return i to Point(a.x+(b.x-a.x)*f,a.y+(b.y-a.y)*f)
            }
            remaining-=len
        }
        return 3 to route.last()
    }
}
