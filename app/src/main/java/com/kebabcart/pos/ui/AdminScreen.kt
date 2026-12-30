package com.kebabcart.pos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import com.kebabcart.pos.core.parsePrice
import com.kebabcart.pos.core.rupiah
import com.kebabcart.pos.data.Addon
import com.kebabcart.pos.data.MenuItem
import com.kebabcart.pos.data.Size

private val NEW_ITEM = MenuItem("", "", "", 0, emptyList(), emptySet(), active = true, soldOut = false)

@Composable
fun AdminScreen(vm: PosViewModel) {
    val menu by vm.menu.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(NEW_ITEM) }
    var form by remember { mutableStateOf(0) } // changes to reset the editor
    var addon by remember { mutableStateOf<Addon?>(null) }
    var cashier by remember { mutableStateOf(settings?.get("cashierName").orEmpty()) }

    fun edit(item: MenuItem) { editing = item; form++ }

    Row(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxHeight().padding(16.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(vm::backToSell) { Text("Kembali ke kasir") }
                    BigButton("Produk baru", { edit(NEW_ITEM) })
                }
            }
            items(menu.items, key = { it.id }) { item ->
                Row(Modifier.fillMaxWidth().clickable { edit(item) }.padding(vertical = 14.dp)) {
                    Text(item.name, Modifier.weight(2f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(item.category, Modifier.weight(1f))
                    Text(if (!item.active) "Nonaktif" else if (item.soldOut) "Habis" else "Dijual")
                }
                HorizontalDivider()
            }
            item {
                Row(Modifier.padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Daftar tambahan", Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    OutlinedButton({ addon = Addon("", "", 0, 1, true) }) { Text("Tambahan baru") }
                }
            }
            items(menu.addons, key = { "addon-" + it.id }) { a ->
                Row(Modifier.fillMaxWidth().clickable { addon = a }.padding(vertical = 14.dp)) {
                    Text(a.name, Modifier.weight(1f))
                    Text(rupiah(a.price) + if (a.active) "" else " · nonaktif")
                }
                HorizontalDivider()
            }
            item {
                Row(Modifier.padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Field("Nama kasir", cashier, { cashier = it }, Modifier.weight(1f))
                    TextButton({ vm.setCashierName(cashier) }, enabled = cashier.isNotBlank()) { Text("Simpan") }
                }
            }
        }
        Column(Modifier.width(440.dp).fillMaxHeight().background(Color.White).verticalScroll(rememberScrollState()).padding(16.dp)) {
            key(form) {
                ItemEditor(editing, menu.addons.filter { it.active }) { vm.saveItem(it); edit(NEW_ITEM) }
            }
        }
    }
    addon?.let { AddonEditor(it, onDismiss = { addon = null }) { saved -> vm.saveAddon(saved); addon = null } }
}

@Composable
private fun ItemEditor(item: MenuItem, addons: List<Addon>, onSave: (MenuItem) -> Unit) {
    var name by remember { mutableStateOf(item.name) }
    var category by remember { mutableStateOf(item.category) }
    var sizes by remember {
        mutableStateOf(item.sizes.map { Triple(it.id, it.name, it.price.toString()) }.ifEmpty { listOf(Triple(null as String?, "", "")) })
    }
    var chosen by remember { mutableStateOf(item.addonIds) }

    val parsed = sizes.map { (id, sizeName, price) -> parsePrice(price)?.let { Size(id, sizeName, it) } }
    val ready = name.isNotBlank() && category.isNotBlank() && parsed.all { it != null } &&
        (sizes.size == 1 || sizes.all { it.second.isNotBlank() })
    fun current(active: Boolean = item.active, soldOut: Boolean = item.soldOut) = item.copy(
        name = name, category = category, sizes = parsed.filterNotNull(), addonIds = chosen,
        active = active, soldOut = soldOut,
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(if (item.id.isEmpty()) "Produk baru" else "Ubah: ${item.name}", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Field("Nama", name, { name = it }, Modifier.fillMaxWidth())
        Field("Kategori (mis. Kebab, Promo)", category, { category = it }, Modifier.fillMaxWidth())
        Text("Ukuran dan harga. Satu ukuran saja: nama boleh kosong.")
        sizes.forEachIndexed { i, size ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Field("Ukuran", size.second, { v -> sizes = sizes.mapIndexed { j, s -> if (j == i) s.copy(second = v) else s } }, Modifier.weight(1f))
                Field("Harga", size.third, { v -> sizes = sizes.mapIndexed { j, s -> if (j == i) s.copy(third = v) else s } }, Modifier.weight(1f), number = true)
                if (sizes.size > 1) TextButton({ sizes = sizes.filterIndexed { j, _ -> j != i } }) { Text("×", fontSize = 22.sp) }
            }
        }
        OutlinedButton({ sizes = sizes + Triple(null, "", "") }, Modifier.fillMaxWidth()) { Text("Tambah ukuran") }
        if (addons.isNotEmpty()) Text("Tambahan yang ditawarkan", fontWeight = FontWeight.Bold)
        addons.forEach { a ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(a.id in chosen, { on -> chosen = if (on) chosen + a.id else chosen - a.id })
                Text(a.name)
            }
        }
        BigButton("Simpan", { onSave(current()) }, Modifier.fillMaxWidth(), color = Go, enabled = ready)
        if (item.id.isNotEmpty()) {
            OutlinedButton({ onSave(current(soldOut = !item.soldOut)) }, Modifier.fillMaxWidth(), enabled = ready) {
                Text(if (item.soldOut) "Jual lagi" else "Tandai habis sementara")
            }
            TextButton({ onSave(current(active = !item.active)) }, enabled = ready) {
                Text(if (item.active) "Nonaktifkan" else "Aktifkan lagi", color = Danger)
            }
        }
    }
}

@Composable
private fun AddonEditor(addon: Addon, onDismiss: () -> Unit, onSave: (Addon) -> Unit) {
    var name by remember { mutableStateOf(addon.name) }
    var price by remember { mutableStateOf(addon.price.toString()) }
    var max by remember { mutableStateOf(addon.maxQuantity.toString()) }
    var active by remember { mutableStateOf(addon.active) }
    val p = parsePrice(price)
    val m = max.toIntOrNull()?.takeIf { it in 1..20 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambahan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Nama", name, { name = it })
                Field("Harga (0 = gratis)", price, { price = it }, number = true)
                Field("Maksimal per item", max, { max = it }, number = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(active, { active = it })
                    Text("Aktif")
                }
            }
        },
        confirmButton = {
            TextButton(
                { onSave(Addon(addon.id, name, p!!, m!!, active)) },
                enabled = name.isNotBlank() && p != null && m != null,
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}
