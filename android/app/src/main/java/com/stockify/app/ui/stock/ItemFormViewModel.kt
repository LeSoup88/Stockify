package com.stockify.app.ui.stock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.stockify.app.data.remote.ApiException
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.data.repository.ItemRepository
import com.stockify.app.data.repository.OpenFoodFactsRepository
import com.stockify.app.model.Catalog
import com.stockify.app.model.Item
import com.stockify.app.model.ItemForm
import com.stockify.app.model.Suggestion
import com.stockify.app.ui.FormViewModel
import com.stockify.app.ui.itemNameError
import com.stockify.app.ui.stockNumberError
import kotlinx.coroutines.launch

/** B3. [itemId] null = barang baru. */
class ItemFormViewModel(
    private val account: AccountRepository,
    private val repository: ItemRepository,
    food: OpenFoodFactsRepository,
    private val itemId: String?,
) : FormViewModel() {
    var catalog by mutableStateOf<Catalog?>(null)
        private set
    var loadError by mutableStateOf<String?>(null)
        private set

    /** Barang sebelum diedit. */
    var item by mutableStateOf<Item?>(null)
        private set

    /** Hasil untuk snackbar; terisi berarti layar ditutup. */
    var done by mutableStateOf<String?>(null)
        private set

    var name by mutableStateOf("")
        private set
    var categoryId by mutableStateOf<Int?>(null)
    var iconKey by mutableStateOf("package")
    var isPersonal by mutableStateOf(false)
    var tracked by mutableStateOf(false)
    var quantity by mutableStateOf("")
    var unit by mutableStateOf("buah")
    var lowThreshold by mutableStateOf("1")

    /** Pesan scan untuk snackbar; layar memanggil [noticeShown] setelah menampilkannya. */
    var notice by mutableStateOf<String?>(null)
        private set

    private val barcodeFill = BarcodeNameFill(
        viewModelScope,
        food,
        onFound = {
            name = it
            typing = false
            clearFieldError("name")
        },
        onMissing = { notice = "Produk tidak ditemukan, ketik namanya" },
    )
    val searching get() = barcodeFill.searching

    /** Saran hanya muncul setelah nama diketik, dan hilang setelah dipilih. */
    private var typing by mutableStateOf(false)

    val suggestions: List<Suggestion>
        get() {
            val query = name.trim()
            if (!typing || query.isEmpty()) return emptyList()
            return catalog?.suggestions.orEmpty()
                .filter { it.name.contains(query, ignoreCase = true) }
                .sortedByDescending { it.name.startsWith(query, ignoreCase = true) }
                .take(5)
        }

    /** Barang bersama hanya bisa dijadikan pribadi oleh penambahnya. */
    val canChangeKind get() = item?.let { it.isPersonal || it.createdBy == account.me.value?.user?.id } ?: true

    init {
        load()
    }

    fun load() {
        loadError = null
        viewModelScope.launch {
            try {
                if (itemId != null) {
                    val found = repository.list(account.householdId()).find { it.id == itemId }
                        ?: throw ApiException("ITEM_NOT_FOUND", "Barang ini sudah tidak ada.")
                    fill(found)
                }
                catalog = repository.catalog()
            } catch (e: ApiException) {
                loadError = e.message
            }
        }
    }

    private fun fill(found: Item) {
        item = found
        name = found.name
        categoryId = found.categoryId
        iconKey = found.iconKey
        isPersonal = found.isPersonal
        tracked = found.quantity != null
        quantity = found.quantity?.toString().orEmpty()
        found.unit?.let { unit = it }
        found.lowThreshold?.let { lowThreshold = it.toString() }
    }

    fun scanned(barcode: String?) {
        if (barcode != null) barcodeFill.scan(barcode)
    }

    fun scannerUnavailable() {
        notice = "Scan barcode belum bisa dipakai di HP ini. Ketik nama barangnya."
    }

    fun noticeShown() {
        notice = null
    }

    fun typeName(value: String) {
        barcodeFill.cancel()
        name = value
        typing = true
    }

    fun pick(suggestion: Suggestion) {
        barcodeFill.cancel()
        name = suggestion.name
        categoryId = suggestion.categoryId
        iconKey = suggestion.iconKey
        unit = suggestion.unit
        typing = false
        clearError()
    }

    fun save() = submit(
        "name" to itemNameError(name),
        "categoryId" to "Pilih kategorinya.".takeIf { categoryId == null },
        "quantity" to if (tracked) stockNumberError(quantity) else null,
        "lowThreshold" to if (tracked) stockNumberError(lowThreshold) else null,
    ) {
        val form = ItemForm(
            name = name.trim(),
            categoryId = checkNotNull(categoryId),
            iconKey = iconKey,
            isPersonal = isPersonal,
            quantity = if (tracked) quantity.toInt() else null,
            unit = if (tracked) unit else null,
            lowThreshold = if (tracked) lowThreshold.toInt() else null,
        )
        val household = account.householdId()
        val old = item
        done = if (old == null) {
            repository.create(household, form)
            "${form.name} ditambahkan"
        } else {
            repository.update(household, old.id, ItemForm(old), form)
            "${form.name} disimpan"
        }
    }

    fun delete() {
        val old = item ?: return
        submit {
            repository.delete(account.householdId(), old.id)
            done = "${old.name} dihapus"
        }
    }
}
