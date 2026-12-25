package hk.michi.preview

import java.io.DataInputStream
import java.util.PriorityQueue
import kotlin.math.*

data class Place(val rank:Int,val p:Point,val name:String)
data class Shape(val kind:Int,val road:Road)
data class Plan(val points:List<Point>,val metres:Int,val streets:List<String>)
fun distance(a:Point,b:Point)=hypot((a.x-b.x)*103000,(a.y-b.y)*111200)
class Atlas(s:DataInputStream) {
    private fun string(s:DataInputStream)=ByteArray(s.readUnsignedShort()).also { s.readFully(it) }.decodeToString()
    private fun point(s:DataInputStream)=Point(s.readFloat().toDouble(),s.readFloat().toDouble())
    private val counts=IntArray(6){s.readInt()}
    init {require(counts[0]==0x4d434805)}
    val labels=List(counts[1]){Place(s.readUnsignedByte(),point(s),string(s))}
    val shapes=List(counts[2]){
        val kind=s.readUnsignedByte()
        Shape(kind,Road(0,FloatArray(2*s.readUnsignedShort()){s.readFloat()}))
    }
    private val nodes=Array(counts[3]){point(s)}
    private val head=IntArray(nodes.size){-1}
    private val incoming=BooleanArray(nodes.size)
    private val way=LongArray(counts[4])
    private val names=Array(counts[4]){""}
    private var edges=IntArray(300000)
    private var used=0
    private data class Rule(val a:Long,val b:Long,val only:Boolean)
    private val rules=HashMap<Int,MutableList<Rule>>()
    private fun edge(a:Int,b:Int,w:Int){
        if(used+3>edges.size)edges=edges.copyOf(edges.size*2)
        edges[used]=b;edges[used+1]=w;edges[used+2]=head[a]
        incoming[b]=true
        head[a]=used;used+=3
    }
    init {
        repeat(way.size){i->
            way[i]=s.readLong()
            val both=s.readBoolean()
            val n=s.readInt()
            var a=s.readInt()
            repeat(n-1){
                val b=s.readInt()
                edge(a,b,i)
                if(both)edge(b,a,i)
                a=b
            }
            names[i]=string(s)
        }
        repeat(counts[5]){
            rules.getOrPut(s.readInt()){mutableListOf()}.add(Rule(s.readLong(),s.readLong(),s.readBoolean()))
        }
        require(s.read()==-1)
    }
    fun search(query:String,origin:Point):List<Place>{
        val q=query.trim().replace(" ","")
        if(q.isEmpty())return emptyList()
        return labels.asSequence().filter { it.name.replace(" ","").contains(q,true) }
            .sortedBy {
                val parts=it.name.replace(" ","").split("·")
                distance(origin,it.p)+when {
                    parts.any { name->name.equals(q,true) } -> 0
                    parts.any { name->name.startsWith(q,true) } -> 100000
                    else -> 200000
                }
            }
            .distinctBy { it.name }.take(20).toList()
    }
    private fun nearby(p:Point,start:Boolean):List<Int>{
        val candidates=mutableListOf<Int>()
        for(i in nodes.indices){
            if(if(start)head[i]<0 else !incoming[i])continue
            if(abs(nodes[i].x-p.x)>0.005 || abs(nodes[i].y-p.y)>0.005)continue
            if(distance(nodes[i],p)<=500)candidates.add(i)
        }
        return candidates.sortedBy { distance(nodes[it],p) }.take(12)
    }
    private data class Visit(val node:Int,val via:Int,val d:Double,val score:Double,val prev:Visit?)
    fun route(from:Point,to:Point):Plan? {
        if(distance(from,to)<30)return null
        val starts=nearby(from,true)
        val ends=nearby(to,false)
        if(starts.isEmpty() || ends.isEmpty())return null
        val closest=solve(starts.take(1),ends.take(1).toSet(),to)
        if(closest!=null || Thread.currentThread().isInterrupted)return closest
        return solve(starts,ends.toSet(),to)
    }
    private fun solve(starts:List<Int>,ends:Set<Int>,to:Point):Plan? {
        val open=PriorityQueue<Visit>(compareBy{it.score})
        val seen=DoubleArray(used/3){Double.POSITIVE_INFINITY}
        for(start in starts)open.add(Visit(start,-1,0.0,distance(nodes[start],to),null))
        while(open.isNotEmpty() && !Thread.currentThread().isInterrupted){
            val cur=open.remove()
            if(cur.via>=0 && seen[cur.via/3]<cur.d)continue
            if(cur.node in ends && cur.prev!=null){
                val chain=generateSequence(cur){it.prev}.toList().asReversed()
                return Plan(chain.map{nodes[it.node]},cur.d.roundToInt(),chain.drop(1).map{names[edges[it.via+1]]}.filter{it.isNotBlank()}.fold(mutableListOf<String>()){a,b->if(a.lastOrNull()!=b)a.add(b);a})
            }
            var i=head[cur.node]
            while(i>=0){
                val e=i
                i=edges[e+2]
                val n=edges[e]
                if(n==cur.prev?.node)continue
                if(cur.via>=0 && rules[cur.node]?.any {
                    it.a==way[edges[cur.via+1]] && (it.b==way[edges[e+1]])!=it.only
                }==true)continue
                val d=cur.d+distance(nodes[cur.node],nodes[n])
                if(d>=seen[e/3])continue
                seen[e/3]=d
                open.add(Visit(n,e,d,d+distance(nodes[n],to),cur))
            }
        }
        return null
    }
}
