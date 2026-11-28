package com.picui.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "picui_prefs")

class TokenStore(private val context: Context) {

    @Volatile
    var cachedToken: String? = null
        private set

    @Volatile
    var cachedAccount: String? = null
        private set

    private val tokenKey = stringPreferencesKey("token")
    private val accountKey = stringPreferencesKey("account")

    val tokenFlow: Flow<String?> = context.dataStore.data.map { it[tokenKey] }

    suspend fun loadCache() {
        val prefs = context.dataStore.data.first()
        cachedToken = prefs[tokenKey]
        cachedAccount = prefs[accountKey]
    }

    suspend fun save(token: String, account: String) {
        cachedToken = token
        cachedAccount = account
        context.dataStore.edit {
            it[tokenKey] = token
            it[accountKey] = account
        }
    }

    suspend fun clear() {
        cachedToken = null
        cachedAccount = null
        context.dataStore.edit { it.clear() }
    }
}
