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

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.properties.ReadOnlyProperty
import kotlin.reflect.KProperty

/**
 * Type-safe preference store backed by Android DataStore (Preferences).
 * Provides a modular abstraction layer with per-key typed access,
 * single-instance DataStore resolution, and coroutine-based operations.
 *
 * Technical features:
 * - Ensures one DataStore instance per file via thread-safe cache.
 * - Uses delegated properties to create stable Preference<T> bindings.
 * - Supports nullable defaults and automatic key removal when setting null.
 * - Exposes both suspend getters and reactive Flow streams.
 * - Safely handles IO exceptions during read operations.
 */
abstract class PreferenceStore(private val fileName: String) {

    companion object {

        @Volatile
        private var _appContext: Context? = null

        /**
         * Global application context reference.
         * Required for DataStore file access and prevents Activity leaks.
         */
        private val appContext: Context
            get() = _appContext ?: error("PreferenceStore not initialized. Call init(context).")

        /**
         * Global DataStore cache keyed by file name.
         * Guarantees consistent instance reuse across the app.
         */
        private val cache = ConcurrentHashMap<String, DataStore<Preferences>>()

        /**
         * Initializes global environment.
         * Must be invoked once from Application before any PreferenceStore usage.
         */
        @Synchronized
        fun init(context: Context) {
            if (_appContext == null) {
                _appContext = context.applicationContext
            }
        }
    }

    /**
     * Lazily obtains or creates the DataStore instance for this file.
     * Uses a synchronized cache to ensure exactly one instance is created.
     */
    private val dataStore: DataStore<Preferences> by lazy {
        cache[fileName] ?: synchronized(this) {
            cache[fileName] ?: PreferenceDataStoreFactory.create(
                produceFile = { appContext.preferencesDataStoreFile(fileName) },
                scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
            ).also { cache[fileName] = it }
        }
    }

    // ----------------------------------------------------------------
    // Preference key factories (typed)
    // ----------------------------------------------------------------

    fun stringPref(key: String, default: String? = null) =
        delegate(key, default, ::stringPreferencesKey)

    fun intPref(key: String, default: Int? = null) =
        delegate(key, default, ::intPreferencesKey)

    fun booleanPref(key: String, default: Boolean? = null) =
        delegate(key, default, ::booleanPreferencesKey)

    fun longPref(key: String, default: Long? = null) =
        delegate(key, default, ::longPreferencesKey)

    fun floatPref(key: String, default: Float? = null) =
        delegate(key, default, ::floatPreferencesKey)

    fun doublePref(key: String, default: Double? = null) =
        delegate(key, default, ::doublePreferencesKey)

    fun stringSetPref(key: String, default: Set<String>? = null) =
        delegate(key, default, ::stringSetPreferencesKey)

    /**
     * Creates delegated Preference objects.
     * Each key is typed and mapped to its own Preference<T> instance.
     */
    private fun <T> delegate(
        key: String,
        default: T?,
        keyFactory: (String) -> Preferences.Key<T>
    ): ReadOnlyProperty<PreferenceStore, Preference<T>> =
        PreferenceDelegate(key, default, dataStore, keyFactory)

    // ----------------------------------------------------------------
    // Batch operations
    // ----------------------------------------------------------------

    /**
     * Performs a transactional edit block on preferences.
     * Executes in a single DataStore edit operation.
     */
    suspend fun edit(block: suspend (MutablePreferences) -> Unit) {
        dataStore.edit(block)
    }

    /**
     * Removes multiple preferences in a single edit call.
     */
    suspend fun remove(vararg prefs: Preference<*>) {
        prefs.forEach { it.remove() }
    }

    /**
     * Clears the entire preferences file.
     * Irreversible and generally used for logout or data reset flows.
     */
    suspend fun clear() {
        dataStore.edit { it.clear() }
    }

    /**
     * Raw DataStore flow emitting the entire Preferences map.
     * IOException is converted into emptyPreferences(), all others propagate.
     */
    val data: Flow<Preferences> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
}

/**
 * Typed preference access wrapper.
 * Defines contract for get/set/remove operations plus a reactive Flow<T?>.
 */
interface Preference<T> {
    val key: Preferences.Key<T>
    val defaultValue: T?
    suspend fun set(value: T?)
    suspend fun get(): T?
    suspend fun remove()
    val flow: Flow<T?>
}

/**
 * Delegates creation of Preference<T> instances.
 * Ensures each preference key is represented by a stable singleton binding.
 */
private class PreferenceDelegate<T>(
    private val keyName: String,
    private val defaultValue: T?,
    private val dataStore: DataStore<Preferences>,
    private val keyFactory: (String) -> Preferences.Key<T>
) : ReadOnlyProperty<PreferenceStore, Preference<T>> {

    /**
     * Lazily constructs the concrete Preferences.Key<T>.
     */
    private val preferencesKey: Preferences.Key<T> by lazy {
        keyFactory(keyName)
    }

    /**
     * Lazily created Preference<T> implementation.
     * Encapsulates DataStore reads/writes and stream transformation.
     */
    private val instance: Preference<T> by lazy {
        object : Preference<T> {

            override val key: Preferences.Key<T> = preferencesKey
            override val defaultValue: T? = this@PreferenceDelegate.defaultValue

            /**
             * Writes a value to DataStore.
             * Passing null removes the key to maintain clean storage semantics.
             */
            override suspend fun set(value: T?) {
                dataStore.edit { prefs ->
                    if (value == null) prefs.remove(key)
                    else prefs[key] = value
                }
            }

            /**
             * Retrieves the preference value.
             * Executes on IO dispatcher and resolves null → defaultValue.
             */
            override suspend fun get(): T? =
                withContext(Dispatchers.IO) {
                    dataStore.data
                        .map { it[key] ?: defaultValue }
                        .first()
                }

            /**
             * Deletes the preference key.
             */
            override suspend fun remove() {
                dataStore.edit { it.remove(key) }
            }

            /**
             * Reactive data flow for this preference.
             * Emits defaultValue on IOException, propagates all other exceptions.
             */
            override val flow: Flow<T?> =
                dataStore.data
                    .map { it[key] ?: defaultValue }
                    .catch { e ->
                        if (e is IOException) emit(defaultValue) else throw e
                    }
        }
    }

    override fun getValue(thisRef: PreferenceStore, property: KProperty<*>): Preference<T> =
        instance
}

// ----------------------------------------------------------------
// Operator helpers for clean edit { prefs[...] = ... } syntax.
// ----------------------------------------------------------------

/**
 * Reads a typed preference value directly from Preferences.
 */
operator fun <T> Preferences.get(pref: Preference<T>): T? =
    this[pref.key] ?: pref.defaultValue

/**
 * Writes or removes a preference value inside an edit block.
 */
operator fun <T> MutablePreferences.set(pref: Preference<T>, value: T?) {
    if (value == null) remove(pref.key) else this[pref.key] = value
}
