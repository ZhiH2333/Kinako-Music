import com.example.music.RepeatMode
import com.example.music.playback.*
fun permutations(ids:List<String>):List<List<String>> =
    if(ids.isEmpty()) listOf(emptyList()) else ids.flatMap { x -> permutations(ids-x).map { listOf(x)+it } }
fun main() = with(QueueEngine) {
    val ids=listOf("A","B","C","D")
    val totals=mutableMapOf<String,Int>()
    val fails=mutableMapOf<String,Int>()
    fun checkCase(name:String,ok:Boolean) {
        totals[name]=(totals[name]?:0)+1
        if(!ok) fails[name]=(fails[name]?:0)+1
    }
    for(order in permutations(ids)) {
        val q=QueueSnapshot(ids,0,RepeatMode.Shuffle,order.map(ids::indexOf))
        for(i in 1..3) {
            checkCase("remove",orderedIds(removeAt(q,i))==order-order[i])
            for(j in 1..3) if(i!=j) {
                val expected=order.toMutableList()
                expected.add(j,expected.removeAt(i))
                checkCase("move",orderedIds(move(q,i,j))==expected)
            }
        }
        checkCase("playNext",orderedIds(playNext(q,"E"))==order.toMutableList().apply{add(1,"E")})
        checkCase("append",orderedIds(append(q,"E"))==order+"E")
    }
    totals.forEach { (k,v) -> println("$k failed ${fails[k]?:0}/$v") }
}
