package com.kebabcart.pos.data

import androidx.room.withTransaction
import com.kebabcart.pos.core.SaleDraft
import com.kebabcart.pos.core.businessDate
import com.kebabcart.pos.core.orderCode
import com.kebabcart.pos.core.total
import java.util.UUID

class SaleRepository(
    private val db: PosDatabase,
    private val deviceCode: String,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** Saves the sale, its sync entry and its print job together, or nothing. */
    suspend fun completeSale(draft: SaleDraft): OrderEntity = db.withTransaction {
        // A second tap or a retry after a restart returns the same sale.
        db.orders().order(draft.orderId)?.let { return@withTransaction it }

        require(draft.lines.isNotEmpty()) { "Empty order" }
        require(draft.lines.all { it.quantity > 0 && it.unitPrice >= 0 }) { "Invalid line" }
        val total = draft.lines.total()
        val cash = if (draft.paymentMethod == "cash") draft.cashReceived else null
        if (draft.paymentMethod == "cash") require(cash != null && cash >= total) { "Not enough cash" }

        val now = clock()
        val day = businessDate(now)
        val queueNo = db.orders().lastQueueNo(day) + 1
        val order = OrderEntity(
            id = draft.orderId,
            orderCode = orderCode(deviceCode, now, queueNo),
            deviceCode = deviceCode, queueNo = queueNo, createdAt = now, businessDate = day,
            cashierName = draft.cashierName, paymentMethod = draft.paymentMethod,
            subtotal = total, discount = 0, total = total,
            cashReceived = cash, changeGiven = cash?.let { it - total },
        )
        db.orders().insert(order)

        val lines = draft.lines.mapIndexed { i, l ->
            OrderLineEntity(
                id = UUID.randomUUID().toString(), orderId = order.id, lineNo = i + 1,
                productName = l.productName, categoryName = l.categoryName, variationName = l.variationName,
                unitPrice = l.unitPrice,
                addonsText = l.addonsText,
                addonsTotal = l.addonsTotal, quantity = l.quantity, discount = 0, lineTotal = l.lineTotal,
            )
        }
        db.orders().insertLines(lines)
        db.orders().insertModifiers(draft.lines.zip(lines).flatMap { (d, saved) ->
            d.addons.mapIndexed { i, a -> OrderLineModifierEntity(saved.id, i, a.name, a.price, a.quantity) }
        })
        db.work().enqueue(SyncItemEntity(kind = "order", refId = order.id, createdAt = now))
        db.work().addPrintJob(PrintJobEntity(orderId = order.id, createdAt = now))
        order
    }

    /** The caller verifies the admin's PIN first. The original sale is untouched. */
    suspend fun voidSale(orderId: String, reason: String, adminId: String) = db.withTransaction {
        val admin = db.work().staff(adminId)
        require(admin?.role == "admin") { "Only an admin can void" }
        require(reason.isNotBlank()) { "A reason is required" }
        val now = clock()
        val event = OrderEventEntity(
            id = UUID.randomUUID().toString(), orderId = orderId, type = "void", reason = reason.trim(),
            approvedBy = admin!!.name, createdAt = now,
            businessDate = businessDate(now),
        )
        db.orders().insertEvent(event) // fails if this sale was already voided
        db.work().enqueue(SyncItemEntity(kind = "event", refId = event.id, createdAt = now))
        db.work().audit(AuditEntity(at = now, staffName = admin.name, action = "void", detail = orderId))
    }
}
