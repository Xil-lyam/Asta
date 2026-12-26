package com.jarvis.assistant.runtime

import java.security.SecureRandom

/** Fixed settings for the on-device model server. Pure, so the command line can be unit-tested. */
object RuntimeConfig {
    const val MODEL_FILE = "Qwen3-1.7B.Q4_K_M.gguf"
    const val MODEL_NAME = "qwen3-1.7b"
    const val BINARY = "libllama_server.so"
    const val BUILTIN_PROFILE_ID = "builtin-on-device-qwen"

    /** Tried in order. Two public Hugging Face conversions of Qwen3-1.7B (Q4_K_M). */
    val MODEL_URLS = listOf(
        "https://huggingface.co/QuantFactory/Qwen3-1.7B-GGUF/resolve/main/Qwen3-1.7B.Q4_K_M.gguf",
        "https://huggingface.co/PatnaikAshish/Qwen3-1.7B-Instruct-Q4_K_M-GGUF/resolve/main/qwen3-1.7b-instruct-q4_k_m.gguf",
    )

    /** Four threads on an 8-core phone: the big cores do the work, the small ones keep the rest of the phone responsive. */
    fun threadsFor(cores: Int): Int = (cores / 2).coerceIn(2, 4)

    /**
     * The listener is a filesystem socket inside the application's private directory.
     */
    fun args(model: String, socketPath: String, apiKey: String, threads: Int, context: Int = 4096): List<String> = listOf(
        "-m", model,
        "--host", socketPath,
        "-c", context.toString(),
        "-t", threads.toString(),
        "-np", "1",
        "--cache-ram", "512",
        "--api-key", apiKey,
        "--no-webui",
        // Qwen3 thinks before answering unless told not to, which is far too slow on a phone.
        "--reasoning-budget", "0",
    )

    fun newApiKey(): String {
        val bytes = ByteArray(24).also { SecureRandom().nextBytes(it) }
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

/** What the runtime supervisor should do after a periodic check. */
object RuntimePolicy {
    enum class Action { NONE, RESTART, KILL_HUNG, STOP_IDLE }

    fun next(processAlive: Boolean, failedHealthChecks: Int, idleMs: Long, keepWarmMs: Long): Action = when {
        !processAlive -> if (keepWarmMs > 0 && idleMs > keepWarmMs) Action.STOP_IDLE else Action.RESTART
        failedHealthChecks >= 3 -> Action.KILL_HUNG
        keepWarmMs > 0 && idleMs > keepWarmMs -> Action.STOP_IDLE
        else -> Action.NONE
    }

    /** 2 s, 4 s, 8 s ... at most a minute. */
    fun restartDelayMs(consecutiveCrashes: Int): Long = (2000L shl (consecutiveCrashes - 1).coerceIn(0, 5)).coerceAtMost(60_000L)

    /** After this many crashes in a row the runtime stays down and says why, instead of restarting forever. */
    fun giveUp(consecutiveCrashes: Int) = consecutiveCrashes >= 5
}
