package com.kebabcart.pos.core

import java.security.SecureRandom
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// Plain Kotlin, no Android, so it can be tested anywhere. Money is whole rupiah.

val WIB: ZoneId = ZoneId.of("Asia/Jakarta")
const val MAX_MONEY = 99_999_999L
const val MAX_QUANTITY = 99

data class DraftAddon(val name: String, val price: Long, val quantity: Int = 1)

data class DraftLine(
    val productName: String,
    val categoryName: String,
    val variationName: String,
    val unitPrice: Long,
    val addons: List<DraftAddon>,
    val quantity: Int,
) {
    val addonsTotal: Long get() = addons.sumOf { it.price * it.quantity }
    val eachTotal: Long get() = unitPrice + addonsTotal
    val lineTotal: Long get() = eachTotal * quantity
    val title: String get() = if (variationName.isBlank()) productName else "$productName ($variationName)"
    val addonsText: String
        get() = addons.joinToString { if (it.quantity > 1) "${it.name} x${it.quantity}" else it.name }
}

/** orderId is created once, when the checkout screen opens. */
data class SaleDraft(
    val orderId: String,
    val lines: List<DraftLine>,
    val paymentMethod: String,
    val cashReceived: Long?,
    val cashierName: String,
)

fun List<DraftLine>.total(): Long = sumOf { it.lineTotal }

/** Identical items (same size, price and add-ons) share one line. */
fun List<DraftLine>.addLine(line: DraftLine): List<DraftLine> {
    val i = indexOfFirst { it.copy(quantity = 1) == line.copy(quantity = 1) }
    return if (i < 0) this + line else changeQuantity(i, line.quantity)
}

/** A line that reaches zero is removed. */
fun List<DraftLine>.changeQuantity(index: Int, delta: Int): List<DraftLine> =
    mapIndexed { i, l -> if (i == index) l.copy(quantity = (l.quantity + delta).coerceAtMost(MAX_QUANTITY)) else l }
        .filter { it.quantity > 0 }

fun rupiah(amount: Long): String {
    val digits = kotlin.math.abs(amount).toString().reversed().chunked(3).joinToString(".").reversed()
    return (if (amount < 0) "-Rp " else "Rp ") + digits
}

/** Keypad input: "0".."9", "000". */
fun typeAmount(current: Long, key: String): Long =
    (current.toString() + key).toLong().coerceAtMost(MAX_MONEY)

fun eraseDigit(current: Long): Long = current / 10

fun parsePrice(text: String): Long? =
    text.filter { it.isDigit() }.takeIf { it.isNotEmpty() && it.length <= 8 }?.toLong()

/** Exact money, then the next Rp 50.000 and Rp 100.000 notes. */
fun quickCash(total: Long): List<Long> =
    listOf(total, roundUp(total, 50_000), roundUp(total, 100_000)).distinct()

private fun roundUp(value: Long, step: Long) = (value + step - 1) / step * step

fun businessDate(millis: Long): String = Instant.ofEpochMilli(millis).atZone(WIB).toLocalDate().toString()

fun orderCode(deviceCode: String, millis: Long, queueNo: Int): String {
    val day = Instant.ofEpochMilli(millis).atZone(WIB).format(DateTimeFormatter.ofPattern("yyMMdd"))
    return "%s-%s-%03d".format(deviceCode, day, queueNo)
}

object Pin {
    fun valid(pin: String) = pin.length in 4..8 && pin.all { it in '0'..'9' }

    fun newSalt(): String = ByteArray(16).also { SecureRandom().nextBytes(it) }.hex()

    fun hash(pin: String, salt: String): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt.toByteArray(), 60_000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded.hex()
    }

    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
}
