package com.shopkeeper.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.shopkeeper.data.model.ShopInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "shop_user_session")

class UserSessionRepository(private val context: Context) {

    companion object {
        private val KEY_USER_EMAIL = stringPreferencesKey("user_email")
        private val KEY_USER_NAME = stringPreferencesKey("user_name")
        private val KEY_USER_UID = stringPreferencesKey("user_uid")
        private val KEY_SHOP_ID = stringPreferencesKey("shop_id")
        private val KEY_SHOP_NAME = stringPreferencesKey("shop_name")
        private val KEY_CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        private val KEY_IS_OWNER = booleanPreferencesKey("is_owner")
        private val KEY_LAST_SYNC_TIME = longPreferencesKey("last_sync_time")
        private val KEY_CUSTOM_CATEGORIES = stringSetPreferencesKey("custom_categories")
    }

    val customCategoriesFlow: Flow<Set<String>> = context.dataStore.data.map { preferences ->
        preferences[KEY_CUSTOM_CATEGORIES] ?: emptySet()
    }

    val userEmailFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_USER_EMAIL] ?: ""
    }

    val userNameFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_USER_NAME] ?: ""
    }

    val userUidFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_USER_UID] ?: ""
    }

    /**
     * The saved shop id and user uid, read from one snapshot, so one write that sets both (or clears
     * both) is never seen half done, as two separate flows combined could be.
     */
    val savedSignInFlow: Flow<SavedSignIn> = context.dataStore.data.map { preferences ->
        SavedSignIn(shopId = preferences[KEY_SHOP_ID] ?: "", uid = preferences[KEY_USER_UID] ?: "")
    }

    val shopIdFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_SHOP_ID] ?: ""
    }

    val shopNameFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_SHOP_NAME] ?: "My Shop"
    }

    val currencySymbolFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_CURRENCY_SYMBOL] ?: "$"
    }

    val isOwnerFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_IS_OWNER] ?: true
    }

    val lastSyncTimeFlow: Flow<Long> = context.dataStore.data.map { preferences ->
        preferences[KEY_LAST_SYNC_TIME] ?: 0L
    }

    suspend fun saveUser(email: String, name: String, uid: String = "") {
        context.dataStore.edit { preferences ->
            preferences[KEY_USER_EMAIL] = email.trim().lowercase()
            preferences[KEY_USER_NAME] = name
            if (uid.isNotEmpty()) {
                preferences[KEY_USER_UID] = uid
            }
        }
    }

    suspend fun saveShopInfo(shopInfo: ShopInfo) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SHOP_ID] = shopInfo.shopId
            preferences[KEY_SHOP_NAME] = shopInfo.shopName
            preferences[KEY_CURRENCY_SYMBOL] = shopInfo.currencySymbol
            preferences[KEY_IS_OWNER] = shopInfo.isOwner
        }
    }

    /**
     * Saves the user and their shop in one write, so the session never sees the user without the
     * shop (which would show shop setup for a moment). Demo Mode signs in this way.
     */
    suspend fun saveUserAndShop(email: String, name: String, uid: String, shopInfo: ShopInfo) {
        context.dataStore.edit { preferences ->
            preferences[KEY_USER_EMAIL] = email.trim().lowercase()
            preferences[KEY_USER_NAME] = name
            preferences[KEY_USER_UID] = uid
            preferences[KEY_SHOP_ID] = shopInfo.shopId
            preferences[KEY_SHOP_NAME] = shopInfo.shopName
            preferences[KEY_CURRENCY_SYMBOL] = shopInfo.currencySymbol
            preferences[KEY_IS_OWNER] = shopInfo.isOwner
        }
    }

    suspend fun updateShopMetadata(shopName: String, currencySymbol: String) {
        context.dataStore.edit { preferences ->
            if (shopName.isNotBlank()) preferences[KEY_SHOP_NAME] = shopName.trim()
            if (currencySymbol.isNotBlank()) preferences[KEY_CURRENCY_SYMBOL] = currencySymbol.trim()
        }
    }

    suspend fun updateCurrencySymbol(symbol: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_CURRENCY_SYMBOL] = symbol.trim()
        }
    }

    suspend fun updateLastSyncTime(timestamp: Long = System.currentTimeMillis()) {
        context.dataStore.edit { preferences ->
            preferences[KEY_LAST_SYNC_TIME] = timestamp
        }
    }

    suspend fun saveCustomCategory(category: String) {
        val trimmed = category.trim()
        if (trimmed.isBlank() || trimmed.equals("All", ignoreCase = true) || trimmed.equals("General", ignoreCase = true)) {
            return
        }
        context.dataStore.edit { preferences ->
            val current = preferences[KEY_CUSTOM_CATEGORIES] ?: emptySet()
            preferences[KEY_CUSTOM_CATEGORIES] = current + trimmed
        }
    }

    suspend fun deleteCustomCategory(category: String) {
        val trimmed = category.trim()
        context.dataStore.edit { preferences ->
            val current = preferences[KEY_CUSTOM_CATEGORIES] ?: emptySet()
            preferences[KEY_CUSTOM_CATEGORIES] = current.filterNot { it.equals(trimmed, ignoreCase = true) }.toSet()
        }
    }

    suspend fun renameCustomCategory(oldCategory: String, newCategory: String) {
        val trimmedOld = oldCategory.trim()
        val trimmedNew = newCategory.trim()
        if (trimmedNew.isBlank() || trimmedNew.equals("All", ignoreCase = true)) return

        context.dataStore.edit { preferences ->
            val current = preferences[KEY_CUSTOM_CATEGORIES] ?: emptySet()
            val withoutOld = current.filterNot { it.equals(trimmedOld, ignoreCase = true) }.toSet()
            val updated = if (trimmedNew.equals("General", ignoreCase = true)) {
                withoutOld
            } else {
                withoutOld + trimmedNew
            }
            preferences[KEY_CUSTOM_CATEGORIES] = updated
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { preferences ->
            preferences.clear()
        }
    }

    suspend fun getShopId(): String = shopIdFlow.first()
    suspend fun getEmail(): String = userEmailFlow.first()
    suspend fun getUid(): String = userUidFlow.first()
}

/** Who is signed in on this device and which shop is open: empty strings when none. */
data class SavedSignIn(val shopId: String, val uid: String)
