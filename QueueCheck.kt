import com.example.music.RepeatMode
import com.example.music.playback.*
fun main() {
    val q = QueueSnapshot(listOf("A","B","C"),0,RepeatMode.Shuffle,listOf(0,2,1))
    with(QueueEngine) {
        println("Before " + orderedIds(q))
        println("Remove visible C at 1 " + orderedIds(removeAt(q,1)))
        println("Move visible C 1 to 2 " + orderedIds(move(q,1,2)))
        println("Play D next " + orderedIds(playNext(q,"D")))
        println("Remove current B in sequential " + removeAt(q.copy(index=1, repeatMode=RepeatMode.Sequential, shuffleOrder=emptyList()),1).currentId)
    }
}
