package dev.jgckm.telegramboost

data class BoostTier(
    val id: Int,
    val title: String,
    val summary: String,
    val chunkBytes: Int,
    val maxRequests: Int,
) {
    val chunkKb: Int get() = chunkBytes / 1024
    val windowMiB: Int get() = chunkKb * maxRequests / 1024
}

object BoostTiers {
    const val DEFAULT_ID = 0

    val all: List<BoostTier> = listOf(
        BoostTier(
            id = 0,
            title = "Balanced",
            summary = "Premium-equivalent · 8 connections · 16 MiB window",
            chunkBytes = 512 * 1024,
            maxRequests = 32,
        ),
        BoostTier(
            id = 1,
            title = "Fast",
            summary = "64 requests · 8 connections · 32 MiB window",
            chunkBytes = 512 * 1024,
            maxRequests = 64,
        ),
        BoostTier(
            id = 2,
            title = "Extreme",
            summary = "1 MB chunks · 8 connections · 64 MiB window",
            chunkBytes = 1024 * 1024,
            maxRequests = 64,
        ),
    )

    val lastIndex: Int get() = all.lastIndex

    fun byId(id: Int): BoostTier = all.getOrElse(id) { all[DEFAULT_ID] }
}
