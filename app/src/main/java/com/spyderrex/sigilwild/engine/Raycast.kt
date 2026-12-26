package com.spyderrex.sigilwild.engine

import kotlin.math.abs
import kotlin.math.floor

class RayHit {
    var hit = false
    var x = 0; var y = 0; var z = 0       // block hit
    var nx = 0; var ny = 0; var nz = 0    // face normal (place position = hit + normal)
    var dist = 0f
    var block = 0
    var water = false; var wx = 0; var wy = 0; var wz = 0
}

object Raycast {
    /** Voxel DDA. Targets anything that isn't air or water; remembers the first water crossed. */
    fun cast(w: World, ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float, maxDist: Float, out: RayHit, skip: ((Int, Int, Int, Int, Float) -> Boolean)? = null): RayHit {
        out.hit = false; out.water = false
        var x = floor(ox).toInt(); var y = floor(oy).toInt(); var z = floor(oz).toInt()
        val sx = if (dx > 0) 1 else -1; val sy = if (dy > 0) 1 else -1; val sz = if (dz > 0) 1 else -1
        val tdx = if (dx != 0f) abs(1f / dx) else Float.MAX_VALUE
        val tdy = if (dy != 0f) abs(1f / dy) else Float.MAX_VALUE
        val tdz = if (dz != 0f) abs(1f / dz) else Float.MAX_VALUE
        var tmx = if (dx > 0) (x + 1 - ox) * tdx else if (dx < 0) (ox - x) * tdx else Float.MAX_VALUE
        var tmy = if (dy > 0) (y + 1 - oy) * tdy else if (dy < 0) (oy - y) * tdy else Float.MAX_VALUE
        var tmz = if (dz > 0) (z + 1 - oz) * tdz else if (dz < 0) (oz - z) * tdz else Float.MAX_VALUE
        var t = 0f; var fx = 0; var fy = 0; var fz = 0
        while (t <= maxDist) {
            val id = w.get(x, y, z)
            if (id < 0) return out
            if (id == B.WATER) {
                if (!out.water) { out.water = true; out.wx = x; out.wy = y; out.wz = z }
            } else if (id == B.AIR && y > 0 && Props.tall[w.get(x, y - 1, z) and 255]) {
                // the upper half of something tall is still that thing
                out.hit = true; out.x = x; out.y = y - 1; out.z = z; out.nx = fx; out.ny = 0; out.nz = fz; out.dist = t; out.block = w.get(x, y - 1, z)
                return out
            } else if (id != B.AIR && (skip == null || !skip(x, y, z, id, t))) {
                out.hit = true; out.x = x; out.y = y; out.z = z
                out.nx = fx; out.ny = fy; out.nz = fz; out.dist = t; out.block = id
                return out
            }
            if (tmx < tmy && tmx < tmz) { x += sx; t = tmx; tmx += tdx; fx = -sx; fy = 0; fz = 0 }
            else if (tmy < tmz) { y += sy; t = tmy; tmy += tdy; fx = 0; fy = -sy; fz = 0 }
            else { z += sz; t = tmz; tmz += tdz; fx = 0; fy = 0; fz = -sz }
        }
        return out
    }
}
