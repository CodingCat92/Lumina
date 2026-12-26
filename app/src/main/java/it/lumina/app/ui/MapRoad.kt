package it.lumina.app.ui

import androidx.compose.ui.geometry.Offset
import kotlin.math.*

/** Survey of the paving, in the coordinates of the 1586 x 992 illustration.
 * Distances are measured along the curves so tight turns never accelerate the feet. */
internal object MapRoad {
    const val WIDTH = 1586f
    const val HEIGHT = 992f

    private class Trace(first: Offset) {
        private val nodes = mutableListOf(first)
        private val distances = mutableListOf(0f)
        val length get() = distances.last()

        fun segment(x1:Int, y1:Int, x2:Int, y2:Int, x3:Int, y3:Int) {
            val a = nodes.last()
            val b = Offset(x1.toFloat(), y1.toFloat())
            val c = Offset(x2.toFloat(), y2.toFloat())
            val d = Offset(x3.toFloat(), y3.toFloat())
            for (i in 1..48) {
                val t = i / 48f
                val s = 1f - t
                val p = a*(s*s*s) + b*(3*s*s*t) + c*(3*s*t*t) + d*(t*t*t)
                distances += length + (p - nodes.last()).getDistance()
                nodes += p
            }
        }

        fun at(distance: Float): Offset {
            if (distance <= 0f) return nodes.first()
            if (distance >= length) return nodes.last()
            val i = distances.binarySearch(distance)
            if (i >= 0) return nodes[i]
            val right = -i-1
            val left = right-1
            val t = (distance-distances[left])/(distances[right]-distances[left])
            return nodes[left] + (nodes[right]-nodes[left])*t
        }
    }

    private val road = Trace(Offset(365f,234f)).apply {
        segment(382,253,325,286,483,298)
        segment(578,302,650,245,816,256)
        segment(1002,269,1163,334,1053,393)
        segment(962,441,1041,469,1173,500)
        segment(1247,513,1281,502,1317,492)
    }
    val pavilion = road.length
    init {
        road.apply {
            segment(1294,505,1279,506,1238,513)
            segment(1314,538,1358,591,1169,628)
            segment(990,663,753,686,753,778)
            segment(763,818,745,826,659,836)
            segment(553,853,418,871,364,796)
        }
    }
    val end = road.length
    fun point(distance: Float) = road.at(distance)
    fun facing(distance: Float): Float {
        val d = point(distance+32f) - point(distance-32f)
        return (d.x / d.getDistance().coerceAtLeast(.001f)).coerceIn(-1f, 1f)
    }
    /** Keep the three landmark doors as anchors, independent of the teacher's unit count. */
    fun stop(index: Int, count: Int): Float {
        if (count < 2) return 0f
        val middle = count / 2
        if (index <= middle) return pavilion * (index.toFloat()/middle)
        return pavilion + (end-pavilion) * ((index-middle).toFloat()/(count-1-middle))
    }

    // Different depth on the high bridge and near the bottom of the steps.
    fun perspective(y: Float) = (.69f + .50f*y/HEIGHT).coerceIn(.75f,1.15f)
    fun cycles(length: Float) = max(1, (length / 110f).roundToInt())
    fun duration(length: Float) = (length * 4.0f).roundToInt().coerceIn(580,6200)
}
