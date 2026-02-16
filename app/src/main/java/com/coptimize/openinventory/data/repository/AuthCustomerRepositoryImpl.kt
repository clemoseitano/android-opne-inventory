package com.coptimize.openinventory.data.repository

import com.coptimize.openinventory.data.auth.AuthDb
import com.coptimize.openinventory.data.model.CustomerPayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import java.util.UUID
import javax.inject.Inject

class AuthCustomerRepositoryImpl @Inject constructor(
    private val db: AuthDb
) : CustomerRepository {
    override suspend fun addCustomer(name: String?, contact: String?, paymentMethod: String?, isFromSync: Boolean): String {
        return withContext(Dispatchers.IO) {
            db.transactionWithResult {
                db.customerQueries.insert(
                    name = name,
                    contact = contact,
                    payment_method = paymentMethod
                )
                val newCustomerId = db.customerQueries.getLastCreatedId().executeAsOneOrNull()?:""
                if (!isFromSync) {
                    val payload = Json.encodeToString(CustomerPayload(newCustomerId, name, contact, paymentMethod))
                    db.syncLogQueries.insertLog(UUID.randomUUID().toString(), "UPSERT_CUSTOMER", payload)
                }
                newCustomerId
            }
        }
    }

    override suspend fun updateCustomer(
        customerName: String?,
        customerContact: String?,
        paymentMethod: String?,
        customerId: String,
        isFromSync: Boolean
    ) {
        return withContext(Dispatchers.IO) {
            db.transaction {
                db.customerQueries.update(
                    name = customerName,
                    contact = customerContact,
                    payment_method = paymentMethod,
                    id=customerId
                )
                if (!isFromSync) {
                    val payload = Json.encodeToString(CustomerPayload(customerId, customerName, customerContact, paymentMethod))
                    db.syncLogQueries.insertLog(UUID.randomUUID().toString(), "UPSERT_CUSTOMER", payload)
                }
            }
        }
    }
}
