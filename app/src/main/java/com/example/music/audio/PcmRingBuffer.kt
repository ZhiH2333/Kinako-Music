package com.example.music.audio

class PcmRingBuffer(private val capacity: Int) {
    private val data = FloatArray(capacity)
    private var write = 0
    private var filled = 0

    @Synchronized
    fun write(samples: FloatArray, count: Int = samples.size) {
        val n = count.coerceAtMost(samples.size)
        for (i in 0 until n) {
            data[write] = samples[i]
            write = (write + 1) % capacity
            if (filled < capacity) filled += 1
        }
    }

    @Synchronized
    fun snapshot(out: FloatArray): Int {
        val n = minOf(filled, out.size)
        var index = (write - filled + capacity) % capacity
        val skip = filled - n
        repeat(skip) { index = (index + 1) % capacity }
        for (i in 0 until n) {
            out[i] = data[index]
            index = (index + 1) % capacity
        }
        return n
    }

    @Synchronized
    fun clear() {
        write = 0
        filled = 0
    }

    @Synchronized
    fun size(): Int = filled
}
