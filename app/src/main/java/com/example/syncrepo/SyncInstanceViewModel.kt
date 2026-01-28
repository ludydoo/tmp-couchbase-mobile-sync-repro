package com.example.syncrepo

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.couchbase.lite.Collection as CblCollection
import com.couchbase.lite.CollectionConfigurationFactory
import com.couchbase.lite.ConflictResolver
import com.couchbase.lite.Database
import com.couchbase.lite.MutableDictionary
import com.couchbase.lite.Replicator
import com.couchbase.lite.ReplicatorActivityLevel
import com.couchbase.lite.ReplicatorConfigurationFactory
import com.couchbase.lite.ReplicatorType
import com.couchbase.lite.URLEndpoint
import com.couchbase.lite.documentChangeFlow
import com.couchbase.lite.newConfig
import com.couchbase.lite.replicatorChangesFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URI
import java.util.UUID
import kotlin.collections.component1
import kotlin.collections.component2

/**
 * UI state for a SyncInstance
 */
data class SyncInstanceUiState(
    val order: OrderDocument = OrderDocument(),
    val replicatorStatus: String = "Stopped",
    val isReplicatorRunning: Boolean = false,
    val lastError: String? = null
)

/**
 * ViewModel that manages:
 * - Couchbase Lite database
 * - OrderDocument with LWW merge semantics
 * - Replicator to Sync Gateway
 */
class SyncInstanceViewModel(
    private val instanceId: String,
    private val syncGatewayUrl: String
) : ViewModel() {

    private val docId = "order-doc-17"

    private var database: Database? = null
    private var collection: CblCollection? = null
    private var replicator: Replicator? = null

    private val _uiState = MutableStateFlow(SyncInstanceUiState())
    val uiState: StateFlow<SyncInstanceUiState> = _uiState.asStateFlow()

    init {
        initializeDatabase()
    }

    private fun initializeDatabase() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val dbName = "db-instance-$instanceId"
                database = Database(dbName)
                collection = database?.defaultCollection

                // Load initial document state
                database?.defaultCollection?.getDocument(docId)?.let { doc ->
                    _uiState.value = _uiState.value.copy(order = OrderDocument.fromDocument(doc))
                }

                // Start listening for document changes
                setupDocumentChangeListener()

                // Setup replicator
                setupReplicator()

            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(lastError = "Failed to init DB: ${e.message}")
            }
        }
    }

    private fun setupDocumentChangeListener() {
        viewModelScope.launch {
            collection?.let { coll ->
                coll.documentChangeFlow(docId).collectLatest { change ->
                    withContext(Dispatchers.IO) {
                        coll.getDocument(change.documentID)?.let { doc ->
                            _uiState.value =
                                _uiState.value.copy(order = OrderDocument.fromDocument(doc))
                        } ?: run {
                            _uiState.value = _uiState.value.copy(order = OrderDocument())
                        }
                    }
                }
            }
        }
    }

    private fun setupReplicator() {
        viewModelScope.launch {
            collection?.let { coll ->
                try {
                    val endpoint = URLEndpoint(URI(syncGatewayUrl))

                    // LWW conflict resolver for OrderDocument
                    val orderConflictResolver = ConflictResolver { conflict ->
                        val localDoc = conflict.localDocument
                        val remoteDoc = conflict.remoteDocument

                        // If one side is deleted, prefer the other
                        if (remoteDoc == null) return@ConflictResolver localDoc
                        if (localDoc == null) return@ConflictResolver remoteDoc

                        // Parse both documents
                        val localOrder = OrderDocument.fromDocument(localDoc)
                        val remoteOrder = OrderDocument.fromDocument(remoteDoc)

                        // Merge using LWW per item
                        val mergedOrder = mergeOrderDocuments(localOrder, remoteOrder)

                        // Convert back to document
                        val resultDoc = remoteDoc.toMutable()

                        val itemsDict = MutableDictionary()
                        mergedOrder.items.forEach { (id, item) ->
                            itemsDict.setDictionary(id, item.toMutableDictionary())
                        }
                        return@ConflictResolver resultDoc.setDictionary("items", itemsDict)
                    }

                    val collectionConfig = CollectionConfigurationFactory.newConfig(
                        collection = coll,
                        conflictResolver = orderConflictResolver,
                    )
                    val config = ReplicatorConfigurationFactory.newConfig(
                        target = endpoint,
                        collections = setOf(collectionConfig),
                        type = ReplicatorType.PUSH_AND_PULL,
                        continuous = true
                    )

                    replicator = Replicator(config)
                    replicator?.addChangeListener { it ->
                        Log.i("REPLICATOR $instanceId", it.toString())
                    }
                    replicator?.addDocumentReplicationListener { it ->
                        Log.i("REPLICATOR $instanceId", it.toString())
                    }

                    // Listen for replicator status changes
                    replicator?.let { rep ->
                        viewModelScope.launch {
                            rep.replicatorChangesFlow().collectLatest { change ->
                                val status = change.status
                                val statusText = when (status.activityLevel) {
                                    ReplicatorActivityLevel.STOPPED -> "Stopped"
                                    ReplicatorActivityLevel.OFFLINE -> "Offline"
                                    ReplicatorActivityLevel.CONNECTING -> "Connecting..."
                                    ReplicatorActivityLevel.IDLE -> "Idle (synced)"
                                    ReplicatorActivityLevel.BUSY -> "Syncing..."
                                }
                                val isRunning =
                                    status.activityLevel != ReplicatorActivityLevel.STOPPED
                                val error = status.error?.message?.let { "Replicator error: $it" }

                                _uiState.value = _uiState.value.copy(
                                    replicatorStatus = statusText,
                                    isReplicatorRunning = isRunning,
                                    lastError = error ?: _uiState.value.lastError
                                )
                            }
                        }
                    }
                } catch (e: Exception) {
                    _uiState.value =
                        _uiState.value.copy(lastError = "Failed to create replicator: ${e.message}")
                }
            }
        }
    }

    fun toggleReplicator() {
        replicator?.let { rep ->
            if (_uiState.value.isReplicatorRunning) {
                rep.stop()
            } else {
                rep.start()
            }
        }
    }

    fun addItem(name: String, quantity: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                collection?.let { coll ->
                    val currentOrder =
                        coll.getDocument(docId)?.let { OrderDocument.fromDocument(it) }
                            ?: OrderDocument()

                    val newItem = OrderItem(
                        id = UUID.randomUUID().toString().take(8),
                        name = name,
                        quantity = quantity,
                        modifiedAt = System.currentTimeMillis()
                    )

                    val updatedOrder = currentOrder.copy(
                        items = currentOrder.items + (newItem.id to newItem)
                    )

                    coll.save(updatedOrder.toMutableDocument(docId))
                    clearError()
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(lastError = "Failed to add: ${e.message}")
            }
        }
    }

    fun updateItemQuantity(itemId: String, newQuantity: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                collection?.let { coll ->
                    val currentOrder =
                        coll.getDocument(docId)?.let { OrderDocument.fromDocument(it) }
                            ?: return@let

                    val existingItem = currentOrder.items[itemId] ?: return@let

                    val updatedItem = existingItem.copy(
                        quantity = newQuantity,
                        modifiedAt = System.currentTimeMillis()
                    )

                    val updatedOrder = currentOrder.copy(
                        items = currentOrder.items + (itemId to updatedItem)
                    )

                    coll.save(updatedOrder.toMutableDocument(docId))
                    clearError()
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(lastError = "Failed to update: ${e.message}")
            }
        }
    }

    fun deleteItem(itemId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                collection?.let { coll ->
                    val currentOrder =
                        coll.getDocument(docId)?.let { OrderDocument.fromDocument(it) }
                            ?: return@let

                    val existingItem = currentOrder.items[itemId] ?: return@let

                    // Soft delete by setting deletedAt
                    val deletedItem = existingItem.copy(
                        deletedAt = System.currentTimeMillis()
                    )

                    val updatedOrder = currentOrder.copy(
                        items = currentOrder.items + (itemId to deletedItem)
                    )

                    coll.save(updatedOrder.toMutableDocument(docId))
                    clearError()
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(lastError = "Failed to delete: ${e.message}")
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(lastError = null)
    }

    override fun onCleared() {
        super.onCleared()
        replicator?.stop()
        replicator?.close()
        database?.close()
    }

    /**
     * Factory for creating SyncInstanceViewModel with parameters
     */
    class Factory(
        private val instanceId: String,
        private val syncGatewayUrl: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SyncInstanceViewModel::class.java)) {
                return SyncInstanceViewModel(instanceId, syncGatewayUrl) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
