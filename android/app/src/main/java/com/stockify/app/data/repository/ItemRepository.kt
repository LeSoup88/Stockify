package com.stockify.app.data.repository

import com.stockify.app.data.remote.StockifyApi
import com.stockify.app.data.remote.apiCall
import com.stockify.app.data.remote.dto.QuantityRequest
import com.stockify.app.data.remote.dto.StatusRequest
import com.stockify.app.model.Catalog
import com.stockify.app.model.ItemForm
import com.stockify.app.model.ItemStatus

class ItemRepository(private val api: StockifyApi) {
    suspend fun list(householdId: String) = apiCall { api.items(householdId) }

    private var catalog: Catalog? = null

    /** Isinya tetap, jadi cukup diambil sekali selama aplikasi hidup. */
    suspend fun catalog() = catalog ?: apiCall { api.catalog() }.also { catalog = it }

    suspend fun create(householdId: String, form: ItemForm) =
        apiCall { api.createItem(householdId, form.toCreateBody()) }

    suspend fun update(householdId: String, id: String, old: ItemForm, new: ItemForm) =
        apiCall { api.updateItem(householdId, id, new.toUpdateBody(old)) }

    suspend fun delete(householdId: String, id: String) = apiCall { api.deleteItem(householdId, id) }

    suspend fun setStatus(householdId: String, id: String, status: ItemStatus) =
        apiCall { api.setItemStatus(householdId, id, StatusRequest(status)) }

    suspend fun setQuantity(householdId: String, id: String, quantity: Int) =
        apiCall { api.setItemQuantity(householdId, id, QuantityRequest(quantity)) }

    /** "-1 Pakai". */
    suspend fun use(householdId: String, id: String) = apiCall { api.useItem(householdId, id) }
}
