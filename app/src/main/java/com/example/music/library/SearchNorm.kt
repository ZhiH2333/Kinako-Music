package com.example.music.library

object SearchNorm {
    private val traditional = mapOf(
        '樂' to '乐', '專' to '专', '輯' to '辑', '與' to '与', '為' to '为',
        '東' to '东', '風' to '风', '愛' to '爱', '夢' to '梦', '華' to '华',
        '語' to '语', '國' to '国', '際' to '际', '電' to '电', '視' to '视',
        '聽' to '听', '聲' to '声', '無' to '无', '後' to '后', '來' to '来',
        '時' to '时', '間' to '间', '長' to '长', '門' to '门', '開' to '开',
        '關' to '关', '點' to '点', '對' to '对', '會' to '会', '這' to '这',
        '還' to '还', '個' to '个', '們' to '们', '說' to '说', '話' to '话',
    )

    fun normalize(raw: String): String {
        val half = buildString(raw.length) {
            raw.forEach { ch ->
                val mapped = when (ch) {
                    in 'Ａ'..'Ｚ' -> 'A' + (ch - 'Ａ')
                    in 'ａ'..'ｚ' -> 'a' + (ch - 'ａ')
                    in '０'..'９' -> '0' + (ch - '０')
                    '　' -> ' '
                    else -> ch
                }
                append(traditional[mapped] ?: mapped)
            }
        }
        return half.lowercase().trim()
    }

    fun score(query: String, title: String, artist: String, album: String, lyrics: String, aliases: String = ""): Int {
        val q = normalize(query)
        if (q.isEmpty()) return 0
        val fields = listOf(title, artist, album, aliases, lyrics).map(::normalize)
        return when {
            fields[0] == q -> 100
            fields[0].startsWith(q) -> 80
            fields[1] == q || fields[2] == q -> 70
            fields.any { it.contains(q) } -> 40
            else -> 0
        }
    }
}
