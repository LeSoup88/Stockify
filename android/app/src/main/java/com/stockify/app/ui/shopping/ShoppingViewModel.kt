package com.stockify.app.ui.shopping

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.data.repository.ItemRepository
import com.stockify.app.data.repository.ShoppingListRepository
import com.stockify.app.model.Item
import com.stockify.app.model.ShoppingEntry
import com.stockify.app.ui.TabViewModel
import com.stockify.app.ui.itemNameError
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** Barang yang belum ada di daftar dan namanya cocok dengan [query], maksimal 5. */
internal fun matchingItems(items: List<Item>, entries: List<ShoppingEntry>, query: String): List<Item> {
    if (query.isBlank()) return emptyList()
    val listed = entries.mapNotNull { it.item?.id }.toSet()
    return items.filter { it.id !in listed && it.name.contains(query.trim(), ignoreCase = true) }.take(5)
}

/** C1. */
class ShoppingViewModel(
    account: AccountRepository,
    private val repository: ShoppingListRepository,
    private val itemRepository: ItemRepository,
) : TabViewModel(account) {
    var entries by mutableStateOf<List<ShoppingEntry>?>(null)
        private set
    private var items by mutableStateOf(emptyList<Item>())

    /** Isian field tambah. */
    var name by mutableStateOf("")

    val suggestions get() = matchingItems(items, entries.orEmpty(), name)

    override suspend fun fetch(householdId: String) = coroutineScope {
        val latestItems = async { itemRepository.list(householdId) }
        entries = repository.list(householdId)
        items = latestItems.await()
    }

    /** Nama yang sama dengan barang di stok dianggap barang itu, bukan entri bebas. */
    fun add() {
        val typed = name.trim()
        val item = items.find { it.name.equals(typed, ignoreCase = true) }
        if (item != null) return addItem(item)
        act("name" to itemNameError(typed)) { household -> added(repository.addFree(household, typed)) }
    }

    fun addItem(item: Item) = act { household -> added(repository.addItem(household, item.id)) }

    private fun added(entry: ShoppingEntry) {
        entries = entries.orEmpty() + entry
        name = ""
        message = "${entry.name} masuk Shopping List"
    }

    private fun replace(entry: ShoppingEntry) {
        entries = entries?.map { if (it.id == entry.id) entry else it }
    }

    fun claim(entry: ShoppingEntry) = act { household -> replace(repository.claim(household, entry.id)) }

    fun unclaim(entry: ShoppingEntry) = act { household -> replace(repository.unclaim(household, entry.id)) }

    fun delete(entry: ShoppingEntry) = act { household ->
        repository.delete(household, entry.id)
        entries = entries?.filter { it.id != entry.id }
        message = "${entry.name} dihapus dari daftar"
    }
}
