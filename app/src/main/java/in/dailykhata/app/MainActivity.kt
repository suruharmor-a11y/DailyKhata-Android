package com.dailykhata.app
import android.os.Bundle
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
@OptIn(ExperimentalMaterial3Api::class)
class MainActivity:AppCompatActivity() {
 private val appLocked = androidx.compose.runtime.mutableStateOf(false)
 override fun onCreate(savedInstanceState:Bundle?) {
  super.onCreate(savedInstanceState)
  appLocked.value = PinSecurity(this).hasPin()
  setContent {
   if (appLocked.value) PinLockScreen(this) { appLocked.value = false }
   else DailyKhataApp(onPinSaved = { appLocked.value = true })
  }
 }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun DailyKhataApp(onPinSaved: () -> Unit = {}) {
 val ctx=LocalContext.current
 val database=remember { KhataDatabase.get(ctx) }; val dao=remember { database.dao() }; val repository=remember { KhataRepository(database) }; val scope=rememberCoroutineScope()
 val rows by dao.observeAll().collectAsStateWithLifecycle(emptyList())
 val udharRows by dao.observeAllUdhar().collectAsStateWithLifecycle(emptyList())
 val repaymentRows by dao.observeAllRepayments().collectAsStateWithLifecycle(emptyList())
 val settings by dao.observeSettings().collectAsStateWithLifecycle(emptyList())
 val selectedTheme = settings.firstOrNull { it.key == "theme" }?.value ?: "dark"
 val useDarkTheme = when (selectedTheme) { "light" -> false; "system" -> isSystemInDarkTheme(); else -> true }
 val premiumColors = if (useDarkTheme) darkColorScheme(
  primary=androidx.compose.ui.graphics.Color(0xFF28BFFF),
  onPrimary=androidx.compose.ui.graphics.Color(0xFF101827),
  secondary=androidx.compose.ui.graphics.Color(0xFFFFC84A),
  background=androidx.compose.ui.graphics.Color(0xFF03102D),
  surface=androidx.compose.ui.graphics.Color(0xFF092452),
  surfaceVariant=androidx.compose.ui.graphics.Color(0xFF10366F)
 ) else lightColorScheme(
  primary=androidx.compose.ui.graphics.Color(0xFF10213A),
  onPrimary=androidx.compose.ui.graphics.Color(0xFFFFFFFF),
  secondary=androidx.compose.ui.graphics.Color(0xFFB8860B),
  background=androidx.compose.ui.graphics.Color(0xFFF4F6FA),
  surface=androidx.compose.ui.graphics.Color(0xFFFFFFFF),
  surfaceVariant=androidx.compose.ui.graphics.Color(0xFFE8EDF5)
 )
 var add by remember { mutableStateOf(false) }; var page by remember { mutableStateOf("Home") }; var edit by remember { mutableStateOf<KhataTransaction?>(null) }
 MaterialTheme(colorScheme=premiumColors) {
  Scaffold(
   containerColor=MaterialTheme.colorScheme.background,
   topBar={ TopAppBar(
    title={Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) { Text("₹",style=MaterialTheme.typography.headlineMedium,color=MaterialTheme.colorScheme.primary); Column { Text("DAILY KHATA",style=MaterialTheme.typography.titleLarge); Text("Personal Finance • v0.5.1",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant) } }},
    navigationIcon={
     if (page in setOf("Udhar","Ledger","UPI Inbox","Backup")) {
      IconButton(onClick={page=if(page=="Udhar"||page=="Ledger") "Khata" else "Settings"}) {
       Icon(Icons.Filled.ArrowBack,contentDescription="Back")
      }
     }
    },
    colors=TopAppBarDefaults.topAppBarColors(containerColor=Color(0xFF041735),titleContentColor=Color.White,navigationIconContentColor=Color.White)
   ) },
   floatingActionButton={FloatingActionButton(onClick={edit=null;add=true},containerColor=MaterialTheme.colorScheme.primary,contentColor=MaterialTheme.colorScheme.onPrimary){Text("+")}},
   bottomBar={NavigationBar(containerColor=Color(0xFF041735),contentColor=Color.White){listOf("Home" to R.string.nav_home,"Transactions" to R.string.nav_transactions,"Khata" to R.string.nav_khata,"Reports" to R.string.nav_reports,"Settings" to R.string.nav_settings).forEach{(route,labelRes)->NavigationBarItem(selected=page==route,onClick={page=route},icon={ Icon(imageVector=when(route) { "Home" -> Icons.Filled.Home; "Transactions" -> Icons.Filled.ReceiptLong; "Khata" -> Icons.Filled.People; "Reports" -> Icons.Filled.Assessment; else -> Icons.Filled.Settings }, contentDescription=stringResource(labelRes)) },label={Text(stringResource(labelRes))},colors=NavigationBarItemDefaults.colors(selectedIconColor=MaterialTheme.colorScheme.primary,selectedTextColor=MaterialTheme.colorScheme.primary,indicatorColor=MaterialTheme.colorScheme.surfaceVariant))}}}
  ){pad->
   when(page) {
    "Transactions"->Transactions(rows,Modifier.padding(pad),{edit=it;add=true},{scope.launch{dao.delete(it)}})
    "Khata"->PartyManagementScreen(dao,repository,onOpenUdhar={page="Udhar"},onOpenLedger={page="Ledger"},modifier=Modifier.padding(pad))
    "Udhar"->UdharManagementScreen(dao,repository,Modifier.padding(pad))
    "Ledger"->PartyLedgerScreen(dao,Modifier.padding(pad))
    "Reports"->Reports(rows,Modifier.padding(pad))
    "UPI Inbox"->UpiReviewScreen(dao,repository,Modifier.padding(pad))
    "Backup"->BackupRestoreScreen(repository,Modifier.padding(pad))
    "Settings"->SettingsScreen(onOpenBackup={page="Backup"},onOpenUpi={page="UPI Inbox"},onThemeChange={value->scope.launch{dao.putSetting(AppSetting("theme",value))}},onPinSaved=onPinSaved,modifier=Modifier.padding(pad))
    else->Home(rows,udharRows,repaymentRows,Modifier.padding(pad),{edit=it;add=true},{scope.launch{dao.delete(it)}},{label,amount,kind,mode->scope.launch{dao.insert(KhataTransaction(amountPaise=amount,kind=kind,paymentMode=mode,party="",note=label,category="CUSTOM",createdAt=System.currentTimeMillis(),fingerprint=java.util.UUID.randomUUID().toString()))}},{target->page=target})
   }
  }
 }
 if(add) EntryDialog(edit,{add=false}){item->scope.launch{if(item.id==0L) { val inserted=dao.insert(item.copy(fingerprint=item.fingerprint.ifBlank { java.util.UUID.randomUUID().toString() })); if(inserted>0L && item.kind=="INCOME" && settings.firstOrNull { it.key=="speech_alerts" }?.value!="false") TransactionSpeech.speak(ctx,"पैसे प्राप्त हुए ${item.amountPaise/100.0} रुपये") } else dao.update(item)};add=false}
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Home(
 rows:List<KhataTransaction>, udharRows:List<UdharRecord>, repaymentRows:List<Repayment>,
 mod:Modifier, onEdit:(KhataTransaction)->Unit, onDelete:(KhataTransaction)->Unit,
 onQuickExpense:(String,Long,String,String)->Unit, onNavigate:(String)->Unit = {}
) {
 val context=LocalContext.current
 val prefs=remember(context){context.getSharedPreferences("dailykhata_home_tools",android.content.Context.MODE_PRIVATE)}
 var itemNames by remember{mutableStateOf(prefs.getStringSet("expense_items",setOf("बिस्किट","चाय","नाश्ता"))?.toList()?:listOf("बिस्किट","चाय","नाश्ता"))}
 var reminders by remember{mutableStateOf(prefs.getStringSet("reminders",emptySet())?.toList()?:emptyList())}
 var showItemManager by remember{mutableStateOf(false)}
 var showReminderDialog by remember{mutableStateOf(false)}
 var newItem by remember{mutableStateOf("")}
 var reminderText by remember{mutableStateOf("")}
 var selectedItem by remember{mutableStateOf<String?>(null)}
 var quickAmount by remember{mutableStateOf("")}
 var quickKind by remember{mutableStateOf("EXPENSE")}
 var voiceText by remember{mutableStateOf("")}
 val voiceLauncher=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){result->
  val spoken=result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
  if(!spoken.isNullOrBlank()) voiceText=spoken
 }
 fun parseVoiceCommand(command:String){
  val amountText=Regex("(?:₹|rs\\.?\\s*)?(\\d+(?:[.,]\\d{1,2})?)",RegexOption.IGNORE_CASE).find(command)?.groupValues?.get(1)?.replace(",",".")
  val amount=amountText?.let{MoneyInput.parsePaise(it)}
  if(amount==null||amount<=0L){android.widget.Toast.makeText(context,"रकम समझ नहीं आई",android.widget.Toast.LENGTH_SHORT).show();return}
  val lower=command.lowercase(Locale.ROOT)
  val kind=when{
   lower.contains("मुझे उधार")||lower.contains("liya udhar")||lower.contains("उधार लिया")->"UDHAR_TAKEN"
   lower.contains("udhar")||lower.contains("उधार")->"UDHAR_GIVEN"
   lower.contains("आए")||lower.contains("मिले")||lower.contains("income")||lower.contains("जमा")->"INCOME"
   else->"EXPENSE"
  }
  val mode=when{
   lower.contains("phonepe")->"PHONEPE"
   lower.contains("google pay")||lower.contains("gpay")->"GOOGLE_PAY"
   lower.contains("paytm")->"PAYTM"
   lower.contains("bhim")->"BHIM"
   lower.contains("upi")->"UPI"
   lower.contains("bank")->"BANK_TRANSFER"
   else->"CASH"
  }
  onQuickExpense(command,amount,kind,mode)
  voiceText=""
 }
 val voicePermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
  if(granted){
   val intent=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply{
    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    putExtra(RecognizerIntent.EXTRA_LANGUAGE,"hi-IN")
    putExtra(RecognizerIntent.EXTRA_PROMPT,"लेन-देन बोलें")
   }
   runCatching{voiceLauncher.launch(intent)}
  }
 }
 val reminderPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->if(granted)ReminderNotifications.show(context,reminderText)}
 val zone=java.time.ZoneId.systemDefault()
 val today=java.time.LocalDate.now(zone)
 val month=java.time.YearMonth.from(today)
 val todaySummary=KhataAnalytics.summary(KhataAnalytics.forDay(rows,today,zone))
 val udharSummary=KhataAnalytics.udharBalance(udharRows,repaymentRows)
 val receivable=udharSummary.receivablePaise
 val payable=udharSummary.payablePaise
 val cash=MoneyMath.balance(rows.filter{it.paymentMode=="CASH"})
 val upi=MoneyMath.balance(rows.filter{it.paymentMode in setOf("UPI","GOOGLE_PAY","PHONEPE","PAYTM","BHIM")})
 val bank=MoneyMath.balance(rows.filter{it.paymentMode=="BANK_TRANSFER"})
 val net=MoneyMath.balance(rows)
 fun money(v:Long)="₹"+String.format(Locale.US,"%,.2f",v/100.0)
 val navy=Color(0xFF06183D); val card=Color(0xFF102F68); val blue=Color(0xFF075DE0)
 val cyan=Color(0xFF20BFFF); val gold=Color(0xFFFFC94D)
 Column(mod.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF020B24),Color(0xFF06245A),Color(0xFF020B24)))).verticalScroll(rememberScrollState()).padding(horizontal=12.dp, vertical=10.dp)) {
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
   Image(painter=painterResource(id=R.drawable.dailykhata_launcher_fallback),contentDescription="DailyKhata Logo",modifier=Modifier.size(58.dp))
   Column(Modifier.weight(1f)) {
    Text("DailyKhata",style=MaterialTheme.typography.titleLarge,color=Color.White,fontWeight=FontWeight.ExtraBold)
    Text("LIVE SMART LEDGER",style=MaterialTheme.typography.labelMedium,color=gold,fontWeight=FontWeight.Bold)
    Text("Your Ledger • $today",style=MaterialTheme.typography.labelSmall,color=Color.White.copy(alpha=.85f))
    Text("बोलकर हिसाब • Unified UPI + Cash + सामग्री खाता",style=MaterialTheme.typography.labelSmall,color=cyan)
   }
   Text("☼",style=MaterialTheme.typography.headlineLarge,color=gold,fontWeight=FontWeight.ExtraBold)
  }
  Card(Modifier.fillMaxWidth().padding(top=12.dp,bottom=8.dp),shape=RoundedCornerShape(24.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFF132D58)),border=BorderStroke(1.dp,Color(0xFF8B78FF).copy(alpha=.8f)),elevation=CardDefaults.cardElevation(10.dp)) {
   Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
    Row(verticalAlignment=Alignment.CenterVertically) {
     Column(Modifier.weight(1f)) { Text("🎙️  Voice Ledger",color=Color.White,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold); Text("हिंदी में बोलें या लिखें — हिसाब अपने-आप तैयार करें",color=Color(0xFFBBD5FF),style=MaterialTheme.typography.bodySmall) }
     Button(onClick={
      if(android.os.Build.VERSION.SDK_INT>=23&&context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED) voicePermission.launch(android.Manifest.permission.RECORD_AUDIO)
      else { val intent=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply{putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);putExtra(RecognizerIntent.EXTRA_LANGUAGE,"hi-IN");putExtra(RecognizerIntent.EXTRA_PROMPT,"लेन-देन बोलें")};runCatching{voiceLauncher.launch(intent)} }
     },colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF7357E8))) { Text("🎤 बोलें") }
    }
    OutlinedTextField(value=voiceText,onValueChange={voiceText=it},modifier=Modifier.fillMaxWidth(),placeholder={Text("जैसे: बिस्किट 5 रुपये cash")},singleLine=true,colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Color.White,unfocusedTextColor=Color.White,focusedBorderColor=Color(0xFF8D7BFF),unfocusedBorderColor=Color(0xFF5575A8),focusedPlaceholderColor=Color(0xFF9FB5D8),unfocusedPlaceholderColor=Color(0xFF9FB5D8)))
    Button(onClick={parseVoiceCommand(voiceText)},enabled=voiceText.isNotBlank(),modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF12A88A))) { Text("लेन-देन सेव करें") }
    Text("एक-टैप उदाहरण",color=Color(0xFFFFD36B),fontWeight=FontWeight.Bold)
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
     listOf("बिस्किट 5 रुपये cash","Ankit UPI 500 रुपये","पेट्रोल cash 1000 रुपये","Rahul udhar 700 रुपये").forEach { sample ->
      AssistChip(onClick={voiceText=sample},label={Text(sample)},colors=AssistChipDefaults.assistChipColors(labelColor=Color.White,containerColor=Color(0xFF254A7C)))
     }
    }
   }
  }
  Card(Modifier.fillMaxWidth().padding(top=12.dp,bottom=10.dp),shape=RoundedCornerShape(26.dp),colors=CardDefaults.cardColors(containerColor=blue),border=BorderStroke(1.dp,cyan.copy(alpha=.8f)),elevation=CardDefaults.cardElevation(12.dp)) {
   Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Color(0xFF0754C8),Color(0xFF087DEB),Color(0xFF063C9A)))).padding(18.dp),verticalAlignment=Alignment.CenterVertically) {
    Text("👛",style=MaterialTheme.typography.displaySmall)
    Spacer(Modifier.width(14.dp))
    Column(Modifier.weight(1f)) { Text("Net Balance",color=Color.White,fontWeight=FontWeight.Bold); Text(money(net),style=MaterialTheme.typography.headlineLarge,color=Color.White,fontWeight=FontWeight.ExtraBold) }
    Text("View Details  ➜",color=Color.White,fontWeight=FontWeight.Bold,modifier=Modifier.background(navy.copy(alpha=.7f),RoundedCornerShape(24.dp)).padding(horizontal=12.dp,vertical=10.dp))
   }
  }
  val metrics=listOf(
   Triple("Total Income",money(MoneyMath.total(rows,"INCOME")),"📊"),
   Triple("Total Expense",money(MoneyMath.total(rows,"EXPENSE")),"👛"),
   Triple("Cash",money(cash),"💰"),
   Triple("UPI",money(upi),"🏦"),
   Triple("Bank",money(bank),"🏛️"),
   Triple("Receivable",money(receivable),"🤲"),
   Triple("Payable",money(payable),"🗓️"),
   Triple("Total Outstanding",money(receivable+payable),"🥧")
  )
  metrics.chunked(4).forEach { group ->
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
    group.forEach { (label,value,emoji) ->
     Card(Modifier.weight(1f).padding(vertical=4.dp),shape=RoundedCornerShape(19.dp),colors=CardDefaults.cardColors(containerColor=card),border=BorderStroke(1.dp,Color(0xFF3E8BFF).copy(alpha=.45f)),elevation=CardDefaults.cardElevation(5.dp)) {
      Column(Modifier.fillMaxWidth().padding(horizontal=5.dp,vertical=11.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)) {
       Text(emoji,style=MaterialTheme.typography.headlineSmall)
       Text(label,color=Color(0xFFDCEAFF),style=MaterialTheme.typography.labelSmall,maxLines=1,softWrap=false)
       Text(value,color=Color.White,style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.Bold,maxLines=1,softWrap=false)
      }
     }
    }
   }
  }
  Card(Modifier.fillMaxWidth().padding(top=8.dp),shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFF064DBB)),border=BorderStroke(1.dp,cyan),elevation=CardDefaults.cardElevation(8.dp)) {
   Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Color(0xFF0754C8),Color(0xFF087DEB),Color(0xFF092C70)))).clickable { }.padding(15.dp),verticalAlignment=Alignment.CenterVertically) {
    Text("🗓️",style=MaterialTheme.typography.headlineMedium)
    Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1f)) { Text("Today's Summary",color=Color.White,fontWeight=FontWeight.Bold); Text("Income ${money(todaySummary.incomePaise)}  •  Expense ${money(todaySummary.expensePaise)}",color=Color.White) }
    Text("➜",color=Color.White,style=MaterialTheme.typography.headlineMedium)
   }
  }
  Card(Modifier.align(Alignment.CenterHorizontally).padding(top=8.dp,bottom=12.dp),shape=RoundedCornerShape(28.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFF102F68)),border=BorderStroke(1.dp,gold.copy(alpha=.55f))) {
   Text("🛡️  Net Position:  ${money(receivable-payable)}",Modifier.padding(horizontal=20.dp,vertical=9.dp),color=Color.White,fontWeight=FontWeight.Bold)
  }
  Row(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically) {
   Text("⭐ Quick Access",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,color=Color.White,fontWeight=FontWeight.Bold)
   Text("See All  ➜",color=cyan,fontWeight=FontWeight.Bold)
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
   listOf("💳" to "Credit & Payment","➕" to "New Party","📊" to "Reports","⚙️" to "Settings").forEach { (ic,label) ->
    Card(Modifier.weight(1f).clickable { onNavigate(when(label) { "Credit & Payment" -> "Udhar"; "New Party" -> "Khata"; "Reports" -> "Reports"; else -> "Settings" }) },shape=RoundedCornerShape(17.dp),colors=CardDefaults.cardColors(containerColor=card),border=BorderStroke(1.dp,Color(0xFF3988FF).copy(alpha=.4f))) {
     Column(Modifier.fillMaxWidth().padding(vertical=12.dp,horizontal=3.dp),horizontalAlignment=Alignment.CenterHorizontally) { Text(ic,style=MaterialTheme.typography.headlineSmall); Text(label,color=Color.White,style=MaterialTheme.typography.labelSmall,maxLines=2) }
    }
   }
  }
  Card(Modifier.fillMaxWidth().padding(top=12.dp,bottom=8.dp),shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFFE7F0FF))) {
   Column(Modifier.padding(14.dp)) {
    Row(verticalAlignment=Alignment.CenterVertically) { Text("📘  Recent Ledger",Modifier.weight(1f),color=Color(0xFF0A1B3C),fontWeight=FontWeight.Bold); Text("View All ➜",color=Color(0xFF075DE0),fontWeight=FontWeight.Bold) }
    rows.take(3).forEach { tx ->
     Row(Modifier.fillMaxWidth().padding(top=9.dp),verticalAlignment=Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) { Text(tx.party.ifBlank { tx.note.ifBlank { tx.kind } },color=Color(0xFF0A1B3C),fontWeight=FontWeight.SemiBold); Text(tx.note.ifBlank { tx.paymentMode },color=Color(0xFF40516D),style=MaterialTheme.typography.labelSmall) }
      Text((if(tx.kind=="EXPENSE"||tx.kind=="UDHAR_TAKEN"||tx.kind=="REPAYMENT_OUT") "−" else "+")+money(tx.amountPaise),color=if(tx.kind=="EXPENSE"||tx.kind=="UDHAR_TAKEN"||tx.kind=="REPAYMENT_OUT") Color(0xFFDC3655) else Color(0xFF138A4B),fontWeight=FontWeight.Bold)
     }
    }
    if(rows.isEmpty()) Text("अभी कोई लेन-देन दर्ज नहीं है",color=Color(0xFF40516D))
   }
  }
  Card(Modifier.fillMaxWidth().padding(vertical=6.dp),shape=RoundedCornerShape(18.dp),colors=CardDefaults.cardColors(containerColor=card)) {
   Column(Modifier.padding(12.dp)) {
    Text("मेरे काम / रिमाइंडर",style=MaterialTheme.typography.titleMedium,color=Color.White)
    Button(onClick={showReminderDialog=true},colors=ButtonDefaults.buttonColors(containerColor=blue)){Text("रिमाइंडर जोड़ें")}
    reminders.forEach { Text("• $it",color=Color.White) }
   }
  }
  Card(Modifier.fillMaxWidth().padding(vertical=6.dp),shape=RoundedCornerShape(18.dp),colors=CardDefaults.cardColors(containerColor=card)) {
   Column(Modifier.padding(12.dp)) {
    Text("एक-टैप खर्च",style=MaterialTheme.typography.titleMedium,color=Color.White)
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) { itemNames.forEach { n->AssistChip(onClick={selectedItem=n},label={Text(n)}) } }
    TextButton(onClick={showItemManager=true}){Text("खर्च सूची बदलें",color=gold)}
   }
  }
 }
 if(showItemManager) AlertDialog(onDismissRequest={showItemManager=false},title={Text("कस्टम खर्च सूची")},text={Column{OutlinedTextField(newItem,{newItem=it},label={Text("नया आइटम")});itemNames.forEach{n->Row(verticalAlignment=Alignment.CenterVertically){Text(n,Modifier.weight(1f));TextButton(onClick={itemNames=itemNames.filterNot{it==n};prefs.edit().putStringSet("expense_items",itemNames.toSet()).apply()}){Text("हटाएँ")}}}}},confirmButton={TextButton(onClick={if(newItem.isNotBlank()){itemNames=(itemNames+newItem.trim()).distinct();prefs.edit().putStringSet("expense_items",itemNames.toSet()).apply()};newItem="";showItemManager=false}){Text("सेव")}})
 if(selectedItem!=null) AlertDialog(onDismissRequest={selectedItem=null},title={Text(if(quickKind=="EXPENSE")"खर्च की रकम" else "आय की रकम")},text={Column{SingleChoiceSegmentedButtonRow{SegmentedButton(selected=quickKind=="EXPENSE",onClick={quickKind="EXPENSE"},shape=SegmentedButtonDefaults.itemShape(0,2)){Text("खर्च")};SegmentedButton(selected=quickKind=="INCOME",onClick={quickKind="INCOME"},shape=SegmentedButtonDefaults.itemShape(1,2)){Text("आय")}};OutlinedTextField(quickAmount,{quickAmount=it},label={Text("रकम ₹")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))}},confirmButton={TextButton(onClick={val amount=MoneyInput.parsePaise(quickAmount);if(amount!=null&&amount>0L){onQuickExpense(selectedItem?:"खर्च",amount,quickKind,"CASH");selectedItem=null;quickAmount=""}}){Text("सेव करें")}})
 if(showReminderDialog) AlertDialog(onDismissRequest={showReminderDialog=false},title={Text("नया रिमाइंडर")},text={OutlinedTextField(reminderText,{reminderText=it},label={Text("काम / रिमाइंडर")})},confirmButton={TextButton(onClick={if(reminderText.isNotBlank()){reminders=reminders+reminderText.trim();prefs.edit().putStringSet("reminders",reminders.toSet()).apply();if(android.os.Build.VERSION.SDK_INT>=33&&context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)reminderPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS) else ReminderNotifications.show(context,reminderText.trim())};reminderText="";showReminderDialog=false}){Text("जोड़ें")}})
}
@Composable fun Transactions(rows:List<KhataTransaction>,mod:Modifier,onEdit:(KhataTransaction)->Unit,onDelete:(KhataTransaction)->Unit) {
 var selectedMode by remember { mutableStateOf("ALL") }
 val modes=listOf("ALL" to "सभी","CASH" to "Cash","UPI" to "UPI","GOOGLE_PAY" to "Google Pay","PHONEPE" to "PhonePe","PAYTM" to "Paytm","BHIM" to "BHIM","BANK_TRANSFER" to "Bank","OTHER" to "Other")
 val visibleRows=if(selectedMode=="ALL") rows else rows.filter { it.paymentMode==selectedMode }
 Column(mod) {
  Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
   modes.forEach { (mode,label) -> FilterChip(selected=selectedMode==mode,onClick={selectedMode=mode},label={Text(label)}) }
  }
  LazyColumn(Modifier.weight(1f)){items(visibleRows,key={it.id}){x->Card(Modifier.fillMaxWidth().padding(4.dp)){Row(Modifier.padding(8.dp)){Column(Modifier.weight(1f)){Text(x.party.ifBlank{x.kind});Text(x.note);Text(x.paymentMode);Text(SimpleDateFormat("dd-MM-yyyy",Locale.getDefault()).format(Date(x.createdAt)))};Text("₹"+x.amountPaise/100.0);TextButton(onClick={onEdit(x)}){Text(stringResource(R.string.edit))};TextButton(onClick={onDelete(x)}){Text(stringResource(R.string.delete))}}}}}
 }
}
@Composable fun Ledger(rows:List<KhataTransaction>,mod:Modifier) {
 Column(mod.padding(14.dp)){Text(stringResource(R.string.party_ledger),style=MaterialTheme.typography.headlineSmall);val grouped=rows.filter{it.party.isNotBlank()}.groupBy{it.party};LazyColumn{items(grouped.keys.toList()){p->ListItem(headlineContent={Text(p)},supportingContent={Text(stringResource(R.string.transactions_count,grouped[p]!!.size))},trailingContent={Text("₹"+MoneyMath.balance(grouped[p]!!)/100.0)})}}}
}
@Composable fun Reports(rows:List<KhataTransaction>,mod:Modifier) {
 val zone=java.time.ZoneId.systemDefault()
 val today=java.time.LocalDate.now(zone)
 val month=java.time.YearMonth.from(today)
 val daily=KhataAnalytics.summary(KhataAnalytics.forDay(rows,today,zone))
 val monthly=KhataAnalytics.summary(KhataAnalytics.forMonth(rows,month,zone))
 val context=LocalContext.current
 val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
  if (uri != null) runCatching { ReportExport.writeCsv(context, uri, rows) }
   .onFailure { android.widget.Toast.makeText(context, it.message ?: "CSV export failed", android.widget.Toast.LENGTH_LONG).show() }
 }
 val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
  if (uri != null) runCatching { ReportExport.writePdf(context, uri, rows) }
   .onFailure { android.widget.Toast.makeText(context, it.message ?: "PDF export failed", android.widget.Toast.LENGTH_LONG).show() }
 }
 var shareDraft by remember { mutableStateOf("") }
 var shareOpen by remember { mutableStateOf(false) }
 var startText by remember { mutableStateOf(today.withDayOfMonth(1).toString()) }
 var endText by remember { mutableStateOf(today.toString()) }
 var rangeError by remember { mutableStateOf("") }
 var rangeRows by remember { mutableStateOf<List<KhataTransaction>?>(null) }
 val dailyText = listOf(
  "DailyKhata • $today",
  context.getString(R.string.daily_income) + " ₹${daily.incomePaise / 100.0}",
  context.getString(R.string.daily_expense) + " ₹${daily.expensePaise / 100.0}",
  context.getString(R.string.daily_cash_net) + " ₹${daily.cashNetPaise / 100.0}",
  context.getString(R.string.daily_upi_net) + " ₹${daily.upiNetPaise / 100.0}",
  context.getString(R.string.daily_credit_given) + " ₹${daily.udharGivenPaise / 100.0}",
  context.getString(R.string.daily_credit_taken) + " ₹${daily.udharTakenPaise / 100.0}",
  context.getString(R.string.daily_recovered) + " ₹${daily.recoveredPaise / 100.0}"
 ).joinToString("\n")
 val monthlyText = listOf(
  "DailyKhata • $month",
  context.getString(R.string.monthly_income) + " ₹${monthly.incomePaise / 100.0}",
  context.getString(R.string.monthly_expense) + " ₹${monthly.expensePaise / 100.0}",
  context.getString(R.string.monthly_cash_net) + " ₹${monthly.cashNetPaise / 100.0}",
  context.getString(R.string.monthly_upi_net) + " ₹${monthly.upiNetPaise / 100.0}",
  context.getString(R.string.monthly_credit_given) + " ₹${monthly.udharGivenPaise / 100.0}",
  context.getString(R.string.monthly_credit_taken) + " ₹${monthly.udharTakenPaise / 100.0}",
  context.getString(R.string.monthly_recovered) + " ₹${monthly.recoveredPaise / 100.0}"
 ).joinToString("\n")
 Column(mod.verticalScroll(rememberScrollState()).padding(14.dp)) {
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
   Button(onClick={shareDraft=dailyText;shareOpen=true}) { Text(stringResource(R.string.daily_share)) }
   Button(onClick={shareDraft=monthlyText;shareOpen=true}) { Text(stringResource(R.string.monthly_share)) }
  }
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
   OutlinedButton(onClick={csvLauncher.launch("DailyKhata-Transactions.csv")}) { Text(stringResource(R.string.csv_export)) }
   OutlinedButton(onClick={pdfLauncher.launch("DailyKhata-Report.pdf")}) { Text(stringResource(R.string.pdf_export)) }
  }
  Text(stringResource(R.string.daily_report),style=MaterialTheme.typography.headlineSmall)
  listOf(R.string.daily_income to daily.incomePaise,R.string.daily_expense to daily.expensePaise,R.string.daily_cash_net to daily.cashNetPaise,R.string.daily_upi_net to daily.upiNetPaise,R.string.daily_credit_given to daily.udharGivenPaise,R.string.daily_credit_taken to daily.udharTakenPaise,R.string.daily_recovered to daily.recoveredPaise,R.string.daily_paid to daily.paidPaise).forEach {
   ListItem(headlineContent={Text(stringResource(it.first))},trailingContent={Text("₹"+ "%.2f".format(it.second/100.0))})
  }
  Divider()
  Text(stringResource(R.string.monthly_report,month.toString()),style=MaterialTheme.typography.headlineSmall)
  listOf(R.string.monthly_income to monthly.incomePaise,R.string.monthly_expense to monthly.expensePaise,R.string.monthly_cash_net to monthly.cashNetPaise,R.string.monthly_upi_net to monthly.upiNetPaise,R.string.monthly_credit_given to monthly.udharGivenPaise,R.string.monthly_credit_taken to monthly.udharTakenPaise,R.string.monthly_recovered to monthly.recoveredPaise,R.string.monthly_paid to monthly.paidPaise).forEach {
   ListItem(headlineContent={Text(stringResource(it.first))},trailingContent={Text("₹"+ "%.2f".format(it.second/100.0))})
  }
  Divider()
  Text(stringResource(R.string.custom_date_report),style=MaterialTheme.typography.titleLarge)
  OutlinedTextField(startText,{startText=it;rangeRows=null},label={Text(stringResource(R.string.start_date))},singleLine=true)
  OutlinedTextField(endText,{endText=it;rangeRows=null},label={Text(stringResource(R.string.end_date))},singleLine=true)
  Button(onClick={
   runCatching {
    KhataAnalytics.forDateRange(rows,java.time.LocalDate.parse(startText.trim()),java.time.LocalDate.parse(endText.trim()),zone)
   }.onSuccess { rangeRows=it;rangeError="" }.onFailure { rangeRows=null;rangeError=it.message ?: "तारीख सही लिखें" }
  }) { Text(stringResource(R.string.show_report)) }
  if(rangeError.isNotBlank()) Text(rangeError,color=MaterialTheme.colorScheme.error)
  rangeRows?.let { filtered ->
   val summary=KhataAnalytics.summary(filtered)
   Text(stringResource(R.string.selected_period,startText,endText))
   Text(stringResource(R.string.transactions_count, filtered.size))
   listOf(R.string.total_income to summary.incomePaise,R.string.total_expense to summary.expensePaise,R.string.monthly_cash_net to summary.cashNetPaise,R.string.monthly_upi_net to summary.upiNetPaise).forEach {
    ListItem(headlineContent={Text(stringResource(it.first))},trailingContent={Text("₹"+ "%.2f".format(it.second/100.0))})
   }
   OutlinedButton(onClick={
    shareDraft=listOf("DailyKhata • $startText से $endText","आय ₹${summary.incomePaise/100.0}","खर्च ₹${summary.expensePaise/100.0}","Cash Net ₹${summary.cashNetPaise/100.0}","UPI Net ₹${summary.upiNetPaise/100.0}").joinToString("\n")
    shareOpen=true
   }) { Text(stringResource(R.string.custom_share)) }
  }
  Divider()
  Text(stringResource(R.string.category_totals),style=MaterialTheme.typography.titleLarge)
  KhataAnalytics.categoryTotals(rows).forEach { (category,total) -> ListItem(headlineContent={Text(category)},trailingContent={Text("₹"+ "%.2f".format(total/100.0))}) }
 }
 if(shareOpen) AlertDialog(
  onDismissRequest={shareOpen=false},
  title={Text(stringResource(R.string.share_message))},
  text={OutlinedTextField(shareDraft,{shareDraft=it},modifier=Modifier.fillMaxWidth(),minLines=5)},
  confirmButton={TextButton(onClick={ShareHelper.shareText(context,"DailyKhata रिपोर्ट",shareDraft);shareOpen=false}) { Text(stringResource(R.string.share)) }},
  dismissButton={TextButton(onClick={shareOpen=false}) { Text(stringResource(R.string.cancel)) }}
 )
}
@Composable fun EntryDialog(old:KhataTransaction?,dismiss:()->Unit,save:(KhataTransaction)->Unit) {
 var amount by remember{mutableStateOf(if(old==null)"" else (old.amountPaise/100.0).toString())};var party by remember{mutableStateOf(old?.party.orEmpty())};var note by remember{mutableStateOf(old?.note.orEmpty())};var category by remember{mutableStateOf(old?.category?:"OTHER")};var kind by remember{mutableStateOf(old?.kind?:"INCOME")};var mode by remember{mutableStateOf(old?.paymentMode?:"CASH")}
 val kinds=listOf("INCOME","EXPENSE","UDHAR_GIVEN","UDHAR_TAKEN","REPAYMENT_IN","REPAYMENT_OUT")
 AlertDialog(onDismissRequest=dismiss,title={Text(stringResource(R.string.transaction))},text={Column(verticalArrangement=Arrangement.spacedBy(6.dp)){OutlinedTextField(amount,{amount=it},label={Text(stringResource(R.string.amount))},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal));OutlinedTextField(party,{party=it},label={Text(stringResource(R.string.party))});OutlinedTextField(note,{note=it},label={Text(stringResource(R.string.description))});OutlinedTextField(category,{category=it},label={Text(stringResource(R.string.category))});kinds.forEach{FilterChip(selected=kind==it,onClick={kind=it},label={Text(it)})};Row(Modifier.horizontalScroll(rememberScrollState())){listOf("CASH" to "Cash","UPI" to "UPI","GOOGLE_PAY" to "Google Pay","PHONEPE" to "PhonePe","PAYTM" to "Paytm","BHIM" to "BHIM","BANK_TRANSFER" to "Bank Transfer","OTHER" to "Other").forEach{(value,label)->FilterChip(selected=mode==value,onClick={mode=value},label={Text(label)})}}}},
 confirmButton={TextButton(onClick={val v=MoneyInput.parsePaise(amount);if(v!=null&&v>0)save(KhataTransaction(id=old?.id?:0,amountPaise=v,kind=kind,paymentMode=mode,party=party.trim(),note=note.trim(),category=category.trim().ifBlank { "OTHER" },createdAt=old?.createdAt?:System.currentTimeMillis(),fingerprint=old?.fingerprint.orEmpty()))}){Text(stringResource(R.string.save))}},
 dismissButton={TextButton(onClick=dismiss){Text(stringResource(R.string.cancel))}})
}
