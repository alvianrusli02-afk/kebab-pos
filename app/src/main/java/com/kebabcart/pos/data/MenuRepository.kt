package com.kebabcart.pos.data

import androidx.room.withTransaction
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class Size(val id: String?, val name: String, val price: Long)

/** An add-on is stored as a group holding one option with the same ID. */
data class Addon(val id: String, val name: String, val price: Long, val maxQuantity: Int, val active: Boolean)

data class MenuItem(
    val id: String,
    val name: String,
    val category: String,
    val categoryPosition: Int,
    val sizes: List<Size>,
    val addonIds: Set<String>,
    val active: Boolean,
    val soldOut: Boolean,
)

data class Menu(val items: List<MenuItem> = emptyList(), val addons: List<Addon> = emptyList())

class MenuRepository(private val db: PosDatabase, private val clock: () -> Long = System::currentTimeMillis) {
    private val dao = db.menu()

    val menu: Flow<Menu> = combine(
        dao.categories(), dao.allProducts(), dao.allVariations(), dao.allModifiers(), dao.links(),
    ) { categories, products, variations, modifiers, links ->
        val byId = categories.associateBy { it.id }
        val sizes = variations.filter { it.active }.groupBy { it.productId }
        val addonIds = links.groupBy({ it.productId }, { it.groupId })
        Menu(
            items = products.map { p ->
                MenuItem(
                    id = p.id, name = p.name,
                    category = byId[p.categoryId]?.name.orEmpty(),
                    categoryPosition = byId[p.categoryId]?.position ?: 0,
                    sizes = sizes[p.id].orEmpty().map { Size(it.id, it.name, it.price) },
                    addonIds = addonIds[p.id].orEmpty().toSet(),
                    active = p.active, soldOut = p.soldOut,
                )
            },
            addons = modifiers.map { Addon(it.id, it.name, it.price, it.maxQuantity, it.active) },
        )
    }

    suspend fun saveItem(item: MenuItem, allAddonIds: List<String>) = db.withTransaction {
        require(item.name.isNotBlank() && item.category.isNotBlank() && item.sizes.isNotEmpty())
        val now = clock()
        val categories = dao.allCategories()
        val category = categories.find { it.name.equals(item.category.trim(), ignoreCase = true) }
            ?: CategoryEntity(UUID.randomUUID().toString(), item.category.trim(), categories.size, true, now)
        dao.save(category.copy(active = true, updatedAt = now))
        val id = item.id.ifEmpty { UUID.randomUUID().toString() }
        dao.save(ProductEntity(id, category.id, item.name.trim(), item.active, item.soldOut, now))

        // Removed sizes are switched off, not deleted.
        val kept = item.sizes.mapNotNull { it.id }.toSet()
        dao.variations(id).filter { it.id !in kept }.forEach { dao.save(it.copy(active = false, updatedAt = now)) }
        item.sizes.forEachIndexed { i, s ->
            dao.save(VariationEntity(s.id ?: UUID.randomUUID().toString(), id, s.name.trim(), s.price, i, true, now))
        }
        allAddonIds.forEach { dao.save(ProductModifierGroupEntity(id, it, it in item.addonIds, now)) }
    }

    suspend fun saveAddon(addon: Addon) = db.withTransaction {
        require(addon.name.isNotBlank() && addon.price >= 0 && addon.maxQuantity >= 1)
        val now = clock()
        val id = addon.id.ifEmpty { UUID.randomUUID().toString() }
        dao.save(ModifierGroupEntity(id, addon.name.trim(), 0, addon.maxQuantity, addon.active, now))
        dao.save(ModifierEntity(id, id, addon.name.trim(), addon.price, addon.maxQuantity, addon.active, now))
    }
}
