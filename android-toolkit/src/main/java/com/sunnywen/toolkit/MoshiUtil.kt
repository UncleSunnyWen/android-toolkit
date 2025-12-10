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
 * See the License for specific language governing permissions and
 * limitations under the License.
 */

package com.sunnywen.toolkit

import android.util.Log
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

/**
 * Type-safe JSON utilities based on Moshi.
 *
 * Features:
 * - Captures full generic structure (supports deep nesting).
 * - Default Moshi includes KotlinJsonAdapterFactory for reflection fallback.
 * - Allows runtime replacement via init(), immediately overriding the default Moshi.
 * - Provides safe encode/decode wrappers with unified logging behavior.
 */
object MoshiUtil {

    const val TAG = "MoshiUtil"

    @Volatile
    private var customMoshi: Moshi? = null

    /**
     * Default Moshi instance.
     * Created once, provides Kotlin reflection support out of the box.
     */
    private val defaultMoshi: Moshi by lazy {
        Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()
    }

    /**
     * Active Moshi instance.
     *
     * - Returns customMoshi if provided via init().
     * - Falls back to defaultMoshi otherwise.
     * - Dynamic: can be changed at any time by calling init().
     */
    val moshi: Moshi
        get() = customMoshi ?: defaultMoshi

    /**
     * Injects a custom Moshi instance.
     * Takes effect immediately and overrides the default Moshi for all subsequent operations.
     */
    fun init(moshi: Moshi) {
        customMoshi = moshi
    }

    /**
     * Captures the generic type information of T.
     *
     * Mechanism:
     *   An anonymous subclass preserves T's actual type arguments at runtime.
     *   Extracting genericSuperclass allows bypassing type erasure.
     */
    abstract class TypeReference<T> {
        val type: Type =
            (javaClass.genericSuperclass as ParameterizedType).actualTypeArguments[0]
    }

    /**
     * Returns a Type object preserving T's complete generic shape.
     *
     * Example:
     *     typeOf<Api<List<User>>>()
     */
    inline fun <reified T> typeOf(): Type =
        object : TypeReference<T>() {}.type

    /**
     * Encodes an object into JSON.
     * Uses a type-aware adapter ensuring correct handling of generics.
     * Returns null on failure.
     */
    inline fun <reified T> toJson(obj: T?): String? {
        if (obj == null) return null
        return try {
            moshi.adapter<T>(typeOf<T>())
                .toJson(obj)
        } catch (e: Exception) {
            Log.e(TAG, "JSON encode error", e)
            null
        }
    }

    /**
     * Decodes JSON into a T instance.
     * nullSafe(): returns null when content is null rather than throwing.
     * Supports nested generics via typeOf().
     */
    inline fun <reified T> fromJson(json: String?): T? {
        if (json.isNullOrBlank()) return null
        return try {
            moshi.adapter<T>(typeOf<T>())
                .nullSafe()
                .fromJson(json)
        } catch (e: Exception) {
            Log.e(TAG, "JSON decode error", e)
            null
        }
    }
}

/**
 * Object → JSON extension.
 * Delegates to MoshiUtil.toJson().
 */
inline fun <reified T> T.toJson(): String? =
    MoshiUtil.toJson(this)

/**
 * JSON → Object extension.
 * Supports deep generic decoding:
 *     val result: Api<List<User>>? = json.fromJson()
 */
inline fun <reified T> String.fromJson(): T? =
    MoshiUtil.fromJson<T>(this)
