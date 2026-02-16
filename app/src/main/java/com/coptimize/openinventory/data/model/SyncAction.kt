package com.coptimize.openinventory.data.model

import kotlinx.serialization.Serializable

@Serializable
data class SyncAction(
    val id: String,
    val actionType: String,
    val payload: String,
    val createdAt: String? = null
)

@Serializable
data class ProductPayload(
    val product: Product
)

@Serializable
data class StockPayload(
    val stock: Stock
)

@Serializable
data class SalePayload(
    val cart: Cart,
    val customerId: String?
)

@Serializable
data class CustomerPayload(
    val id: String,
    val name: String?,
    val contact: String?,
    val paymentMethod: String?
)
