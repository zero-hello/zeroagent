package me.rerere.zeroagent.data.local

import kotlin.math.ceil

/** Conservative, pre-mmap estimate. Runtime planning refines the cache size from native metadata. */
internal data class GgufAdmission(val requiredBytes: Long, val memoryLow: Boolean, val tooHot: Boolean) {
    val warning get() = memoryLow || tooHot

    companion object {
        fun assess(fileBytes: Long, contextTokens: Int?, availableBytes: Long, temperature: Float?, thermalStatus: Int): GgufAdmission {
            require(fileBytes > 0) { "模型檔案不存在或無法讀取。" }
            // Same context ladder limits as llama.cpp. Allow 128 KiB per token for the K/V pair
            // and reserve 384 MiB for scratch memory and the Android UI.
            val tokens = (contextTokens ?: 4096).coerceIn(4096, 32768)
            val kvAndScratch = tokens * 128L * 1024 + 384L * 1024 * 1024
            val required = maxOf(ceil(fileBytes / .7).toLong(), fileBytes.coerceAtMost(Long.MAX_VALUE - kvAndScratch) + kvAndScratch)
            return GgufAdmission(required, availableBytes < required,
                (temperature != null && temperature >= 42f) || thermalStatus >= 3)
        }
    }
}
