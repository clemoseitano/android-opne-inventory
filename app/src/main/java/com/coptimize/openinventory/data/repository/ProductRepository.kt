package com.coptimize.openinventory.data.repository

import com.coptimize.openinventory.data.model.Product
import com.coptimize.openinventory.data.model.Stock
import kotlinx.coroutines.flow.Flow

// This is the contract. The ViewModel only knows about this.
interface ProductRepository {
    fun getAllActiveProducts(): Flow<List<Product>>

    fun getArchivedProducts(): Flow<List<Product>>

    suspend fun getProduct(id: String): Product?

    suspend fun getLastStockForProduct(productId: String): Stock?

    suspend fun addProduct(product: Product, isFromSync: Boolean = false): String

    suspend fun addStock(stock: Stock, isFromSync: Boolean = false)

    suspend fun updateProductAndStock(product: Product, stock: Stock, isFromSync: Boolean = false)

    suspend fun updateProduct(product: Product, isFromSync: Boolean = false)

    suspend fun deleteProduct(productId: String, userId: String? = null, isFromSync: Boolean = false) // userId is optional

    suspend fun restoreProduct(productId: String, userId: String? = null, isFromSync: Boolean = false) // userId is optional
}
