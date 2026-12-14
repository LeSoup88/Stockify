package com.stockify.app.ui.purchase

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.stockify.app.data.remote.ApiException
import com.stockify.app.data.remote.dto.PurchaseLineRequest
import com.stockify.app.data.remote.dto.PurchaseRequest
import com.stockify.app.data.repository.AccountRepository
import com.stockify.app.data.repository.HouseholdRepository
import com.stockify.app.data.repository.ItemRepository
import com.stockify.app.data.repository.PurchaseRepository
import com.stockify.app.data.repository.ShoppingListRepository
import com.stockify.app.model.FormLine
import com.stockify.app.model.Item
import com.stockify.app.model.MAX_LINES
import com.stockify.app.model.Member
import com.stockify.app.model.Purchase
import com.stockify.app.model.ShoppingEntry
import com.stockify.app.model.purchaseChecks
import com.stockify.app.model.splitBill
import com.stockify.app.ui.FormViewModel
import com.stockify.app.ui.components.matchingItems
import com.stockify.app.ui.itemNameError
import com.stockify.app.ui.rupiah
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Kiriman ulang dijawab dengan struk yang sudah tersimpan, yang bisa berbeda jika form sempat diubah. */
internal fun Purchase.matches(request: PurchaseRequest) =
    total == request.lines.sumOf { it.price } &&
        lines.size == request.lines.size &&
        payer.userId == request.payerId &&
        shares.map { it.userId }.containsAll(request.participantIds)

/** C2. [entryIds]: entri Shopping List yang dicentang di C1. */
class PurchaseFormViewModel(
    private val account: AccountRepository,
    private val householdRepository: HouseholdRepository,
    private val itemRepository: ItemRepository,
    private val shoppingListRepository: ShoppingListRepository,
    private val repository: PurchaseRepository,
    private val entryIds: List<String>,
) : FormViewModel() {
    /** Satu form = satu ID, termasuk setelah rotasi dan "Coba lagi", jadi struknya tidak dobel. */
    private val id = UUID.randomUUID().toString()

    var loadError by mutableStateOf<String?>(null)
        private set

    /** null = masih dimuat. Aku selalu di urutan pertama. */
    var members by mutableStateOf<List<Member>?>(null)
        private set
    private var items by mutableStateOf(emptyList<Item>())
    private var entries by mutableStateOf(emptyList<ShoppingEntry>())

    var lines by mutableStateOf(emptyList<FormLine>())
        private set
    private var nextKey = 0

    /** Isian field tambah barang. */
    var name by mutableStateOf("")
        private set
    var nameError by mutableStateOf<String?>(null)
        private set

    var payerId by mutableStateOf("")
    var participantIds by mutableStateOf(emptySet<String>())
        private set

    /** null = hari ini, dikirim beserta jam saat disimpan. */
    var date by mutableStateOf<LocalDate?>(null)

    /** Dialog "Andi sudah mengklaim …". */
    var confirmClaims by mutableStateOf(false)

    /** Hasil untuk snackbar; terisi berarti layar ditutup. */
    var done by mutableStateOf<String?>(null)
        private set

    val myId get() = account.me.value?.user?.id.orEmpty()
    val solo get() = members.orEmpty().size <= 1
    val total get() = lines.sumOf { it.amount }
    val sharedTotal get() = lines.filter { !it.isPersonal }.sumOf { it.amount }
    val hasShared get() = lines.any { !it.isPersonal }
    val shares get() = splitBill(lines, payerId, participantIds, myId)
    val suggestions get() = matchingItems(items, lines.mapNotNull { it.item?.id }.toSet(), name)

    /** Entri yang akan dibeli, tetapi sudah diklaim orang lain (B17). */
    val claimedByOthers
        get() = entries.filter { entry ->
            entry.claimedBy != null && entry.claimedBy.userId != myId &&
                lines.any { it.entryId == entry.id || (it.item != null && it.item.id == entry.item?.id) }
        }

    init {
        load()
    }

    fun load() {
        loadError = null
        viewModelScope.launch {
            try {
                fetch()
            } catch (e: ApiException) {
                loadError = e.message
            }
        }
    }

    private suspend fun fetch() = coroutineScope {
        val household = account.householdId()
        val latestItems = async { itemRepository.list(household) }
        val latestEntries = async { shoppingListRepository.list(household) }
        val latest = householdRepository.get(household).members.sortedByDescending { it.userId == myId }
        items = latestItems.await()
        entries = latestEntries.await()

        val active = latest.map { it.userId }.toSet()
        if (members == null) {
            payerId = myId
            participantIds = active
            for (entryId in entryIds) entries.find { it.id == entryId }?.let(::addEntry)
        } else {
            if (payerId !in active) payerId = myId
            participantIds = participantIds intersect active
            lines = lines.map(::refreshed)
        }
        members = latest
    }

    /** Barang bersama yang sudah dihapus orang lain tetap bisa dicatat, sebagai barang bebas. */
    private fun refreshed(line: FormLine): FormLine {
        val old = line.item ?: return line
        val latest = items.find { it.id == old.id }
        return if (latest == null && old.isPersonal) line else line.copy(item = latest)
    }

    private fun addEntry(entry: ShoppingEntry) {
        val item = entry.item?.let { wanted -> items.find { it.id == wanted.id } }
        addLine(entry.name, item, entry.id.takeIf { entry.item == null })
    }

    private fun addLine(lineName: String, item: Item?, entryId: String?) {
        lines = lines + FormLine(nextKey++, lineName, item, entryId)
        name = ""
        clearError()
    }

    fun typeName(value: String) {
        name = value
        nameError = null
    }

    /** Nama yang sama dengan barang atau entri yang sudah ada dianggap barang atau entri itu. */
    fun add() {
        val typed = name.trim()
        val item = items.find { it.name.equals(typed, ignoreCase = true) }
        nameError = when {
            lines.size >= MAX_LINES -> "Maksimal $MAX_LINES barang dalam satu pembelian."
            item != null && lines.any { it.item?.id == item.id } -> "${item.name} sudah ada di pembelian ini."
            else -> itemNameError(typed)
        }
        if (nameError != null) return
        val entry = entries.find { entry ->
            entry.item == null && entry.name.equals(typed, ignoreCase = true) && lines.none { it.entryId == entry.id }
        }
        addLine(item?.name ?: typed, item, entry?.id.takeIf { item == null })
    }

    fun addItem(item: Item) {
        name = item.name
        add()
    }

    fun change(line: FormLine) {
        val i = lines.indexOfFirst { it.key == line.key }
        if (line.price != lines[i].price) clearFieldError("lines.$i.price")
        if (line.quantity != lines[i].quantity) clearFieldError("lines.$i.quantity")
        lines = lines.map { if (it.key == line.key) line else it }
    }

    /** Nomor baris di pesan error bergeser, jadi pesannya dihapus. */
    fun remove(line: FormLine) {
        lines = lines.filter { it.key != line.key }
        clearError()
    }

    fun toggleParticipant(userId: String) {
        clearFieldError("participantIds")
        participantIds = if (userId in participantIds) participantIds - userId else participantIds + userId
    }

    fun save(claimsConfirmed: Boolean = false) {
        if (done != null) return
        submit(*purchaseChecks(lines, participantIds).toTypedArray()) {
            if (!claimsConfirmed && claimedByOthers.isNotEmpty()) {
                confirmClaims = true
                return@submit
            }
            val request = request()
            try {
                val saved = repository.create(account.householdId(), request)
                done = if (saved.matches(request)) "Pembelian ${rupiah(saved.total)} dicatat"
                else "Pembelian ini sudah tersimpan dengan isian sebelumnya. Cek di Riwayat."
            } catch (e: ApiException) {
                // Server menolak: barang atau anggotanya mungkin baru diubah orang lain.
                if (e.code != ApiException.NETWORK_ERROR && e.code != ApiException.UNKNOWN_ERROR) {
                    try {
                        fetch()
                    } catch (_: ApiException) {
                        // Pesan penolakannya lebih penting.
                    }
                }
                throw e
            }
        }
    }

    private fun request() = PurchaseRequest(
        id = id,
        // Tanggal lampau tidak punya jam, jadi dipakai tengah hari.
        purchasedAt = (date?.atTime(12, 0)?.atZone(ZoneId.systemDefault())?.toInstant() ?: Instant.now()).toString(),
        payerId = payerId,
        participantIds = if (hasShared) participantIds.toList() else emptyList(),
        lines = lines.map { line ->
            PurchaseLineRequest(
                price = line.amount,
                itemId = line.item?.id,
                name = line.name.takeIf { line.item == null },
                entryId = line.entryId,
                quantity = if (line.isTracked) line.quantity.toInt() else null,
            )
        },
    )
}
