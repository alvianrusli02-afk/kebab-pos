package com.kebabcart.pos.core

import java.time.Instant
import java.time.format.DateTimeFormatter

/** 58mm paper fits 32 characters in the printer's normal font. */
const val RECEIPT_WIDTH = 32

data class ReceiptLine(val title: String, val addons: String, val quantity: Int, val eachPrice: Long, val lineTotal: Long)

data class Receipt(
    val businessName: String,
    val address: String,
    val phone: String,
    val queueNo: Int,
    val orderCode: String,
    val createdAt: Long,
    val cashierName: String,
    val lines: List<ReceiptLine>,
    val total: Long,
    val paymentMethod: String,
    val cashReceived: Long?,
    val changeGiven: Long?,
)

fun receiptText(r: Receipt, width: Int = RECEIPT_WIDTH): List<String> = buildList {
    fun center(text: String) = wrap(text, width).forEach { add(" ".repeat((width - it.length) / 2) + it) }
    fun pair(left: String, right: String) {
        if (left.length + right.length + 1 <= width) {
            add(left + " ".repeat(width - left.length - right.length) + right)
        } else {
            addAll(wrap(left, width))
            add(right.padStart(width))
        }
    }
    fun rule() = add("-".repeat(width))

    listOf(r.businessName, r.address, r.phone).filter { it.isNotBlank() }.forEach(::center)
    rule()
    center("ANTREAN")
    center("%03d".format(r.queueNo))
    rule()
    val time = Instant.ofEpochMilli(r.createdAt).atZone(WIB).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
    add("No.     ${r.orderCode}")
    add("Tanggal $time WIB")
    addAll(if (r.cashierName.length <= width - 8) listOf("Kasir   ${r.cashierName}") else wrap("Kasir ${r.cashierName}", width))
    rule()
    r.lines.forEach {
        addAll(wrap(it.title, width))
        if (it.addons.isNotBlank()) addAll(wrap(it.addons, width - 2).map { s -> "  $s" })
        pair("${it.quantity} x ${rupiah(it.eachPrice)}", rupiah(it.lineTotal))
    }
    rule()
    pair("TOTAL", rupiah(r.total))
    if (r.paymentMethod == "cash") {
        pair("Tunai", rupiah(r.cashReceived ?: r.total))
        pair("Kembali", rupiah(r.changeGiven ?: 0))
    } else {
        pair("QRIS", rupiah(r.total))
    }
    add("")
    center("Terima kasih")
}

/** Wraps at spaces; a word longer than the paper is cut. */
fun wrap(text: String, width: Int): List<String> {
    val out = mutableListOf<String>()
    var line = ""
    for (word in text.trim().split(Regex("\\s+")).flatMap { it.chunked(width) }) {
        line = when {
            line.isEmpty() -> word
            line.length + 1 + word.length <= width -> "$line $word"
            else -> { out += line; word }
        }
    }
    if (line.isNotEmpty()) out += line
    return out
}
