package com.kebabcart.pos.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kebabcart.pos.PosViewModel
import com.kebabcart.pos.core.DraftAddon
import com.kebabcart.pos.core.DraftLine
import com.kebabcart.pos.core.rupiah
import com.kebabcart.pos.core.total
import com.kebabcart.pos.data.Addon
import com.kebabcart.pos.data.MenuItem

@Composable
fun SellScreen(vm: PosViewModel) {
    val menu by vm.menu.collectAsStateWithLifecycle()
    var category by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var choosing by remember { mutableStateOf<MenuItem?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    val items = menu.items.filter { it.active && it.sizes.isNotEmpty() }
    val categories = items.sortedBy { it.categoryPosition }.map { it.category }.distinct()
    val shown = items.filter {
        (category == null || it.category == category) && it.name.contains(query.trim(), ignoreCase = true)
    }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(5f).fillMaxHeight().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice("Semua", category == null, { category = null })
                categories.forEach { c -> Choice(c, category == c, { category = c }) }
            }
            Field("Cari", query, { query = it }, Modifier.fillMaxWidth())
            if (items.isEmpty()) Text("Menu masih kosong. Tambahkan lewat Admin (PIN).", color = Muted)
            LazyVerticalGrid(
                GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(shown, key = { it.id }) { item ->
                    Surface(
                        onClick = {
                            // One size and no add-ons needs no dialog.
                            val hasAddons = menu.addons.any { it.active && it.id in item.addonIds }
                            if (item.sizes.size == 1 && !hasAddons) {
                                val size = item.sizes[0]
                                vm.add(DraftLine(item.name, item.category, size.name, size.price, emptyList(), 1))
                            } else {
                                choosing = item
                            }
                        },
                        enabled = !item.soldOut,
                        modifier = Modifier.height(130.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Line),
                        color = if (item.soldOut) Line else Color.White,
                    ) {
                        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Text(item.name, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                            val cheapest = item.sizes.minOf { it.price }
                            Text(
                                if (item.soldOut) "Habis" else (if (item.sizes.size > 1) "mulai " else "") + rupiah(cheapest),
                                fontSize = 16.sp,
                            )
                        }
                    }
                }
            }
        }

        Column(Modifier.weight(3f).fillMaxHeight().background(Color.White)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Pesanan · antrean %03d".format(vm.nextQueueNo), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                if (vm.cart.isNotEmpty()) OutlinedButton({ confirmClear = true }) { Text("Kosongkan") }
            }
            HorizontalDivider()
            LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                if (vm.cart.isEmpty()) item { Text("Ketuk produk untuk mulai pesanan.", Modifier.padding(top = 12.dp), color = Muted) }
                itemsIndexed(vm.cart) { i, line ->
                    Column(Modifier.padding(vertical = 8.dp)) {
                        Row {
                            Text(line.title, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(rupiah(line.lineTotal), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        }
                        Text(line.addonsText.ifBlank { "Tanpa tambahan" }, color = Muted)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton({ vm.change(i, -1) }) { Text("−", fontSize = 20.sp) }
                            Text("${line.quantity}", Modifier.padding(horizontal = 16.dp), fontSize = 18.sp)
                            OutlinedButton({ vm.change(i, 1) }) { Text("+", fontSize = 20.sp) }
                            Spacer(Modifier.weight(1f))
                            TextButton({ vm.change(i, -line.quantity) }) { Text("Hapus", color = Danger) }
                        }
                    }
                    HorizontalDivider()
                }
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Total", fontSize = 18.sp)
                    Spacer(Modifier.weight(1f))
                    Text(rupiah(vm.cart.total()), fontSize = 34.sp, fontWeight = FontWeight.Bold)
                }
                BigButton("Bayar", vm::checkout, Modifier.fillMaxWidth(), enabled = vm.cart.isNotEmpty())
            }
        }
    }

    choosing?.let { item ->
        AddonDialog(
            item, menu.addons.filter { it.active && it.id in item.addonIds },
            onDismiss = { choosing = null },
            onAdd = { vm.add(it); choosing = null },
        )
    }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        text = { Text("Kosongkan pesanan ini?", fontSize = 18.sp) },
        confirmButton = { TextButton({ vm.clearCart(); confirmClear = false }) { Text("Kosongkan") } },
        dismissButton = { TextButton({ confirmClear = false }) { Text("Batal") } },
    )
}

@Composable
private fun AddonDialog(item: MenuItem, addons: List<Addon>, onDismiss: () -> Unit, onAdd: (DraftLine) -> Unit) {
    var sizeIndex by remember { mutableStateOf(0) }
    val picked = remember { mutableStateMapOf<String, Int>() }
    val size = item.sizes.getOrElse(sizeIndex) { item.sizes[0] }
    val line = DraftLine(
        item.name, item.category, size.name, size.price,
        addons.mapNotNull { a -> picked[a.id]?.takeIf { it > 0 }?.let { DraftAddon(a.name, a.price, it) } },
        1,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item.sizes.size > 1) {
                    Text("Ukuran (pilih satu)", fontWeight = FontWeight.Bold)
                    item.sizes.forEachIndexed { i, s ->
                        Choice("${s.name} · ${rupiah(s.price)}", i == sizeIndex, { sizeIndex = i }, Modifier.fillMaxWidth())
                    }
                }
                if (addons.isNotEmpty()) Text("Tambahan (opsional)", fontWeight = FontWeight.Bold)
                addons.forEach { a ->
                    val n = picked[a.id] ?: 0
                    val label = a.name + if (a.price > 0) " +${rupiah(a.price)}" else " (gratis)"
                    if (a.maxQuantity == 1) {
                        Choice((if (n > 0) "✓ " else "") + label, n > 0, { picked[a.id] = 1 - n }, Modifier.fillMaxWidth())
                    } else Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f), fontSize = 17.sp)
                        OutlinedButton({ picked[a.id] = (n - 1).coerceAtLeast(0) }) { Text("−") }
                        Text("$n", Modifier.width(40.dp).padding(start = 14.dp))
                        OutlinedButton({ picked[a.id] = (n + 1).coerceAtMost(a.maxQuantity) }) { Text("+") }
                    }
                }
            }
        },
        confirmButton = { BigButton("Tambah · ${rupiah(line.lineTotal)}", { onAdd(line) }) },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}
