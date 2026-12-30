package com.kebabcart.pos.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CategoryEntity::class, ProductEntity::class, VariationEntity::class,
        ModifierGroupEntity::class, ModifierEntity::class, ProductModifierGroupEntity::class,
        OrderEntity::class, OrderLineEntity::class, OrderLineModifierEntity::class, OrderEventEntity::class,
        StaffEntity::class, PaymentMethodEntity::class, SettingEntity::class,
        SyncItemEntity::class, PrintJobEntity::class, AuditEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class PosDatabase : RoomDatabase() {
    abstract fun menu(): MenuDao
    abstract fun orders(): OrderDao
    abstract fun work(): WorkDao

    companion object {
        // Keep one instance for the whole app.
        // No destructive migration: an app update must never wipe sales.
        fun open(context: Context): PosDatabase =
            Room.databaseBuilder(context.applicationContext, PosDatabase::class.java, "pos.db")
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("INSERT INTO payment_methods (code, label, position, active) VALUES ('cash', 'Tunai', 0, 1), ('qris', 'QRIS', 1, 1)")
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        // Flush each sale to disk before reporting success.
                        db.execSQL("PRAGMA synchronous = FULL")
                    }
                })
                .build()
    }
}
