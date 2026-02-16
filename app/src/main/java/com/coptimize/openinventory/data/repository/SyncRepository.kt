package com.coptimize.openinventory.data.repository

import com.coptimize.openinventory.data.auth.AuthDb
import com.coptimize.openinventory.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SyncRepository @Inject constructor(
    private val dbManager: com.coptimize.openinventory.data.DatabaseManager,
    private val productRepository: ProductRepository,
    private val saleRepository: SaleRepository,
    private val customerRepository: CustomerRepository,
    private val userSessionRepository: UserSessionRepository
) {
    suspend fun processSync() = withContext(Dispatchers.IO) {
        val db = dbManager.getDb()
        if (db !is AuthDb) return@withContext

        // 1. Push Local Actions
        val unpushed = db.syncLogQueries.getUnpushed().executeAsList()
        unpushed.forEach { log ->
            try {
                // TODO: Call Django API to push log
                // val response = api.pushAction(log)
                // if (response.isSuccessful)
                db.syncLogQueries.markAsPushed(log.id)
            } catch (e: Exception) { e.printStackTrace() }
        }

        // 2. Pull Remote Actions
        // TODO: val remoteActions = api.pullActions(lastTimestamp)
        val remoteActions: List<SyncAction> = emptyList()

        remoteActions.forEach { action ->
            applyRemoteAction(action)
        }
    }

    private suspend fun applyRemoteAction(action: SyncAction) {
        val userId = userSessionRepository.getCurrentUserId() ?: "SYNC_SYSTEM"

        when (action.actionType) {
            "UPSERT_PRODUCT" -> {
                val payload = Json.decodeFromString<ProductPayload>(action.payload)
                productRepository.addProduct(payload.product, isFromSync = true)
            }
            "ADD_STOCK" -> {
                val payload = Json.decodeFromString<StockPayload>(action.payload)
                productRepository.addStock(payload.stock, isFromSync = true)
            }
            "RECORD_SALE" -> {
                val payload = Json.decodeFromString<SalePayload>(action.payload)
                saleRepository.recordSale(payload.cart, payload.customerId, userId, isFromSync = true)
            }
            "UPSERT_CUSTOMER" -> {
                val payload = Json.decodeFromString<CustomerPayload>(action.payload)
                customerRepository.updateCustomer(payload.name, payload.contact, payload.paymentMethod, payload.id, isFromSync = true)
            }
            "DELETE_PRODUCT" -> {
                productRepository.deleteProduct(action.payload, userId, isFromSync = true)
            }
            "RESTORE_PRODUCT" -> {
                productRepository.restoreProduct(action.payload, userId, isFromSync = true)
            }
        }
    }
}
