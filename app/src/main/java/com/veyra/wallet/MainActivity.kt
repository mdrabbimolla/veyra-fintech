package com.veyra.wallet

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF10231F)
private val Teal = Color(0xFF16B8A6)
private val Pale = Color(0xFFF3F7F5)
private val Muted = Color(0xFF71817C)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { VeyraApp() }
    }
}

data class Tx(val title: String, val subtitle: String, val amount: String, val incoming: Boolean)

@Composable
fun VeyraApp() {
    var tab by remember { mutableStateOf(0) }
    var showSend by remember { mutableStateOf(false) }
    var showNotice by remember { mutableStateOf(false) }
    val transactions = remember {
        listOf(
            Tx("Demo received", "Sample transaction · Today", "+ ৳ 2,500", true),
            Tx("Demo payment", "Sample transaction · Yesterday", "− ৳ 850", false),
            Tx("Demo transfer", "Sample transaction · 27 Dec", "− ৳ 1,200", false)
        )
    }
    MaterialTheme(colorScheme = lightColorScheme(primary = Teal, background = Pale, surface = Color.White)) {
        Scaffold(
            containerColor = Pale,
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Home") })
                    NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(Icons.Default.ReceiptLong, null) }, label = { Text("Activity") })
                    NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = { Icon(Icons.Default.Person, null) }, label = { Text("Profile") })
                }
            }
        ) { padding ->
            when (tab) {
                0 -> HomeScreen(Modifier.padding(padding), transactions, onSend = { showSend = true }, onNotice = { showNotice = true })
                1 -> ActivityScreen(Modifier.padding(padding), transactions)
                else -> ProfileScreen(Modifier.padding(padding), onNotice = { showNotice = true })
            }
        }
        if (showSend) SendDemoDialog(onDismiss = { showSend = false })
        if (showNotice) AlertDialog(
            onDismissRequest = { showNotice = false },
            confirmButton = { TextButton(onClick = { showNotice = false }) { Text("ঠিক আছে") } },
            title = { Text("পরীক্ষামূলক সংস্করণ") },
            text = { Text("এটি এখন শুধু UI ও demo data। কোনো বাস্তব টাকা পাঠানো বা গ্রহণ করা হয় না।") }
        )
    }
}

@Composable
fun HomeScreen(modifier: Modifier, transactions: List<Tx>, onSend: () -> Unit, onNotice: () -> Unit) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("Good afternoon", color = Muted, fontSize = 13.sp)
                    Text("Welcome to VEYRA", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Box(Modifier.size(44.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.NotificationsNone, null, tint = Ink)
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().background(Ink, RoundedCornerShape(24.dp)).padding(22.dp)) {
                Text("AVAILABLE BALANCE", color = Color(0xFFB8CBC5), fontSize = 11.sp, letterSpacing = 1.4.sp)
                Spacer(Modifier.height(8.dp))
                Text("৳ 24,850.00", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("DEMO BALANCE", color = Color(0xFF7EE0D3), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text("VEYRA WALLET", color = Color.White.copy(alpha = .75f), fontSize = 10.sp)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                ActionTile("Send Money", Icons.Default.Send, Modifier.weight(1f), onSend)
                ActionTile("Add Money", Icons.Default.AddCircleOutline, Modifier.weight(1f), onNotice)
                ActionTile("Pay", Icons.Default.QrCodeScanner, Modifier.weight(1f), onNotice)
                ActionTile("More", Icons.Default.GridView, Modifier.weight(1f), onNotice)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Recent activity", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("See all", color = Teal, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { })
            }
        }
        items(transactions.take(3)) { TransactionRow(it) }
        item {
            Text("Demo environment only. Real-money services require an approved regulated partner and all applicable permissions.",
                color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
fun ActionTile(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.background(Color.White, RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = Teal, modifier = Modifier.size(23.dp))
        Spacer(Modifier.height(7.dp))
        Text(label, color = Ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun TransactionRow(tx: Tx) {
    Row(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(15.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).background(Pale, CircleShape), contentAlignment = Alignment.Center) {
            Icon(if (tx.incoming) Icons.Default.SouthWest else Icons.Default.NorthEast, null, tint = Teal)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(tx.title, color = Ink, fontWeight = FontWeight.SemiBold)
            Text(tx.subtitle, color = Muted, fontSize = 11.sp)
        }
        Text(tx.amount, color = if (tx.incoming) Teal else Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
fun ActivityScreen(modifier: Modifier, transactions: List<Tx>) {
    Column(modifier.fillMaxSize().padding(20.dp)) {
        Text("Activity", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Your demo transaction history", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) { items(transactions) { TransactionRow(it) } }
    }
}

@Composable
fun ProfileScreen(modifier: Modifier, onNotice: () -> Unit) {
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Profile", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Demo customer account", color = Muted)
        listOf("Personal information", "Security & PIN", "Help & support", "About VEYRA").forEach {
            Row(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(14.dp)).clickable(onClick = onNotice).padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(it, modifier = Modifier.weight(1f), color = Ink, fontWeight = FontWeight.Medium)
                Icon(Icons.Default.ChevronRight, null, tint = Muted)
            }
        }
    }
}

@Composable
fun SendDemoDialog(onDismiss: () -> Unit) {
    var phone by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var done by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (done) "Demo request created" else "Send Money · Demo") },
        text = {
            if (done) Text("এটি একটি পরীক্ষামূলক অনুরোধ। কোনো টাকা স্থানান্তর হয়নি।")
            else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("প্রাপকের নম্বর ও পরিমাণ লিখে demo flow পরীক্ষা করুন।", color = Muted, fontSize = 12.sp)
                OutlinedTextField(phone, { phone = it }, label = { Text("Mobile number") }, singleLine = true)
                OutlinedTextField(amount, { amount = it }, label = { Text("Amount (BDT)") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = { if (done) onDismiss() else if (phone.length >= 10 && amount.toDoubleOrNull() != null && amount.toDouble() > 0) done = true }) {
                Text(if (done) "Close" else "Continue")
            }
        },
        dismissButton = { if (!done) TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
