package am.finance.tracker

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

private val Navy = Color(0xFF173B63)
private val Green = Color(0xFF16865B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FinanceApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceApp() {
    var selected by remember { mutableIntStateOf(0) }
    val tabs = listOf("Գլխավոր", "Գործարքներ", "Պլանավորում", "Ծանուցումներ")
    val icons = listOf(Icons.Default.Home, Icons.Default.ReceiptLong, Icons.Default.CalendarMonth, Icons.Default.Notifications)
    MaterialTheme(colorScheme = lightColorScheme(primary = Navy, secondary = Green)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Իմ Ֆինանսները", fontWeight = FontWeight.Bold) },
                    actions = {
                        IconButton(onClick = { selected = 4 }) {
                            Icon(Icons.Default.Settings, contentDescription = "Կարգավորումներ")
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar {
                    tabs.forEachIndexed { index, label ->
                        NavigationBarItem(
                            selected = selected == index,
                            onClick = { selected = index },
                            icon = { Icon(icons[index], contentDescription = label) },
                            label = { Text(label, fontSize = 10.sp) }
                        )
                    }
                }
            }
        ) { padding ->
            when (selected) {
                0 -> HomeScreen(Modifier.padding(padding))
                1 -> TransactionsScreen(Modifier.padding(padding))
                2 -> PlanningScreen(Modifier.padding(padding))
                3 -> NotificationsScreen(Modifier.padding(padding))
                else -> SettingsScreen(Modifier.padding(padding))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(modifier: Modifier = Modifier) {
    LazyColumn(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Navy), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(20.dp)) {
                    Text("Ընդհանուր մնացորդ", color = Color.White.copy(alpha = .8f))
                    Text("— ֏", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                    Text("Կմեկնարկի գործարքների գրանցումից հետո", color = Color.White.copy(alpha = .8f))
                }
            }
        }
        item { SectionCard("Ամսվա ամփոփում", "Եկամուտներ և ծախսեր կցուցադրվեն գործարքների կուտակումից հետո", Icons.Default.ShowChart) }
        item { SectionCard("Չդասակարգված գործարքներ", "Դեռևս չկան գրանցված գործարքներ", Icons.Default.HelpOutline) }
        item { SectionCard("Ամսական պարտավորություններ", "Ավելացրու վարկեր և պարբերական վճարումներ", Icons.Default.EventNote) }
        item { SectionCard("Խնայողություններ", "Ստեղծիր խնայողության նպատակ", Icons.Default.Savings) }
    }
}

@Composable
private fun TransactionsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Բոլորը") }
    var transactions by remember { mutableStateOf(TransactionStore.all(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) transactions = TransactionStore.all(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val shown = transactions.filter { t ->
        val matchesFilter = when (filter) {
            "Մուտքեր" -> t.direction == "Մուտք"
            "Ելքեր" -> t.direction == "Ելք"
            "Չդասակարգված" -> t.direction == "Չճանաչված"
            else -> true
        }
        matchesFilter && (query.isBlank() || listOf(t.merchant, t.id, t.amount?.toString().orEmpty()).any { it.contains(query, true) })
    }
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Որոնել գործարք") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Բոլորը", "Մուտքեր", "Ելքեր", "Չդասակարգված").forEach {
                FilterChip(selected = filter == it, onClick = { filter = it }, label = { Text(it) })
            }
        }
        Text("Գործարքներ՝ ${shown.size}", fontWeight = FontWeight.SemiBold)
        if (shown.isEmpty()) {
            Text("Դեռ գործարք չի ճանաչվել։ Միացրու ծանուցումների հասանելիությունը և ստացիր AMIO-ի գործարքի ծանուցում։", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shown, key = { it.id }) { t ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(t.merchant.ifBlank { "AMIO գործարք" }, fontWeight = FontWeight.SemiBold)
                                Text(if (t.direction == "Ելք") "−" else if (t.direction == "Մուտք") "+" else "", color = if (t.direction == "Ելք") Color(0xFFB3261E) else Green)
                            }
                            Text((t.amount?.let { "${String.format(Locale.US, "%.2f", it)} ֏" } ?: "Գումարը չի ճանաչվել") + " · ${t.direction}", fontWeight = FontWeight.Bold)
                            Text(t.dateTime, style = MaterialTheme.typography.bodySmall)
                            if (t.card.isNotBlank()) Text("Քարտ՝ ${t.card}", style = MaterialTheme.typography.bodySmall)
                            if (t.balance.isNotBlank()) Text("Մնացորդ՝ ${t.balance} ֏", style = MaterialTheme.typography.bodySmall)
                            Text("ID՝ ${t.id}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanningScreen(modifier: Modifier = Modifier) {
    LazyColumn(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { SectionCard("Ամսական պարտավորություններ", "Վարկեր, վարձավճար, կոմունալներ և վճարման հիշեցումներ", Icons.Default.CalendarMonth) }
        item { SectionCard("Խնայողություններ", "Նպատակային գումար, վերջնաժամկետ և կուտակման պատմություն", Icons.Default.Savings) }
        item { SectionCard("Ֆինանսական խորհրդատու", "Հավասարակշռված ռազմավարություն · Միջին ռիսկ · 6 ամսվա պահուստ", Icons.Default.Psychology) }
        item { SectionCard("Ամսական հաշվետվություն", "Եկամուտների, ծախսերի և կանխատեսումների համեմատություն", Icons.Default.Assessment) }
    }
}

@Composable
private fun NotificationsScreen(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Ծանուցումների պատմություն", style = MaterialTheme.typography.titleLarge)
        Text("Այստեղ կպահպանվեն ընտրված հավելվածներից ստացված ճանաչված և չճանաչված ծանուցումները։")
        NotificationAccessButton()
        SectionCard("AMIO Bank", "Առաջին աջակցվող բանկային ծանուցումների ձևաչափը", Icons.Default.AccountBalance)
    }
}

@Composable
private fun SettingsScreen(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Կարգավորումներ", style = MaterialTheme.typography.titleLarge)
        NotificationAccessButton()
        SectionCard("Տվյալների կառավարում", "Տեղային տվյալների և պահուստավորման կառավարում", Icons.Default.Storage)
        SectionCard("Գաղտնիություն և անվտանգություն", "PIN, կենսաչափական կողպում և գաղտնագրված պահուստավորում", Icons.Default.Lock)
        Text("Այս նախնական տարբերակում ամպային պահուստավորումը և հավելվածի կողպումը դեռ պետք է իրականացվեն։", color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun NotificationAccessButton() {
    val context = LocalContext.current
    Button(onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) {
        Icon(Icons.Default.NotificationsActive, null)
        Spacer(Modifier.width(8.dp))
        Text("Միացնել ծանուցումների հասանելիությունը")
    }
}

@Composable
private fun SectionCard(title: String, description: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Green, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
        }
    }
}
