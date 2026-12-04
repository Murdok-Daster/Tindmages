package com.limpiagaleria.ui

import android.app.Application
import android.content.IntentSender
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.limpiagaleria.data.AlbumFolder
import com.limpiagaleria.data.MediaStoreRepository
import com.limpiagaleria.data.PhotoItem
import com.limpiagaleria.data.ReviewedPreferences
import com.limpiagaleria.data.SortOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SwipeHistoryEntry(val photo: PhotoItem, val kept: Boolean)

class GalleryViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = MediaStoreRepository(application)
    private val prefs = ReviewedPreferences(application)

    private val allPhotos = MutableStateFlow<List<PhotoItem>>(emptyList())
    private val trashList = MutableStateFlow<List<PhotoItem>>(emptyList())
    private val selectedBucket = MutableStateFlow<String?>(null)
    private val sortOrder = MutableStateFlow(SortOrder.NEWEST)
    private val hideReviewed = MutableStateFlow(true)
    private val undoStack = MutableStateFlow<List<SwipeHistoryEntry>>(emptyList())

    val reviewedIds: StateFlow<Set<String>> = prefs.reviewedIdsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val albums: StateFlow<List<AlbumFolder>> = combine(
        allPhotos,
        reviewedIds,
        trashList,
        hideReviewed
    ) { photos, reviewed, trash, hide ->
        val trashIds = trash.map { it.id }.toSet()
        photos
            .filter { it.id !in trashIds }
            .groupBy { it.bucketName }
            .mapNotNull { (bucket, items) ->
                val filtered = if (hide) items.filter { it.id.toString() !in reviewed } else items
                if (items.isEmpty()) null
                else AlbumFolder(
                    bucketName = bucket,
                    coverUri = items.first().uri,
                    photos = filtered
                )
            }
            .sortedByDescending { it.photos.size }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentDeck: StateFlow<List<PhotoItem>> = combine(
        allPhotos,
        reviewedIds,
        trashList,
        selectedBucket,
        sortOrder,
        hideReviewed
    ) { array ->
        @Suppress("UNCHECKED_CAST")
        val photos = array[0] as List<PhotoItem>
        @Suppress("UNCHECKED_CAST")
        val reviewed = array[1] as Set<String>
        @Suppress("UNCHECKED_CAST")
        val trash = array[2] as List<PhotoItem>
        val bucket = array[3] as String?
        val order = array[4] as SortOrder
        val hide = array[5] as Boolean

        val trashIds = trash.map { it.id }.toSet()
        val scoped = photos
            .filter { bucket == null || it.bucketName == bucket }
            .filter { it.id !in trashIds }
            .filter { !hide || it.id.toString() !in reviewed }

        when (order) {
            SortOrder.NEWEST -> scoped.sortedByDescending { it.dateTakenMillis }
            SortOrder.OLDEST -> scoped.sortedBy { it.dateTakenMillis }
            SortOrder.HEAVIEST -> scoped.sortedByDescending { it.sizeBytes }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashQueue: StateFlow<List<PhotoItem>> = trashList
    val currentSortOrder: StateFlow<SortOrder> = sortOrder
    val isHideReviewed: StateFlow<Boolean> = hideReviewed
    val activeBucket: StateFlow<String?> = selectedBucket
    val canUndo: StateFlow<Boolean> = undoStack.combine(allPhotos) { stack, _ -> stack.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun refreshGallery() {
        viewModelScope.launch {
            allPhotos.value = repo.loadAllPhotos()
        }
    }

    fun selectBucket(bucket: String?) {
        selectedBucket.value = bucket
        undoStack.value = emptyList()
    }

    fun setSortOrder(order: SortOrder) {
        sortOrder.value = order
    }

    fun setHideReviewed(hide: Boolean) {
        hideReviewed.value = hide
    }

    fun swipeKeep(photo: PhotoItem) {
        viewModelScope.launch {
            prefs.markAsReviewed(photo.id)
            undoStack.value = undoStack.value + SwipeHistoryEntry(photo, kept = true)
        }
    }

    fun swipeTrash(photo: PhotoItem) {
        if (trashList.value.none { it.id == photo.id }) {
            trashList.value = trashList.value + photo
        }
        undoStack.value = undoStack.value + SwipeHistoryEntry(photo, kept = false)
    }

    fun undoLast() {
        val last = undoStack.value.lastOrNull() ?: return
        undoStack.value = undoStack.value.dropLast(1)
        viewModelScope.launch {
            if (last.kept) {
                prefs.unmarkAsReviewed(last.photo.id)
            } else {
                trashList.value = trashList.value.filterNot { it.id == last.photo.id }
            }
        }
    }

    fun restoreFromTrash(photo: PhotoItem) {
        trashList.value = trashList.value.filterNot { it.id == photo.id }
    }

    fun buildBatchDeleteSender(): IntentSender? {
        return repo.createBatchDeleteIntentSender(trashList.value.map { it.uri })
    }

    fun onBatchDeleteConfirmed() {
        val deletedIds = trashList.value.map { it.id }.toSet()
        allPhotos.value = allPhotos.value.filterNot { it.id in deletedIds }
        trashList.value = emptyList()
    }

    fun resetReviewedHistory() {
        viewModelScope.launch {
            prefs.resetHistory()
        }
    }
}
