package com.kebabcart.pos.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MenuDao {
    @Query("SELECT * FROM categories WHERE active = 1 ORDER BY position, name")
    fun categories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM products WHERE active = 1 ORDER BY name")
    fun products(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM variations WHERE productId = :productId AND active = 1 ORDER BY position")
    suspend fun variations(productId: String): List<VariationEntity>

    @Query("SELECT g.* FROM modifier_groups g JOIN product_modifier_groups pg ON pg.groupId = g.id WHERE pg.productId = :productId AND pg.active = 1 AND g.active = 1 ORDER BY g.name")
    suspend fun modifierGroups(productId: String): List<ModifierGroupEntity>

    @Query("SELECT * FROM modifiers WHERE groupId = :groupId AND active = 1 ORDER BY name")
    suspend fun modifiers(groupId: String): List<ModifierEntity>

    @Query("SELECT * FROM categories")
    suspend fun allCategories(): List<CategoryEntity>

    @Query("SELECT * FROM products ORDER BY active DESC, name")
    fun allProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM variations ORDER BY position")
    fun allVariations(): Flow<List<VariationEntity>>

    @Query("SELECT * FROM modifiers ORDER BY name")
    fun allModifiers(): Flow<List<ModifierEntity>>

    @Query("SELECT * FROM product_modifier_groups WHERE active = 1")
    fun links(): Flow<List<ProductModifierGroupEntity>>

    // Upsert, never REPLACE: REPLACE deletes the old row and breaks links to it.
    @Upsert suspend fun save(category: CategoryEntity)
    @Upsert suspend fun save(product: ProductEntity)
    @Upsert suspend fun save(variation: VariationEntity)
    @Upsert suspend fun save(group: ModifierGroupEntity)
    @Upsert suspend fun save(modifier: ModifierEntity)
    @Upsert suspend fun save(link: ProductModifierGroupEntity)
}

/** Sales have inserts and reads only: no update or delete exists. */
@Dao
interface OrderDao {
    @Insert suspend fun insert(order: OrderEntity)
    @Insert suspend fun insertLines(lines: List<OrderLineEntity>)
    @Insert suspend fun insertModifiers(modifiers: List<OrderLineModifierEntity>)
    @Insert suspend fun insertEvent(event: OrderEventEntity)

    @Query("SELECT * FROM orders WHERE id = :id")
    suspend fun order(id: String): OrderEntity?

    @Query("SELECT * FROM order_lines WHERE orderId = :orderId ORDER BY lineNo")
    suspend fun lines(orderId: String): List<OrderLineEntity>

    @Query("SELECT * FROM orders WHERE businessDate = :date ORDER BY createdAt DESC")
    fun ordersOn(date: String): Flow<List<OrderEntity>>

    @Query("SELECT COALESCE(MAX(queueNo), 0) FROM orders WHERE businessDate = :date")
    suspend fun lastQueueNo(date: String): Int
}

@Dao
interface WorkDao {
    @Insert suspend fun enqueue(item: SyncItemEntity)

    @Query("SELECT * FROM sync_queue ORDER BY seq LIMIT :limit")
    suspend fun pending(limit: Int): List<SyncItemEntity>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE kind IN ('order', 'event')")
    fun unsyncedSales(): Flow<Int>

    @Query("DELETE FROM sync_queue WHERE seq = :seq")
    suspend fun synced(seq: Long)

    @Query("UPDATE sync_queue SET attempts = attempts + 1, lastError = :error WHERE seq = :seq")
    suspend fun syncFailed(seq: Long, error: String)

    @Insert suspend fun addPrintJob(job: PrintJobEntity): Long

    @Query("UPDATE print_jobs SET printedAt = :at, attempts = attempts + 1, lastError = NULL WHERE id = :id")
    suspend fun printed(id: Long, at: Long)

    @Query("UPDATE print_jobs SET attempts = attempts + 1, lastError = :error WHERE id = :id")
    suspend fun printFailed(id: Long, error: String)

    @Query("SELECT * FROM staff WHERE id = :id AND active = 1")
    suspend fun staff(id: String): StaffEntity?

    @Insert suspend fun audit(entry: AuditEntity)

    @Upsert suspend fun saveStaff(staff: StaffEntity)

    @Query("SELECT * FROM settings")
    fun settings(): Flow<List<SettingEntity>>

    @Upsert suspend fun saveSetting(setting: SettingEntity)
}
