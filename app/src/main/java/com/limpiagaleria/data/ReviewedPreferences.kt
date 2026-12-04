package com.limpiagaleria.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.reviewedDataStore by preferencesDataStore(name = "reviewed_photos_store")

class ReviewedPreferences(private val context: Context) {
    private val reviewedKey = stringSetPreferencesKey("reviewed_photo_ids")

    val reviewedIdsFlow: Flow<Set<String>> = context.reviewedDataStore.data.map { prefs ->
        prefs[reviewedKey] ?: emptySet()
    }

    suspend fun markAsReviewed(photoId: Long) {
        context.reviewedDataStore.edit { prefs ->
            val current = prefs[reviewedKey]?.toMutableSet() ?: mutableSetOf()
            current.add(photoId.toString())
            prefs[reviewedKey] = current
        }
    }

    suspend fun unmarkAsReviewed(photoId: Long) {
        context.reviewedDataStore.edit { prefs ->
            val current = prefs[reviewedKey]?.toMutableSet() ?: mutableSetOf()
            current.remove(photoId.toString())
            prefs[reviewedKey] = current
        }
    }

    suspend fun resetHistory() {
        context.reviewedDataStore.edit { prefs ->
            prefs.remove(reviewedKey)
        }
    }
}
