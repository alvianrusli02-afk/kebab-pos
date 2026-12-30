package com.kebabcart.pos.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Money is whole rupiah (Long). Time is epoch milliseconds (UTC).

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val position: Int = 0,
    val active: Boolean = true,
    val updatedAt: Long,
)

@Entity(tableName = "products", indices = [Index("categoryId")],
    foreignKeys = [ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"])])
data class ProductEntity(
    @PrimaryKey val id: String,
    val categoryId: String,
    val name: String,
    val active: Boolean = true,
    val soldOut: Boolean = false,
    val updatedAt: Long,
)

/** A product without sizes has one variation with an empty name. */
@Entity(tableName = "variations", indices = [Index("productId")],
    foreignKeys = [ForeignKey(entity = ProductEntity::class, parentColumns = ["id"], childColumns = ["productId"])])
data class VariationEntity(
    @PrimaryKey val id: String,
    val productId: String,
    val name: String,
    val price: Long,
    val position: Int = 0,
    val active: Boolean = true,
    val updatedAt: Long,
)

@Entity(tableName = "modifier_groups")
data class ModifierGroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val minSelect: Int = 0,
    val maxSelect: Int = 1,
    val active: Boolean = true,
    val updatedAt: Long,
)

@Entity(tableName = "modifiers", indices = [Index("groupId")],
    foreignKeys = [ForeignKey(entity = ModifierGroupEntity::class, parentColumns = ["id"], childColumns = ["groupId"])])
data class ModifierEntity(
    @PrimaryKey val id: String,
    val groupId: String,
    val name: String,
    val price: Long = 0,
    val maxQuantity: Int = 1,
    val active: Boolean = true,
    val updatedAt: Long,
)

@Entity(tableName = "product_modifier_groups", primaryKeys = ["productId", "groupId"], indices = [Index("groupId")])
data class ProductModifierGroupEntity(
    val productId: String,
    val groupId: String,
    val active: Boolean = true,
    val updatedAt: Long,
)

@Entity(tableName = "orders", indices = [Index(value = ["orderCode"], unique = true), Index("businessDate")])
data class OrderEntity(
    @PrimaryKey val id: String,
    val orderCode: String,
    val deviceCode: String,
    val queueNo: Int,
    val createdAt: Long,
    val businessDate: String, // yyyy-MM-dd in WIB
    val cashierName: String,
    val paymentMethod: String,
    val subtotal: Long,
    val discount: Long,
    val total: Long,
    val cashReceived: Long?,
    val changeGiven: Long?,
)

/** Names and prices are copies, deliberately not linked to the menu tables. */
@Entity(tableName = "order_lines", indices = [Index("orderId")],
    foreignKeys = [ForeignKey(entity = OrderEntity::class, parentColumns = ["id"], childColumns = ["orderId"])])
data class OrderLineEntity(
    @PrimaryKey val id: String,
    val orderId: String,
    val lineNo: Int,
    val productName: String,
    val categoryName: String,
    val variationName: String,
    val unitPrice: Long,
    val addonsText: String,
    val addonsTotal: Long,
    val quantity: Int,
    val discount: Long,
    val lineTotal: Long,
)

@Entity(tableName = "order_line_modifiers", primaryKeys = ["lineId", "position"],
    foreignKeys = [ForeignKey(entity = OrderLineEntity::class, parentColumns = ["id"], childColumns = ["lineId"])])
data class OrderLineModifierEntity(
    val lineId: String,
    val position: Int,
    val name: String,
    val price: Long,
    val quantity: Int,
)

/** Void or refund. The unique index allows only one per sale. */
@Entity(tableName = "order_events", indices = [Index(value = ["orderId"], unique = true)],
    foreignKeys = [ForeignKey(entity = OrderEntity::class, parentColumns = ["id"], childColumns = ["orderId"])])
data class OrderEventEntity(
    @PrimaryKey val id: String,
    val orderId: String,
    val type: String, // "void" or "refund"
    val reason: String,
    val approvedBy: String,
    val createdAt: Long,
    val businessDate: String,
)

@Entity(tableName = "staff")
data class StaffEntity(
    @PrimaryKey val id: String,
    val name: String,
    val role: String, // "admin" or "cashier"
    val pinHash: String,
    val pinSalt: String,
    val active: Boolean = true,
)

@Entity(tableName = "payment_methods")
data class PaymentMethodEntity(
    @PrimaryKey val code: String,
    val label: String,
    val position: Int,
    val active: Boolean = true,
)

@Entity(tableName = "settings")
data class SettingEntity(@PrimaryKey val key: String, val value: String)

@Entity(tableName = "sync_queue", indices = [Index(value = ["kind", "refId"], unique = true)])
data class SyncItemEntity(
    @PrimaryKey(autoGenerate = true) val seq: Long = 0,
    val kind: String, // "order", "event", or a menu table name
    val refId: String,
    val createdAt: Long,
    val attempts: Int = 0,
    val lastError: String? = null,
)

@Entity(tableName = "print_jobs", indices = [Index("orderId")])
data class PrintJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderId: String,
    val createdAt: Long,
    val printedAt: Long? = null,
    val attempts: Int = 0,
    val lastError: String? = null,
)

@Entity(tableName = "audit_log")
data class AuditEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val at: Long,
    val staffName: String,
    val action: String,
    val detail: String,
)
