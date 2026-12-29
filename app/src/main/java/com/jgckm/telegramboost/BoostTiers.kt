package com.jgckm.telegramboost

import androidx.annotation.StringRes

data class BoostTier(
    val id: Int,
    @StringRes val titleRes: Int,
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
            titleRes = R.string.tier_balanced_name,
            chunkBytes = 512 * 1024,
            maxRequests = 32,
        ),
        BoostTier(
            id = 1,
            titleRes = R.string.tier_fast_name,
            chunkBytes = 512 * 1024,
            maxRequests = 64,
        ),
        BoostTier(
            id = 2,
            titleRes = R.string.tier_extreme_name,
            chunkBytes = 1024 * 1024,
            maxRequests = 64,
        ),
    )

    val lastIndex: Int get() = all.lastIndex

    fun byId(id: Int): BoostTier = all.getOrElse(id) { all[DEFAULT_ID] }
}
