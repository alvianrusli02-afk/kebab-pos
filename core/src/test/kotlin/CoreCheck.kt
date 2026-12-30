import com.kebabcart.pos.core.*

private var count = 0
private fun same(expected: Any?, actual: Any?, what: String) {
    count++
    check(expected == actual) { "$what: expected <$expected> but got <$actual>" }
}

fun main() {
    val kebab = DraftLine("Kebab", "Kebab", "Besar", 28_000, listOf(DraftAddon("Ekstra daging", 8_000, 2)), 1)
    same(44_000L, kebab.lineTotal, "add-ons counted per piece")
    same("Ekstra daging x2", kebab.addonsText, "add-on text")
    var cart = emptyList<DraftLine>().addLine(kebab).addLine(kebab)
    same(1, cart.size, "identical items merge")
    same(88_000L, cart.total(), "total")
    cart = cart.addLine(kebab.copy(addons = emptyList()))
    same(2, cart.size, "different add-ons stay apart")
    cart = cart.changeQuantity(1, -1)
    same(1, cart.size, "zero quantity removes the line")
    same(99, cart.changeQuantity(0, 500)[0].quantity, "quantity cap")

    same("Rp 0", rupiah(0), "zero")
    same("Rp 1.250.000", rupiah(1_250_000), "thousands")
    same(25_000L, typeAmount(25, "000"), "keypad 000")
    same(MAX_MONEY, typeAmount(99_999_999, "9"), "keypad cap")
    same(2L, eraseDigit(25), "erase")
    same(18_000L, parsePrice("18.000"), "price with dot")
    same(null, parsePrice("abc"), "no digits")
    same(listOf(44_000L, 50_000L, 100_000L), quickCash(44_000), "quick cash")
    same(listOf(100_000L), quickCash(100_000), "quick cash, round total")

    val lateUtc = 1798567200000L // 2026-12-29 18:00 UTC is 01:00 next day in WIB
    same("2026-12-30", businessDate(lateUtc), "WIB date")
    same("A-261230-007", orderCode("A", lateUtc, 7), "order code")

    val salt = Pin.newSalt()
    same(Pin.hash("1234", salt), Pin.hash("1234", salt), "PIN repeatable")
    check(Pin.hash("1234", salt) != Pin.hash("1235", salt))
    check(Pin.hash("1234", salt) != Pin.hash("1234", Pin.newSalt()))
    same(false, Pin.valid("12a4"), "PIN digits only")
    same(false, Pin.valid("123"), "PIN too short")

    val receipt = receiptText(Receipt(
        "Kebab Contoh dengan nama usaha yang panjang sekali", "Jl. Contoh 1", "", 12, "A-261230-012", lateUtc, "Sari",
        listOf(ReceiptLine("Burger Sapi Spesial Ukuran Jumbo (Besar)", "Ekstra keju, Ekstra daging x3, Tanpa sayur", 99, 99_999_999, 9_899_999_901)),
        9_899_999_901, "cash", 9_900_000_000, 99))
    same(emptyList<String>(), receipt.filter { it.length > RECEIPT_WIDTH }, "nothing wider than the paper")
    check(receipt.any { it.startsWith("TOTAL") && it.endsWith("Rp 9.899.999.901") })
    check(receipt.any { it.trim() == "012" })
    println(receipt.joinToString("\n"))
    println("\n$count checks and receipt assertions passed")
}
