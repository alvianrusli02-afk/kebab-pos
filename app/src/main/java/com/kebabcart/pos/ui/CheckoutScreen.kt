package com.kebabcart.pos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kebabcart.pos.PosViewModel
import com.kebabcart.pos.core.eraseDigit
import com.kebabcart.pos.core.quickCash
import com.kebabcart.pos.core.receiptText
import com.kebabcart.pos.core.rupiah
import com.kebabcart.pos.core.total
import com.kebabcart.pos.core.typeAmount

@Composable
fun CheckoutScreen(vm: PosViewModel) {
    val total = vm.cart.total()
    val cash = vm.method == "cash"
    val change = vm.cashReceived - total
    val ok = !cash || change >= 0

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(2f).fillMaxHeight().background(Color.White).padding(16.dp)) {
            Text("Pesanan · antrean %03d".format(vm.nextQueueNo), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            LazyColumn(Modifier.weight(1f)) {
                items(vm.cart) { line ->
                    Column(Modifier.padding(vertical = 8.dp)) {
                        Row {
                            Text("${line.quantity} × ${line.title}", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                            Text(rupiah(line.lineTotal), fontWeight = FontWeight.Bold)
                        }
                        if (line.addonsText.isNotBlank()) Text(line.addonsText, color = Muted)
                    }
                    HorizontalDivider()
                }
            }
            Text("Total ${rupiah(total)}", fontSize = 32.sp, fontWeight = FontWeight.Bold)
            OutlinedButton(vm::backToSell, Modifier.fillMaxWidth().height(56.dp)) { Text("Kembali ke pesanan") }
        }

        Column(Modifier.weight(3f).fillMaxHeight().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice("Tunai", cash, { vm.method = "cash" }, Modifier.weight(1f).height(56.dp))
                Choice("QRIS", !cash, { vm.method = "qris" }, Modifier.weight(1f).height(56.dp))
            }
            Column(Modifier.weight(1f)) {
                if (cash) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(
                        Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Uang diterima")
                        Text(rupiah(vm.cashReceived), fontSize = 32.sp, fontWeight = FontWeight.Bold)
                        Text(if (change < 0) "Masih kurang" else "Kembalian")
                        Text(
                            rupiah(kotlin.math.abs(change)), fontSize = 32.sp, fontWeight = FontWeight.Bold,
                            color = if (change < 0) Danger else Go,
                        )
                        quickCash(total).forEachIndexed { i, amount ->
                            OutlinedButton({ vm.cashReceived = amount }, Modifier.fillMaxWidth().height(48.dp)) {
                                Text(if (i == 0) "Uang pas" else rupiah(amount), fontSize = 17.sp)
                            }
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("000", "0", "⌫")).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { key ->
                                    OutlinedButton(
                                        { vm.cashReceived = if (key == "⌫") eraseDigit(vm.cashReceived) else typeAmount(vm.cashReceived, key) },
                                        Modifier.weight(1f).height(72.dp),
                                    ) { Text(key, fontSize = 22.sp) }
                                }
                            }
                        }
                    }
                } else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Minta pelanggan memindai stiker QRIS", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("Jumlah bayar: ${rupiah(total)}", fontSize = 20.sp)
                    Text("Pastikan uang sudah masuk di aplikasi merchant. Tangkapan layar di HP pelanggan bukan bukti.", fontSize = 18.sp)
                }
            }
            BigButton(
                when {
                    vm.saving -> "Menyimpan..."
                    !cash -> "Pembayaran QRIS sudah masuk"
                    ok -> "Konfirmasi pembayaran tunai"
                    else -> "Uang belum cukup"
                },
                vm::confirmPayment, Modifier.fillMaxWidth(), color = Go, enabled = ok && !vm.saving,
            )
        }
    }
}

@Composable
fun DoneScreen(vm: PosViewModel) {
    val receipt = vm.receipt ?: return
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(3f).fillMaxHeight().padding(32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Penjualan tersimpan", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Go)
            Text("Nomor antrean")
            Text("%03d".format(receipt.queueNo), fontSize = 96.sp, fontWeight = FontWeight.Bold)
            val change = receipt.changeGiven
            Text(
                rupiah(receipt.total) + if (change != null) " tunai · kembalian ${rupiah(change)}" else " dibayar via QRIS",
                fontSize = 22.sp,
            )
            Text("Cetak struk belum tersedia (tahap 5).", color = Muted)
            Spacer(Modifier.weight(1f))
            BigButton("Pesanan baru", vm::backToSell, Modifier.fillMaxWidth())
        }
        Column(
            Modifier.weight(2f).fillMaxHeight().background(Line).verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText(
                receiptText(receipt).joinToString("\n"),
                Modifier.background(Color.White).padding(14.dp),
                style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = Ink),
                softWrap = false,
            )
        }
    }
}
