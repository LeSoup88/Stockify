package com.stockify.app.ui.stock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.data.repository.ItemRepository
import com.stockify.app.data.repository.ShoppingListRepository
import com.stockify.app.model.Item
import com.stockify.app.model.ItemStatus
import com.stockify.app.model.sortedForStock
import com.stockify.app.ui.TabViewModel

enum class StockFilter(val label: String) { ALL("Semua"), SHARED("Bersama"), PERSONAL("Pribadi") }

/** B1 dan B2. */
class StockViewModel(
    account: AccountRepository,
    private val repository: ItemRepository,
    private val shoppingList: ShoppingListRepository,
) : TabViewModel(account) {
    var items by mutableStateOf<List<Item>?>(null)
        private set
    var filter by mutableStateOf(StockFilter.ALL)

    private var selectedId by mutableStateOf<String?>(null)

    /** Barang di bottom sheet. null = tertutup, juga saat barangnya sudah dihapus orang lain. */
    val selected get() = items?.find { it.id == selectedId }

    /** Isian pengatur jumlah, belum tersimpan sampai [saveQuantity]. */
    var quantity by mutableStateOf("")

    val visibleItems
        get() = items.orEmpty().filter {
            filter == StockFilter.ALL || it.isPersonal == (filter == StockFilter.PERSONAL)
        }

    override suspend fun fetch(householdId: String) {
        items = repository.list(householdId)
    }

    fun open(item: Item) {
        clearError()
        selectedId = item.id
        quantity = item.quantity?.toString().orEmpty()
    }

    fun close() {
        selectedId = null
    }

    private fun replace(item: Item) {
        items = items?.map { if (it.id == item.id) item else it }?.sortedForStock()
    }

    fun setStatus(item: Item, status: ItemStatus) {
        if (status == item.status) return close()
        act { household ->
            replace(repository.setStatus(household, item.id, status))
            close()
            message = "${item.name} ditandai ${status.label}"
        }
    }

    /** Tetap terbuka, supaya bisa ditekan lagi. */
    fun use(item: Item) = act { household ->
        val updated = repository.use(household, item.id)
        replace(updated)
        quantity = updated.quantity.toString()
    }

    fun saveQuantity(item: Item) {
        val value = quantity.toIntOrNull() ?: return
        act { household ->
            replace(repository.setQuantity(household, item.id, value))
            close()
            message = "${item.name} sekarang $value ${item.unit}"
        }
    }

    fun addToShoppingList(item: Item) = act { household ->
        shoppingList.addItem(household, item.id)
        replace(item.copy(inShoppingList = true))
    }
}
