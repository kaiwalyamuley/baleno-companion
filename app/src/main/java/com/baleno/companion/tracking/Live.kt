package com.baleno.companion.tracking

import kotlinx.coroutines.flow.MutableStateFlow

/** Snapshot of what is happening right now, shown on the home screen. */
data class LiveStatus(
    val tracking: Boolean = false,
    val gpsFix: Boolean = false,
    val speedKmh: Double = 0.0,
    val overspeed: Boolean = false,
    val tripId: Long? = null,
    val tripStart: Long? = null,
    val tripDistanceM: Double = 0.0,
    val tripMaxKmh: Double = 0.0,
    val harshBrakes: Int = 0,
    val harshAccels: Int = 0,
    val overspeedEvents: Int = 0,
    /** Direction of travel in degrees (0 = north), when moving fast enough to know it. */
    val bearing: Float? = null,
)

object Live {
    val status = MutableStateFlow(LiveStatus())
}
