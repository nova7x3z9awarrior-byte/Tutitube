package io.github.aleixrodriala.newtube.services.remote

/**
 * Immutable metadata for a SmartTube TV screen paired over YouTube Lounge API.
 */
data class PairedTvDevice(
    val screenId: String,
    val loungeToken: String,
    val deviceName: String,
    val pairedAtMs: Long = System.currentTimeMillis(),
)
