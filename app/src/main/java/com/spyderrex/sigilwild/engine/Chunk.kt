package com.spyderrex.sigilwild.engine

/** A 16 x 96 x 16 column of blocks. */
class Chunk(val cx: Int, val cz: Int) {
    companion object {
        const val S = 16
        const val H = 96
        const val SEA = 30
        fun key(cx: Int, cz: Int): Long = (cx.toLong() shl 32) or (cz.toLong() and 0xffffffffL)
        fun keyX(k: Long) = (k shr 32).toInt()
        fun keyZ(k: Long) = k.toInt()
        fun idx(x: Int, y: Int, z: Int) = (y * S + z) * S + x
    }

    val blocks = ByteArray(S * H * S)
    /** Highest block that blocks the sky, per column (-1 if none). */
    val height = IntArray(S * S)
    @Volatile var generated = false
    /** Bumped on every edit; the mesher rebuilds when it changes. */
    @Volatile var version = 0
    @Volatile var meshedVersion = -1
    @Volatile var meshing = false
    /** Bumped when light from a neighbor may have changed. */
    @Volatile var lightDirty = 0
    /** When a quiet change here is due to be drawn (nanoseconds), or never. */
    @Volatile var due = Long.MAX_VALUE
    /** Which version of it is on the map. */
    @Volatile var mapped = -1

    fun get(x: Int, y: Int, z: Int): Int = if (y < 0 || y >= H) (if (y < 0) B.BEDROCK else B.AIR) else blocks[idx(x, y, z)].toInt() and 255

    fun setRaw(x: Int, y: Int, z: Int, id: Int) { if (y in 0 until H) blocks[idx(x, y, z)] = id.toByte() }

    fun recomputeHeight(x: Int, z: Int) {
        var y = H - 1
        while (y >= 0 && !B.opaque[blocks[idx(x, y, z)].toInt() and 255]) y--
        height[z * S + x] = y
    }

    fun recomputeHeights() { for (z in 0 until S) for (x in 0 until S) recomputeHeight(x, z) }
}
