/*
 * Copyright 2025 Sunny Wen
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.sunnywen.toolkit

import android.util.Log
import timber.log.Timber
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Unified Timber initialization entry.
 * Selects DebugTree or ReleaseTree based on build type.
 *
 * - uprootAll(): prevents duplicate planted trees.
 * - Ensures a single, consistent logging backend.
 */
object TimberUtil {
    fun init(isDebug: Boolean) {
        Timber.uprootAll()
        Timber.plant(if (isDebug) DebugTree() else ReleaseTree())
    }
}

/**
 * Debug-oriented logging tree designed for development environments.
 *
 * Technical features:
 * - Locates the actual user call-site by scanning the thread stack.
 * - Excludes framework/runtime classes to avoid false positives.
 * - Prepends thread name + call-site metadata (class, method, line).
 * - Splits logs exceeding Android's ~4k buffer limit.
 * - Prints throwable stack traces with configurable depth limits.
 */
class DebugTree : Timber.DebugTree() {

    companion object {
        private const val MAX_LOG_LENGTH = 4000      // Android log buffer threshold
        private const val MAX_STACK_DEPTH = 20       // Max throwable stack frames to display

        /**
         * Class-name prefixes excluded during call-site scanning.
         * Filters runtime/framework frames to reach user-level code.
         */
        private val EXCLUDED_PREFIXES = listOf(
            "android.", "java.", "kotlin.", "dalvik.", "sun."
        )
    }

    /**
     * Main logging pipeline:
     * - Resolve caller frame (user code).
     * - Construct header containing thread and caller metadata.
     * - Attach formatted throwable if present.
     * - Emit in chunks if message exceeds MAX_LOG_LENGTH.
     */
    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {

        val caller = findUserCode()
        val thread = Thread.currentThread().name

        val header = if (caller != null) {
            "[${thread}] ${caller.className.substringAfterLast('.')}" +
                    ".${caller.methodName} (${caller.fileName}:${caller.lineNumber})"
        } else {
            "[${thread}]"
        }

        val fullMsg = buildString {
            append(header).append(" | ").append(message)
            if (t != null) {
                append("\n").append(formatThrowable(t))
            }
        }

        outputInChunks(priority, tag, fullMsg)
    }

    /**
     * Scans the current thread's stack trace to identify the first
     * non-framework, non-Timber, non-DebugTree frame.
     *
     * This provides accurate attribution of log origin without using reflection.
     */
    private fun findUserCode(): StackTraceElement? {
        val stack = Thread.currentThread().stackTrace

        for (e in stack) {
            val cls = e.className

            if (EXCLUDED_PREFIXES.any { cls.startsWith(it) }) continue
            if (cls.startsWith("timber.log.")) continue
            if (cls == DebugTree::class.java.name) continue

            return e
        }
        return null
    }

    /**
     * Converts a Throwable's stack trace to text.
     * Limits output depth to avoid excessive, unreadable dumps.
     */
    private fun formatThrowable(t: Throwable): String {
        val sw = StringWriter()
        t.printStackTrace(PrintWriter(sw))
        val lines = sw.toString().lineSequence().toList()

        return if (lines.size > MAX_STACK_DEPTH) {
            buildString {
                appendLines(lines.take(MAX_STACK_DEPTH))
                append("    ... (${lines.size - MAX_STACK_DEPTH} more lines)")
            }
        } else {
            lines.joinToString("\n") { "    $it" }
        }
    }

    private fun StringBuilder.appendLines(lines: List<String>) {
        lines.forEach { append("    ").append(it).append('\n') }
    }

    /**
     * Emits logs in chunks to comply with Android's per-entry size limit.
     * Attempts newline-aware splitting to preserve readability.
     * Adds segment indicators such as [1/3] when needed.
     */
    private fun outputInChunks(priority: Int, tag: String?, msg: String) {
        if (msg.length <= MAX_LOG_LENGTH) {
            super.log(priority, tag, msg, null)
            return
        }

        var start = 0
        val total = msg.length
        var index = 1
        val count = (total + MAX_LOG_LENGTH - 1) / MAX_LOG_LENGTH

        while (start < total) {
            var end = (start + MAX_LOG_LENGTH).coerceAtMost(total)

            // Prefer splitting at newline boundaries when possible
            if (end < total) {
                val nl = msg.lastIndexOf('\n', end)
                if (nl in (start + 1) until end) {
                    end = nl + 1
                }
            }

            val prefix = if (count > 1) "[$index/$count] " else ""
            super.log(priority, tag, prefix + msg.substring(start, end), null)

            start = end
            index++
        }
    }
}

/**
 * Production-safe logging tree.
 *
 * Behaviors:
 * - Emits only WARN and ERROR logs.
 * - Omits caller metadata to avoid exposing code structure.
 * - Uses Log.getStackTraceString() for compact throwable formatting.
 * - Suitable for integrating crash reporters or security-sensitive pipelines.
 */
class ReleaseTree : Timber.Tree() {

    override fun isLoggable(tag: String?, priority: Int): Boolean =
        priority >= Log.WARN

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        Log.println(
            priority,
            tag ?: "App",
            buildString {
                append(message)
                if (t != null) {
                    append("\n").append(Log.getStackTraceString(t))
                }
            }
        )
    }
}
