package com.martensening.my_scribe.engine

import java.io.File

/**
 * Thread count for inference: the phone's performance cores, between 2 and 4. Efficiency cores would
 * slow every step down, because ggml's threads wait for the slowest one.
 */
object CpuThreads {
    private const val MAX_THREADS = 4
    private const val MIN_THREADS = 2

    fun preferred(): Int = choose(maxFrequencies(), Runtime.getRuntime().availableProcessors())

    /** [maxFrequenciesKhz] per core, empty when unknown. */
    fun choose(maxFrequenciesKhz: List<Long>, availableProcessors: Int): Int {
        val fallback = availableProcessors.coerceIn(1, MAX_THREADS)
        val known = maxFrequenciesKhz.filter { it > 0 }
        if (known.isEmpty()) return fallback
        val slowest = known.min()
        val performance = known.count { it > slowest }
        // One cluster only: all cores are alike.
        if (performance == 0) return fallback
        return performance.coerceIn(MIN_THREADS, MAX_THREADS).coerceAtMost(availableProcessors.coerceAtLeast(1))
    }

    private fun maxFrequencies(): List<Long> = (0 until Runtime.getRuntime().availableProcessors()).mapNotNull { cpu ->
        runCatching {
            File("/sys/devices/system/cpu/cpu$cpu/cpufreq/cpuinfo_max_freq").readText().trim().toLong()
        }.getOrNull()
    }
}
