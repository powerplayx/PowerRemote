package com.powerremote.app.data

import android.content.Context
import com.powerremote.app.tv.TvIdentity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Small, private, on-device store. Everything (including the self-signed TV
 * client key) lives inside the app sandbox, so no cloud account is involved.
 */
class AppRepository(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    private val _state = MutableStateFlow(AppStateCodec.decode(prefs.getString(KEY_STATE, null)))
    val state: StateFlow<AppState> = _state.asStateFlow()

    fun update(transform: (AppState) -> AppState) {
        synchronized(lock) {
            val updated = transform(_state.value)
            if (updated == _state.value) return
            _state.value = updated
            prefs.edit().putString(KEY_STATE, AppStateCodec.encode(updated)).apply()
        }
    }

    /** The identity is created once and reused for every TV this install pairs with. */
    fun ensureIdentity(): ClientIdentity {
        _state.value.identity?.let { return it }
        val created = TvIdentity.generate()
        synchronized(lock) {
            val current = _state.value
            current.identity?.let { return it }
            val updated = current.copy(identity = created)
            _state.value = updated
            prefs.edit().putString(KEY_STATE, AppStateCodec.encode(updated)).apply()
        }
        return created
    }

    private companion object {
        const val PREFS_NAME = "powerremote_store"
        const val KEY_STATE = "state_json"
    }
}
