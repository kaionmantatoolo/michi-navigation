package hk.michi.preview

import kotlin.math.floor

/** 0.01 degree buckets. Features spanning many cells are checked once per query. */
class Grid<T>(val values:List<T>, bounds:(T)->DoubleArray) {
    private val buckets=HashMap<Long,IntArray>()
    private val large:IntArray
    private fun cell(v:Double)=floor(v*100).toInt()
    private fun key(x:Int,y:Int)=(x.toLong() shl 32) or (y.toLong() and 0xffffffffL)
    init {
        val staging=HashMap<Long,MutableList<Int>>()
        val overflow=mutableListOf<Int>()
        values.forEachIndexed { i,v->
            val b=bounds(v)
            val l=cell(b[0]);val r=cell(b[1]);val s=cell(b[2]);val n=cell(b[3])
            if((r-l+1)*(n-s+1)>64)overflow.add(i)
            else for(x in l..r)for(y in s..n)staging.getOrPut(key(x,y)){mutableListOf()}.add(i)
        }
        large=overflow.toIntArray()
        for((k,a) in staging)buckets[k]=a.toIntArray()
    }
    fun visible(p:Point,w:Double,h:Double):Sequence<T>{
        val found=java.util.BitSet(values.size)
        for(i in large)found.set(i)
        for(x in cell(p.x-w)..cell(p.x+w))for(y in cell(p.y-h)..cell(p.y+h)){
            val b=buckets[key(x,y)]?:continue
            for(i in b)found.set(i)
        }
        return sequence {
            var i=found.nextSetBit(0)
            while(i>=0){yield(values[i]);i=found.nextSetBit(i+1)}
        }
    }
}
fun Road.bounds()=doubleArrayOf(west.toDouble(),east.toDouble(),south.toDouble(),north.toDouble())
class Layers(roads:List<Road>,atlas:Atlas){
    val streets=Grid(roads){it.bounds()}
    val terrain=Grid(atlas.shapes.filter{it.kind!=4}){it.road.bounds()}
    val buildings=Grid(atlas.shapes.filter{it.kind==4}){it.road.bounds()}
    val labels=Grid(atlas.labels){doubleArrayOf(it.p.x,it.p.x,it.p.y,it.p.y)}
}
