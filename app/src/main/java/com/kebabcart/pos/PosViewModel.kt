package com.kebabcart.pos

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.kebabcart.pos.core.DraftLine
import com.kebabcart.pos.core.Pin
import com.kebabcart.pos.core.Receipt
import com.kebabcart.pos.core.ReceiptLine
import com.kebabcart.pos.core.SaleDraft
import com.kebabcart.pos.core.addLine
import com.kebabcart.pos.core.businessDate
import com.kebabcart.pos.core.changeQuantity
import com.kebabcart.pos.core.total
import com.kebabcart.pos.data.Addon
import com.kebabcart.pos.data.Menu
import com.kebabcart.pos.data.MenuItem
import com.kebabcart.pos.data.MenuRepository
import com.kebabcart.pos.data.SaleRepository
import com.kebabcart.pos.data.SettingEntity
import com.kebabcart.pos.data.StaffEntity
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val ADMIN_ID = "admin"

enum class Screen { SELL, CHECKOUT, DONE, ADMIN }

class PosViewModel(app: Application) : AndroidViewModel(app) {
    private val db = (app as PosApp).db
    private val menuRepo = MenuRepository(db)

    val menu = menuRepo.menu.stateIn(viewModelScope, SharingStarted.Eagerly, Menu())
    /** null while still loading. */
    val settings = db.work().settings()
        .map { list -> list.associate { it.key to it.value } as Map<String, String>? }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val unsynced = db.work().unsyncedSales().stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    var screen by mutableStateOf(Screen.SELL); private set
    var cart by mutableStateOf(emptyList<DraftLine>()); private set
    var cashReceived by mutableStateOf(0L)
    var method by mutableStateOf("cash")
    var saving by mutableStateOf(false); private set
    var receipt by mutableStateOf<Receipt?>(null); private set
    var message by mutableStateOf<String?>(null)
    var nextQueueNo by mutableStateOf(1); private set
    private var orderId = ""
    private var wrongPins = 0
    private var lockedUntil = 0L

    init { refreshQueueNo() }

    fun refreshQueueNo() = viewModelScope.launch {
        nextQueueNo = db.orders().lastQueueNo(businessDate(System.currentTimeMillis())) + 1
    }

    fun add(line: DraftLine) { cart = cart.addLine(line) }
    fun change(index: Int, delta: Int) { cart = cart.changeQuantity(index, delta) }
    fun clearCart() { cart = emptyList() }

    fun checkout() {
        if (cart.isEmpty()) return
        orderId = UUID.randomUUID().toString()
        cashReceived = 0
        method = "cash"
        refreshQueueNo()
        screen = Screen.CHECKOUT
    }

    fun backToSell() {
        if (saving) return
        screen = Screen.SELL
        refreshQueueNo()
    }

    fun openAdmin() { screen = Screen.ADMIN }

    fun confirmPayment() {
        if (saving || screen != Screen.CHECKOUT) return
        val s = settings.value ?: return
        if (method == "cash" && cashReceived < cart.total()) return
        saving = true
        val draft = SaleDraft(orderId, cart, method, cashReceived.takeIf { method == "cash" }, s["cashierName"].orEmpty())
        viewModelScope.launch {
            try {
                val order = SaleRepository(db, s["deviceCode"] ?: "A").completeSale(draft)
                val lines = db.orders().lines(order.id).map {
                    val title = if (it.variationName.isBlank()) it.productName else "${it.productName} (${it.variationName})"
                    ReceiptLine(title, it.addonsText, it.quantity, it.unitPrice + it.addonsTotal, it.lineTotal)
                }
                receipt = Receipt(
                    s["businessName"].orEmpty(), s["address"].orEmpty(), s["phone"].orEmpty(),
                    order.queueNo, order.orderCode, order.createdAt, order.cashierName, lines,
                    order.total, order.paymentMethod, order.cashReceived, order.changeGiven,
                )
                cart = emptyList()
                screen = Screen.DONE
            } catch (e: Exception) {
                // The transaction rolled back, so nothing was sold. The cart stays.
                message = "Penjualan BELUM tersimpan: ${e.message}"
            } finally {
                saving = false
            }
        }
    }

    fun setUp(businessName: String, address: String, phone: String, deviceCode: String, cashier: String, pin: String) =
        viewModelScope.launch {
            val salt = Pin.newSalt()
            val hash = withContext(Dispatchers.Default) { Pin.hash(pin, salt) }
            db.withTransaction {
                db.work().saveStaff(StaffEntity(ADMIN_ID, "Admin", "admin", hash, salt))
                mapOf(
                    "businessName" to businessName, "address" to address, "phone" to phone,
                    "deviceCode" to deviceCode, "cashierName" to cashier,
                ).forEach { db.work().saveSetting(SettingEntity(it.key, it.value.trim())) }
            }
        }

    fun setCashierName(name: String) = viewModelScope.launch {
        db.work().saveSetting(SettingEntity("cashierName", name.trim()))
    }

    /** Five wrong PINs lock the keypad for 30 seconds. */
    fun checkPin(pin: String, onResult: (String?) -> Unit) = viewModelScope.launch {
        if (System.currentTimeMillis() < lockedUntil) {
            onResult("Terlalu banyak percobaan. Tunggu 30 detik.")
            return@launch
        }
        val admin = db.work().staff(ADMIN_ID)
        val ok = admin != null && withContext(Dispatchers.Default) { Pin.hash(pin, admin.pinSalt) } == admin.pinHash
        if (ok) {
            wrongPins = 0
            onResult(null)
        } else {
            if (++wrongPins >= 5) { wrongPins = 0; lockedUntil = System.currentTimeMillis() + 30_000 }
            onResult("PIN salah")
        }
    }

    fun saveItem(item: MenuItem) = viewModelScope.launch {
        menuRepo.saveItem(item, menu.value.addons.map { it.id })
        message = "${item.name} disimpan"
    }

    fun saveAddon(addon: Addon) = viewModelScope.launch {
        menuRepo.saveAddon(addon)
        message = "${addon.name} disimpan"
    }
}
