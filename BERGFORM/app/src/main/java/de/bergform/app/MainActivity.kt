package de.bergform.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalContext
import androidx.room.Room
import de.bergform.app.data.*
import de.bergform.app.importer.TrackImporter
import de.bergform.app.training.TrainingPlan
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState)
        val db = Room.databaseBuilder(applicationContext, BergformDatabase::class.java, "bergform.db").build()
        setContent { BergformApp(db) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun BergformApp(db: BergformDatabase) {
    val context = LocalContext.current
    var dark by remember { mutableStateOf(false) }; var tab by remember { mutableStateOf(0) }
    var rides by remember { mutableStateOf(emptyList<RideEntity>()) }; var attempts by remember { mutableStateOf(emptyList<ClimbAttemptEntity>()) }
    val scope = rememberCoroutineScope(); var message by remember { mutableStateOf<String?>(null) }
    fun refresh() { scope.launch { rides = db.rides().all(); attempts = db.attempts().all() } }
    LaunchedEffect(Unit) { refresh() }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) scope.launch { runCatching { TrackImporter.read(context.contentResolver, uri) }.onSuccess { db.rides().insert(it); refresh(); message = "GPX importiert" }.onFailure { message = it.message ?: "Import fehlgeschlagen" } } }
    MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = androidx.compose.ui.graphics.Color(0xFFB4F36A)) else lightColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF426B23))) {
        Scaffold(topBar = { TopAppBar(title = { Text("BERGFORM", fontWeight = FontWeight.Black) }, actions = { IconButton(onClick = { dark = !dark }) { Icon(if (dark) Icons.Default.LightMode else Icons.Default.DarkMode, "Design wechseln") } }) },
            bottomBar = { NavigationBar { listOf("Übersicht","Training","Fahrten","Anstiege").forEachIndexed { i,s -> NavigationBarItem(selected = tab==i,onClick={tab=i},icon={Icon(listOf(Icons.Default.Home,Icons.Default.FitnessCenter,Icons.Default.DirectionsBike,Icons.Default.Terrain)[i],null)},label={Text(s)}) } } }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal=16.dp)) {
                when(tab) {
                    0 -> HomeScreen(rides, attempts)
                    1 -> TrainingScreen()
                    2 -> RidesScreen(rides, onImport = { importer.launch(arrayOf("application/gpx+xml","application/xml","text/xml","*/*")) }, onDelete = { scope.launch { db.rides().delete(it); refresh() } }, onAssist = { r,b -> scope.launch { db.rides().setMotorAssisted(r.id,b); refresh() } })
                    3 -> AttemptsScreen(attempts, onAdd = { seconds -> scope.launch { db.attempts().insert(ClimbAttemptEntity(attemptedAt=System.currentTimeMillis(),durationSeconds=seconds)); refresh() } }, onDelete = { scope.launch { db.attempts().delete(it); refresh() } })
                }
            }
        }
        message?.let { msg -> AlertDialog(onDismissRequest={message=null},confirmButton={TextButton(onClick={message=null}){Text("OK")}},text={Text(msg)}) }
    }
}

@Composable private fun HomeScreen(rides: List<RideEntity>, attempts: List<ClimbAttemptEntity>) {
    Spacer(Modifier.height(18.dp)); Text("DEIN BERG. DEIN FORTSCHRITT.", style=MaterialTheme.typography.labelLarge, color=MaterialTheme.colorScheme.primary)
    Text("Bereit für den Anstieg?", style=MaterialTheme.typography.headlineMedium, fontWeight=FontWeight.Bold)
    Spacer(Modifier.height(16.dp)); Card(shape=RoundedCornerShape(24.dp), colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer), modifier=Modifier.fillMaxWidth()) { Column(Modifier.padding(20.dp)) {
        Text("ZIELANSTIEG", style=MaterialTheme.typography.labelLarge); Text("1,9 km", style=MaterialTheme.typography.displayMedium, fontWeight=FontWeight.Black); Text("168 Höhenmeter · ohne Pause")
        Spacer(Modifier.height(12.dp)); LinearProgressIndicator(progress={0f}, modifier=Modifier.fillMaxWidth()); Text("Deine persönliche Bestzeit wird hier angezeigt, sobald du einen Versuch gespeichert hast.", style=MaterialTheme.typography.bodySmall)
    } }
    Spacer(Modifier.height(16.dp)); Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) { StatCard("Fahrten",rides.size.toString(),Modifier.weight(1f)); StatCard("Anstiege",attempts.size.toString(),Modifier.weight(1f)) }
    Spacer(Modifier.height(16.dp)); Text("Zuletzt gefahren", style=MaterialTheme.typography.titleLarge, fontWeight=FontWeight.Bold)
    if (rides.isEmpty()) Text("Importiere deine erste GPX-Datei unter Fahrten.", modifier=Modifier.padding(vertical=12.dp), color=MaterialTheme.colorScheme.onSurfaceVariant)
    rides.take(3).forEach { RideRow(it) }
}
@Composable private fun StatCard(label:String,value:String,modifier:Modifier=Modifier) { Card(modifier) { Column(Modifier.padding(16.dp)) { Text(label,style=MaterialTheme.typography.labelMedium); Text(value,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold) } } }
@Composable private fun TrainingScreen() { LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(vertical=14.dp)) { item { Text("8-WOCHEN-PLAN",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold); Text("Ergometer und Mountainbike – Belastung schrittweise steigern.") }; items(TrainingPlan.all()) { w -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) { Text("Woche ${w.week} · ${w.day}",color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelLarge); Text(w.title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold); Text(w.description); Text("${w.minutes} Minuten",style=MaterialTheme.typography.labelMedium) } } } } }
@Composable private fun RidesScreen(rides:List<RideEntity>,onImport:()->Unit,onDelete:(RideEntity)->Unit,onAssist:(RideEntity,Boolean)->Unit) { Column(Modifier.fillMaxSize()) { Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) { Text("Deine Fahrten",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold); Button(onClick=onImport){Icon(Icons.Default.FileUpload,null); Text(" Import") } }; Text("GPX-Dateien importieren. FIT-Import und Health-Connect-Synchronisierung werden in der nächsten Ausbaustufe ergänzt.",style=MaterialTheme.typography.bodySmall); LazyColumn { items(rides,key={it.id}) { r -> Card(Modifier.fillMaxWidth().padding(vertical=5.dp)) { Column(Modifier.padding(14.dp)) { RideRow(r); Row(verticalAlignment=Alignment.CenterVertically) { Checkbox(r.motorAssisted,{onAssist(r,it)}); Text("Motorunterstützt"); Spacer(Modifier.weight(1f)); TextButton(onClick={onDelete(r)}){Text("Löschen")} } } } } } } }
@Composable private fun RideRow(r:RideEntity) { Column(Modifier.fillMaxWidth().padding(vertical=5.dp)) { Text(r.title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold); Text("${"%.1f".format(r.distanceMeters/1000)} km · ${r.elevationGainMeters.toInt()} hm · ${"%.1f".format(r.avgSpeedKmh)} km/h",style=MaterialTheme.typography.bodyMedium); Text(SimpleDateFormat("dd.MM.yyyy · HH:mm",Locale.GERMANY).format(Date(r.startedAt)),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant) } }
@Composable private fun AttemptsScreen(items:List<ClimbAttemptEntity>,onAdd:(Long)->Unit,onDelete:(ClimbAttemptEntity)->Unit) { var minutes by remember { mutableStateOf("20") }; var seconds by remember { mutableStateOf("00") }; Column(Modifier.fillMaxSize()) { Text("Anstiegsversuche",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold); Text("Zeit für deinen 1,9-km-Anstieg manuell erfassen."); Row(verticalAlignment=Alignment.CenterVertically) { OutlinedTextField(minutes,{minutes=it.filter(Char::isDigit).take(3)},label={Text("Min")},modifier=Modifier.weight(1f)); Spacer(Modifier.width(8.dp)); OutlinedTextField(seconds,{seconds=it.filter(Char::isDigit).take(2)},label={Text("Sek")},modifier=Modifier.weight(1f)); Spacer(Modifier.width(8.dp)); Button(onClick={onAdd((minutes.toLongOrNull()?:0)*60+(seconds.toLongOrNull()?:0))}){Text("Speichern")} }; LazyColumn { items(items) { a -> ListItem(headlineContent={Text("${a.durationSeconds/60}:${"%02d".format(a.durationSeconds%60)} min")}, supportingContent={Text(SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.GERMANY).format(Date(a.attemptedAt)))}, trailingContent={IconButton(onClick={onDelete(a)}){Icon(Icons.Default.Delete,"Löschen")}}) } } } }
