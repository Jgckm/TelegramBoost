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
            title = "均衡",
            summary = "会员级 · 8 连接 · 16 MiB 并发窗口",
            chunkBytes = 512 * 1024,
            maxRequests = 32,
        ),
        BoostTier(
            id = 1,
            title = "高速",
            summary = "64 请求 · 8 连接 · 32 MiB 并发窗口",
            chunkBytes = 512 * 1024,
            maxRequests = 64,
        ),
        BoostTier(
            id = 2,
            title = "极速",
            summary = "1 MB 分片 · 8 连接 · 64 MiB 并发窗口",
            chunkBytes = 1024 * 1024,
            maxRequests = 64,
        ),
    )

    val lastIndex: Int get() = all.lastIndex

    fun byId(id: Int): BoostTier = all.getOrElse(id) { all[DEFAULT_ID] }
}
