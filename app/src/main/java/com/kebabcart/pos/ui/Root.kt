package com.kebabcart.pos.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.kebabcart.pos.Screen
import com.kebabcart.pos.core.Pin

@Composable
fun PosRoot(vm: PosViewModel) = MaterialTheme(
    colorScheme = lightColorScheme(primary = Accent, background = Paper, surface = Color.White, onSurface = Ink),
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val unsynced by vm.unsynced.collectAsStateWithLifecycle()
    var askPin by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Paper).safeDrawingPadding()) {
        val s = settings ?: return@Column
        if ("deviceCode" !in s) {
            SetupScreen(vm)
            return@Column
        }
        Row(
            Modifier.fillMaxWidth().background(Ink).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(s["businessName"].orEmpty(), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Kasir: ${s["cashierName"].orEmpty()}", color = Color.White)
            Spacer(Modifier.weight(1f))
            if (unsynced > 0) Text("$unsynced penjualan belum dikirim ke cloud", color = Color(0xFFFFD666))
            if (vm.screen == Screen.SELL) TextButton({ askPin = true }) { Text("Admin (PIN)", color = Color.White) }
        }
        when (vm.screen) {
            Screen.SELL -> SellScreen(vm)
            Screen.CHECKOUT -> CheckoutScreen(vm)
            Screen.DONE -> DoneScreen(vm)
            Screen.ADMIN -> AdminScreen(vm)
        }
    }

    BackHandler(vm.screen != Screen.SELL) { vm.backToSell() }

    if (askPin) PinDialog(vm, onDismiss = { askPin = false }, onOk = { askPin = false; vm.openAdmin() })

    vm.message?.let { text ->
        AlertDialog(
            onDismissRequest = { vm.message = null },
            confirmButton = { TextButton({ vm.message = null }) { Text("OK") } },
            text = { Text(text, fontSize = 18.sp) },
        )
    }
}

@Composable
private fun PinDialog(vm: PosViewModel, onDismiss: () -> Unit, onOk: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("PIN admin") },
        text = {
            Column {
                Field("PIN", pin, { pin = it.take(8) }, secret = true)
                Text(error, color = Danger)
            }
        },
        confirmButton = {
            TextButton({ vm.checkPin(pin) { if (it == null) onOk() else { error = it; pin = "" } } }) { Text("Masuk") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}

@Composable
private fun SetupScreen(vm: PosViewModel) {
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var device by remember { mutableStateOf("A") }
    var cashier by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    val ready = name.isNotBlank() && cashier.isNotBlank() && device.length == 1 && Pin.valid(pin) && pin == pin2

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Pengaturan awal", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Field("Nama usaha (di struk)", name, { name = it }, Modifier.width(480.dp))
        Field("Alamat (boleh kosong)", address, { address = it }, Modifier.width(480.dp))
        Field("No. telepon (boleh kosong)", phone, { phone = it }, Modifier.width(480.dp))
        Field("Huruf perangkat (A, B, ...)", device, { device = it.filter(Char::isLetter).take(1).uppercase() }, Modifier.width(480.dp))
        Text("Setelah instal ulang atau ganti tablet, pakai huruf baru.", color = Muted)
        Field("Nama kasir", cashier, { cashier = it }, Modifier.width(480.dp))
        Field("PIN admin (4-8 angka)", pin, { pin = it.take(8) }, Modifier.width(480.dp), secret = true)
        Field("Ulangi PIN", pin2, { pin2 = it.take(8) }, Modifier.width(480.dp), secret = true)
        BigButton("Mulai", { vm.setUp(name, address, phone, device, cashier, pin) }, Modifier.width(480.dp), enabled = ready)
    }
}
