package com.coptimize.openinventory.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Stock(
    val id: String,
    val productId: String,
    val supplier: String?,
    val supplierContact: String?,
    val unitPrice: Double,
    val purchasePrice: Double,
    val purchaseDate: String?,
    val expiryDate: String?,
    val quantity: Int,
    val userId: String? = null
)
