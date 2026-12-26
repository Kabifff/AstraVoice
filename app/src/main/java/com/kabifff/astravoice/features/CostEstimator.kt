package com.kabifff.astravoice.features

/** User-supplied prices only; no invented provider pricing. */
object CostEstimator {
    fun estimateUsd(inputTokens: Long, outputTokens: Long, inputPerMillionUsd: Double, outputPerMillionUsd: Double): Double {
        require(inputTokens >= 0 && outputTokens >= 0 && inputPerMillionUsd >= 0 && outputPerMillionUsd >= 0)
        return (inputTokens * inputPerMillionUsd + outputTokens * outputPerMillionUsd) / 1_000_000.0
    }
}
