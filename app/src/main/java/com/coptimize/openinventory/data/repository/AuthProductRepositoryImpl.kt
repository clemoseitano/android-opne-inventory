package com.coptimize.openinventory.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.coptimize.openinventory.data.auth.AuthDb // Import AuthDb
import com.coptimize.openinventory.data.auth.Products
import com.coptimize.openinventory.data.auth.SelectDeleted
import com.coptimize.openinventory.data.auth.Stocks
import com.coptimize.openinventory.data.model.Product
import com.coptimize.openinventory.data.model.Stock
import com.coptimize.openinventory.data.model.ProductPayload
import com.coptimize.openinventory.data.model.StockPayload
import com.coptimize.openinventory.ui.formatAsDateForDatabaseQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import java.util.UUID
import javax.inject.Inject

class AuthProductRepositoryImpl @Inject constructor(
    private val db: AuthDb
): ProductRepository {

    // Mapper for the Auth DB's generated class
    fun toDomain(t: Any /*Union[Products, SelectDeleted]*/): Product {
        when (t) {
            is Products -> {
                return Product(
                    id = t.id,
                    name = t.name,
                    category = t.category,
                    manufacturer = t.manufacturer,
                    barcode = t.barcode,
                    price = t.price,
                    tax = t.tax,
                    isTaxFlatRate = t.tax_is_flat_rate == 1L,
                    quantity = t.quantity.toInt(),
                    imagePath = t.image_path,
                    section = t.section,
                    shelf = t.shelf,
                    userId = t.user_id,
                    createdAt = t.created_at,
                    updatedAt = t.updated_at,
                    deletedAt = t.deleted_at
                )
            }
            is SelectDeleted -> {
                return Product(
                    id = t.id,
                    name = t.name,
                    category = t.category,
                    manufacturer = t.manufacturer,
                    barcode = t.barcode,
                    price = t.price,
                    tax = t.tax,
                    isTaxFlatRate = t.tax_is_flat_rate == 1L,
                    quantity = t.quantity.toInt(),
                    imagePath = t.image_path,
                    section = t.section,
                    shelf = t.shelf,
                    userId = t.user_id,
                    createdAt = t.created_at,
                    updatedAt = t.updated_at,
                    deletedAt = t.deleted_at
                )
            }

            else -> throw IllegalArgumentException("Unknown type passed to mapToDomainProduct: ${t::class.java}")
        }
    }

    fun toDomain(stock: Stocks): Stock {
        return Stock(
            id = stock.id,
            productId = stock.product_id.toString(),
            supplier = stock.supplier,
            supplierContact = stock.supplier_contact,
            purchasePrice = stock.purchase_price,
            purchaseDate = stock.purchase_date,
            expiryDate = stock.expiry_date,
            quantity = stock.quantity.toInt(),
            userId = stock.user_id,
            unitPrice = stock.unit_price,
        )
    }


    override fun getAllActiveProducts(): Flow<List<Product>> {
        return db.productQueries.selectAllActive()
            .asFlow()
            .mapToList(Dispatchers.IO)
            .map { products -> products.map { toDomain(it) } }
    }

    override fun getArchivedProducts(): Flow<List<Product>> {
        return db.productQueries.selectDeleted()
            .asFlow()
            .mapToList(Dispatchers.IO)
            .map { products -> products.map { toDomain(it) } }
    }

    override suspend fun getProduct(id: String): Product? {
        return withContext(Dispatchers.IO) {
            // The query name is the same, but it's called on the AuthDb instance.
            val productFromDb = db.productQueries.selectById(productId = id).executeAsOneOrNull()

            // The mapper is smart enough to handle the auth-specific generated class.
            productFromDb?.let { toDomain(it)}
        }
    }

    override suspend fun getLastStockForProduct(productId: String): Stock? {
        return withContext(Dispatchers.IO) {
            // The query name is the same, but it's called on the AuthDb instance.
            val stock = db.stockQueries.lastStockForProduct(pid = productId.toLong()).executeAsOneOrNull()

            stock?.let { toDomain(stock) }
        }
    }

    override suspend fun addProduct(product: Product, isFromSync: Boolean): String {
        requireNotNull(product.userId) { "User ID cannot be null in Auth mode" }
        return db.transactionWithResult {
            db.productQueries.insert(
                name = product.name,
                price = product.price,
                quantity = product.quantity.toLong(),
                category = product.category,
                barcode = product.barcode,
                manufacturer = product.manufacturer,
                tax = product.tax,
                tax_is_flat_rate = if (product.isTaxFlatRate) 1L else 0L,
                image_path = product.imagePath,
                section = product.section,
                shelf = product.shelf,
                user_id = product.userId
            )
            val newId = db.productQueries.getLastCreatedId().executeAsOneOrNull() ?: ""
            if (!isFromSync) {
                val payload = Json.encodeToString(ProductPayload(product.copy(id = newId)))
                db.syncLogQueries.insertLog(UUID.randomUUID().toString(), "UPSERT_PRODUCT", payload)
            }
            newId
        }
    }

    override suspend fun addStock(stock: Stock, isFromSync: Boolean) {
        db.transaction {
        db.stockQueries.insert(
            product_id = stock.productId.toLong(),
            supplier = stock.supplier,
            supplier_contact = stock.supplierContact,
            unit_price = stock.unitPrice,
            purchase_price = stock.purchasePrice,
            purchase_date = stock.purchaseDate,
            expiry_date = stock.expiryDate,
            quantity = stock.quantity.toLong(),
            user_id = stock.userId
        )
            if (!isFromSync) {
                val payload = Json.encodeToString(StockPayload(stock))
                db.syncLogQueries.insertLog(UUID.randomUUID().toString(), "ADD_STOCK", payload)
            }
        }
    }

    override suspend fun updateProductAndStock(product: Product, stock: Stock, isFromSync: Boolean) {
        requireNotNull(product.userId) { "User ID cannot be null in Auth mode" }
        db.transaction {
            db.productQueries.update(
                id = product.id,
                name = product.name,
                price = product.price,
                category = product.category,
                barcode = product.barcode,
                manufacturer = product.manufacturer,
                tax = product.tax,
                taxIsFlatRate = if (product.isTaxFlatRate) 1L else 0L,
                imagePath = product.imagePath,
                userId = product.userId,
                section = product.section,
                shelf = product.shelf,
                quantity_change = stock.quantity.toLong()
            )
            db.stockQueries.insert(
                product_id = stock.productId.toLong(),
                supplier = stock.supplier,
                supplier_contact = stock.supplierContact,
                unit_price = stock.unitPrice,
                purchase_price = stock.purchasePrice,
                purchase_date = stock.purchaseDate,
                expiry_date = stock.expiryDate,
                quantity = stock.quantity.toLong(),
                user_id = stock.userId
            )
            if (!isFromSync) {
                val pPayload = Json.encodeToString(ProductPayload(product))
                val sPayload = Json.encodeToString(StockPayload(stock))
                db.syncLogQueries.insertLog(UUID.randomUUID().toString(), "UPSERT_PRODUCT", pPayload)
                db.syncLogQueries.insertLog(UUID.randomUUID().toString(), "ADD_STOCK", sPayload)
            }
        }
    }

    override suspend fun updateProduct(product: Product, isFromSync: Boolean) {
        requireNotNull(product.userId) { "User ID cannot be null in Auth mode" }
        db.transaction {
            db.productQueries.update(
                id = product.id,
                name = product.name,
                price = product.price,
                category = product.category,
                barcode = product.barcode,
                manufacturer = product.manufacturer,
                tax = product.tax,
                taxIsFlatRate = if (product.isTaxFlatRate) 1L else 0L,
                imagePath = product.imagePath,
                userId = product.userId,
                section = product.section,
                shelf = product.shelf,
                quantity_change = 0L
            )
            if (!isFromSync) {
                val payload = Json.encodeToString(ProductPayload(product))
                db.syncLogQueries.insertLog(UUID.randomUUID().toString(), "UPSERT_PRODUCT", payload)
            }
        }
    }

    override suspend fun deleteProduct(productId: String, userId: String?, isFromSync: Boolean) {
        requireNotNull(userId) { "User ID is required for deletion in Auth mode" }
        db.transaction {
            db.productQueries.softDelete(productId, userId)
            if (!isFromSync) {
                db.syncLogQueries.insertLog(UUID.randomUUID().toString(), "DELETE_PRODUCT", productId)
            }
        }
    }

    override suspend fun restoreProduct(productId: String, userId: String?, isFromSync: Boolean) {
        db.transaction {
            db.productQueries.restore(userId=userId, productId=productId)
            if (!isFromSync) {
                db.syncLogQueries.insertLog(UUID.randomUUID().toString(), "RESTORE_PRODUCT", productId)
            }
        }
    }
}
