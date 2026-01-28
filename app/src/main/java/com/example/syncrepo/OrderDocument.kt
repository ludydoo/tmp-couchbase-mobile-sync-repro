package com.example.syncrepo

import com.couchbase.lite.Dictionary
import com.couchbase.lite.Document
import com.couchbase.lite.MutableDictionary
import com.couchbase.lite.MutableDocument
import kotlinx.serialization.Serializable

/**
 * An order item with LWW semantics.
 * Uses modifiedAt for updates and deletedAt for soft deletes.
 */
@Serializable
data class OrderItem(
    val id: String,
    val name: String,
    val quantity: Int,
    val modifiedAt: Long,
    val deletedAt: Long? = null
) {
    val isDeleted: Boolean get() = deletedAt != null

    /** The effective timestamp for LWW comparison */
    val lwwTimestamp: Long get() = maxOf(modifiedAt, deletedAt ?: 0L)

    fun toMutableDictionary(): MutableDictionary {
        return MutableDictionary().apply {
            setString("id", id)
            setString("name", name)
            setInt("quantity", quantity)
            setLong("modifiedAt", modifiedAt)
            if (deletedAt != null) {
                setLong("deletedAt", deletedAt)
            }
        }
    }

    companion object {
        fun fromDictionary(dict: Dictionary): OrderItem? {
            val id = dict.getString("id") ?: return null
            return OrderItem(
                id = id,
                name = dict.getString("name") ?: "",
                quantity = dict.getInt("quantity"),
                modifiedAt = dict.getLong("modifiedAt"),
                deletedAt = if (dict.contains("deletedAt")) dict.getLong("deletedAt") else null
            )
        }
    }
}

/**
 * An order document containing multiple order items.
 */
@Serializable
data class OrderDocument(
    val items: Map<String, OrderItem> = emptyMap()
) {
    /** Items that are not deleted */
    val activeItems: List<OrderItem>
        get() = items.values.filter { !it.isDeleted }.sortedBy { it.name }

    fun toMutableDocument(docId: String): MutableDocument {
        val doc = MutableDocument(docId)
        val itemsDict = MutableDictionary()
        items.forEach { (id, item) ->
            itemsDict.setDictionary(id, item.toMutableDictionary())
        }
        doc.setDictionary("items", itemsDict)
        return doc
    }

    companion object {
        fun fromDocument(doc: Document?): OrderDocument {
            if (doc == null) return OrderDocument()

            val itemsDict = doc.getDictionary("items") ?: return OrderDocument()
            val items = mutableMapOf<String, OrderItem>()

            for (key in itemsDict.keys) {
                val itemDict = itemsDict.getDictionary(key)
                if (itemDict != null) {
                    OrderItem.fromDictionary(itemDict)?.let {
                        items[key] = it
                    }
                }
            }

            return OrderDocument(items)
        }
    }
}

/**
 * Merges two OrderDocuments using LWW per item.
 * For each item, the one with the higher lwwTimestamp wins.
 */
fun mergeOrderDocuments(local: OrderDocument, remote: OrderDocument): OrderDocument {
    val mergedItems = mutableMapOf<String, OrderItem>()

    // Get all item IDs from both documents
    val allIds = local.items.keys + remote.items.keys

    for (id in allIds) {
        val localItem = local.items[id]
        val remoteItem = remote.items[id]

        val winner = when {
            localItem == null -> remoteItem
            remoteItem == null -> localItem
            remoteItem.lwwTimestamp >= localItem.lwwTimestamp -> remoteItem // Remote wins ties
            else -> localItem
        }

        winner?.let { mergedItems[id] = it }
    }

    return OrderDocument(mergedItems)
}
