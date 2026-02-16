package com.coptimize.openinventory.data.repository

import com.coptimize.openinventory.data.model.Cart
import com.coptimize.openinventory.data.model.Sale
import com.coptimize.openinventory.data.model.SaleWithItems
import kotlinx.coroutines.flow.Flow

interface SaleRepository {

    /**
     * Gets a continuous stream of all sales records.
     */
    fun getAllSales(): Flow<List<Sale>>

    /**
     * Records a new sale as a single, atomic transaction.
     *
     * @return A Result wrapper containing the new Sale ID on success, or an Exception on failure.
     */
    suspend fun recordSale(cart: Cart, customerId: String?, userId: String?, isFromSync: Boolean = false): Result<String>

    fun getSalesWithItemsInRange(startDate: String, endDate: String):Flow<List<SaleWithItems>>
}
