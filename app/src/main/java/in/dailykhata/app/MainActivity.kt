package com.dailykhata.app
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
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
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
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
 val partyRows by dao.observeParties().collectAsStateWithLifecycle(emptyList())
 val settings by dao.observeSettings().collectAsStateWithLifecycle(emptyList())
 val selectedTheme = settings.firstOrNull { it.key == "theme" }?.value ?: "light"
 val useDarkTheme = when (selectedTheme) { "light" -> false; "system" -> isSystemInDarkTheme(); else -> true }
 val premiumColors = if (useDarkTheme) darkColorScheme(
  primary=Color(0xFF83A9FF),
  onPrimary=Color(0xFF07152D),
  secondary=Color(0xFF35D6C2),
  onSecondary=Color(0xFF00211D),
  background=Color(0xFF080F1E),
  onBackground=Color(0xFFF4F7FF),
  surface=Color(0xFF111D32),
  onSurface=Color(0xFFF4F7FF),
  surfaceVariant=Color(0xFF1B2A45),
  onSurfaceVariant=Color(0xFFB7C4DA),
  outline=Color(0xFF3A4B68)
 ) else lightColorScheme(
  primary=Color(0xFF3157D5),
  onPrimary=Color(0xFFFFFFFF),
  secondary=Color(0xFF0F9D8A),
  background=Color(0xFFF4F6FA),
  surface=Color(0xFFFFFFFF),
  surfaceVariant=Color(0xFFEAF0F8)
 )
 var add by remember { mutableStateOf(false) }; var page by remember { mutableStateOf("Home") }; var edit by remember { mutableStateOf<KhataTransaction?>(null) }
 var voiceUdharDraft by remember { mutableStateOf<KhataTransaction?>(null) }
 val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
  if (result.resultCode == android.app.Activity.RESULT_OK) {
   val spoken = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
   val parsed = VoiceCommandParser.parse(spoken)
   if (parsed != null && parsed.kind in setOf("UDHAR_GIVEN", "UDHAR_TAKEN", "REPAYMENT_IN", "REPAYMENT_OUT")) {
    voiceUdharDraft = parsed
   } else if (parsed != null) { edit = parsed; add = true }
   else android.widget.Toast.makeText(ctx, "राशि या लेन-देन समझ नहीं आया। दोबारा बोलें।", android.widget.Toast.LENGTH_LONG).show()
  }
 }
 val voicePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
  if (granted) {
   val intent = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
    putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
    putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "लेन-देन बोलें, जैसे 500 रुपये रामलाल को उधार दिया")
   }
   voiceLauncher.launch(intent)
  } else android.widget.Toast.makeText(ctx, "Voice entry के लिए Microphone अनुमति दें", android.widget.Toast.LENGTH_LONG).show()
 }
 MaterialTheme(colorScheme=premiumColors) {
  Scaffold(
   containerColor=MaterialTheme.colorScheme.background,
   topBar={ TopAppBar(
    title={Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) { Image(painter=painterResource(R.drawable.dailykhata_logo_vector),contentDescription="Daily Khata logo",modifier=Modifier.size(42.dp)); Column { Text("DailyKhata Pro",style=MaterialTheme.typography.titleLarge); Text("BUSINESS & PERSONAL ACCOUNTING",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant) } }},
    navigationIcon={
     if (page in setOf("Udhar","Ledger","Backup")) {
      IconButton(onClick={page=if(page=="Udhar"||page=="Ledger") "Khata" else "Settings"}) {
       Icon(Icons.Filled.ArrowBack,contentDescription="Back")
      }
     }
    },
    colors=TopAppBarDefaults.topAppBarColors(containerColor=MaterialTheme.colorScheme.surface,titleContentColor=MaterialTheme.colorScheme.onSurface,navigationIconContentColor=MaterialTheme.colorScheme.onSurface)
   ) },
   floatingActionButton={Column(verticalArrangement=Arrangement.spacedBy(10.dp),horizontalAlignment=Alignment.End) {
    SmallFloatingActionButton(onClick={voicePermission.launch(android.Manifest.permission.RECORD_AUDIO)},containerColor=Color(0xFF0F9D8A),contentColor=Color.White) { Text("🎙") }
    FloatingActionButton(onClick={edit=null;add=true},containerColor=MaterialTheme.colorScheme.primary,contentColor=MaterialTheme.colorScheme.onPrimary){Text("+")}
   }},
   bottomBar={NavigationBar(containerColor=MaterialTheme.colorScheme.surface,contentColor=MaterialTheme.colorScheme.onSurface){listOf("Home" to R.string.nav_home,"Transactions" to R.string.nav_transactions,"UPI Inbox" to R.string.nav_upi,"Khata" to R.string.nav_khata,"Reports" to R.string.nav_reports,"Settings" to R.string.nav_settings).forEach{(route,labelRes)->NavigationBarItem(selected=page==route,onClick={page=route},icon={ Icon(imageVector=when(route) { "Home" -> Icons.Filled.Home; "Transactions" -> Icons.Filled.ReceiptLong; "Khata" -> Icons.Filled.People; "UPI Inbox" -> Icons.Filled.Notifications; "Reports" -> Icons.Filled.Assessment; else -> Icons.Filled.Settings }, contentDescription=stringResource(labelRes)) },label={Text(stringResource(labelRes))},colors=NavigationBarItemDefaults.colors(selectedIconColor=MaterialTheme.colorScheme.primary,selectedTextColor=MaterialTheme.colorScheme.primary,indicatorColor=MaterialTheme.colorScheme.surfaceVariant))}}}
  ){pad->
   when(page) {
    "Transactions"->Transactions(rows,Modifier.padding(pad),{edit=it;add=true},{scope.launch{dao.delete(it)}})
    "Khata"->PartyManagementScreen(dao,repository,onOpenUdhar={page="Udhar"},onOpenLedger={page="Ledger"},modifier=Modifier.padding(pad))
    "Udhar"->UdharManagementScreen(dao,repository,Modifier.padding(pad))
    "Ledger"->PartyLedgerScreen(dao,Modifier.padding(pad))
    "Reports"->Reports(rows,udharRows,repaymentRows,partyRows,Modifier.padding(pad))
    "UPI Inbox"->UpiReviewScreen(dao,repository,Modifier.padding(pad))
    "Backup"->BackupRestoreScreen(repository,Modifier.padding(pad))
    "Settings"->SettingsScreen(onOpenBackup={page="Backup"},onOpenUpi={page="UPI Inbox"},onThemeChange={value->scope.launch{dao.putSetting(AppSetting("theme",value))}},onPinSaved=onPinSaved,modifier=Modifier.padding(pad))
    else->Home(rows,udharRows,repaymentRows,Modifier.padding(pad),{edit=it;add=true},{scope.launch{dao.delete(it)}},{label,amount,kind->scope.launch{dao.insert(KhataTransaction(amountPaise=amount,kind=kind,paymentMode="CASH",party="",note=label,category="CUSTOM",createdAt=System.currentTimeMillis(),fingerprint=java.util.UUID.randomUUID().toString()))}})
   }
  }
 }
 if(add) EntryDialog(edit,{add=false}){item->scope.launch{if(item.id==0L)dao.insert(item.copy(fingerprint=item.fingerprint.ifBlank { java.util.UUID.randomUUID().toString() }))else dao.update(item)};add=false}
 voiceUdharDraft?.let { draft ->
  val matchedParty = partyRows.singleOrNull { it.name.trim().equals(draft.party.trim(), ignoreCase = true) }
  val matchedOpenUdhar = if (draft.kind in setOf("REPAYMENT_IN", "REPAYMENT_OUT") && matchedParty != null) {
   val open = udharRows.filter { record ->
    record.partyId == matchedParty.id && record.kind == (if (draft.kind == "REPAYMENT_IN") "UDHAR_GIVEN" else "UDHAR_TAKEN") &&
     (record.amountPaise - repaymentRows.filter { it.udharId == record.id }.sumOf { it.amountPaise }) > 0L
   }
   open.singleOrNull()
  } else null
  AlertDialog(
   onDismissRequest = { voiceUdharDraft = null },
   title = { Text("बोला गया उधार जाँचें") },
   text = {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
     Text("राशि: ₹" + String.format(Locale.US, "%.2f", draft.amountPaise / 100.0))
     Text("ग्राहक: " + draft.party.ifBlank { "नाम नहीं पहचाना गया" })
     Text(when (draft.kind) {
      "UDHAR_GIVEN" -> "आपने ग्राहक को उधार दिया"
      "UDHAR_TAKEN" -> "आपने ग्राहक से उधार लिया"
      "REPAYMENT_IN" -> "ग्राहक ने आपको भुगतान किया"
      else -> "आपने ग्राहक को भुगतान किया"
     })
     Text(when {
      matchedParty == null -> "इस नाम का एकदम सही ग्राहक आपकी सूची में नहीं मिला। गलत खाते में एंट्री नहीं की जाएगी।"
      draft.kind in setOf("REPAYMENT_IN", "REPAYMENT_OUT") && matchedOpenUdhar == null -> "इस ग्राहक का एक ही खुला उधार रिकॉर्ड नहीं मिला। सही उधार रिकॉर्ड चुनने के लिए उधार स्क्रीन खोलें।"
      else -> "ग्राहक और संबंधित रिकॉर्ड मिल गया। सेव करने से पहले जाँच लें।"
     })
    }
   },
   confirmButton = {
    TextButton(onClick = {
     if (matchedParty == null || (draft.kind in setOf("REPAYMENT_IN", "REPAYMENT_OUT") && matchedOpenUdhar == null)) {
      voiceUdharDraft = null
      page = if (matchedParty == null) "Khata" else "Udhar"
      android.widget.Toast.makeText(ctx, "सही ग्राहक और एक खुला उधार रिकॉर्ड चुनकर ही भुगतान सेव होगा।", android.widget.Toast.LENGTH_LONG).show()
     } else {
      scope.launch {
       runCatching {
        if (draft.kind == "REPAYMENT_IN" || draft.kind == "REPAYMENT_OUT") repository.addRepayment(requireNotNull(matchedOpenUdhar).id, draft.amountPaise, "CASH", draft.note)
        else repository.addUdhar(matchedParty.id, draft.kind, draft.amountPaise, note = draft.note)
       }.onSuccess {
        voiceUdharDraft = null
        android.widget.Toast.makeText(ctx, if (draft.kind == "REPAYMENT_IN" || draft.kind == "REPAYMENT_OUT") "भुगतान उधार खाते में सेव हो गया।" else "उधार ग्राहक खाते में सेव हो गया।", android.widget.Toast.LENGTH_LONG).show()
       }.onFailure {
        android.widget.Toast.makeText(ctx, it.message ?: "रिकॉर्ड सेव नहीं हुआ।", android.widget.Toast.LENGTH_LONG).show()
       }
      }
     }
    }) { Text(if (matchedParty == null || (draft.kind == "REPAYMENT_IN" && matchedOpenUdhar == null)) "खाता खोलें" else if (draft.kind in setOf("REPAYMENT_IN", "REPAYMENT_OUT")) "भुगतान सेव करें" else "उधार सेव करें") }
   },
   dismissButton = { TextButton(onClick = { voiceUdharDraft = null }) { Text("रद्द करें") } }
  )
 }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Home(rows:List<KhataTransaction>,udharRows:List<UdharRecord>,repaymentRows:List<Repayment>,mod:Modifier,onEdit:(KhataTransaction)->Unit,onDelete:(KhataTransaction)->Unit,onQuickExpense:(String,Long,String)->Unit) {
 val context=LocalContext.current
 val prefs=remember(context){context.getSharedPreferences("dailykhata_home_tools",android.content.Context.MODE_PRIVATE)}
 var reminders by remember { mutableStateOf(prefs.getStringSet("reminders",emptySet())?.toList() ?: emptyList()) }
 var showReminderDialog by remember { mutableStateOf(false) }
 var reminderText by remember { mutableStateOf("") }
 var selectedItem by remember { mutableStateOf<String?>(null) }
 var quickAmount by remember { mutableStateOf("") }
 var quickKind by remember { mutableStateOf("EXPENSE") }
 var showQuick by remember { mutableStateOf(false) }
 var profileName by remember { mutableStateOf(prefs.getString("profile_name", "").orEmpty()) }
 var profilePhone by remember { mutableStateOf(prefs.getString("profile_phone", "").orEmpty()) }
 var showProfileDialog by remember { mutableStateOf(profileName.isBlank()) }
 var profileNameDraft by remember { mutableStateOf(profileName) }
 val reminderPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->if(granted)ReminderNotifications.show(context,reminderText)}
 val zone=java.time.ZoneId.systemDefault()
 val today=java.time.LocalDate.now(zone)
 val month=java.time.YearMonth.from(today)
 val todaySummary=KhataAnalytics.summary(KhataAnalytics.forDay(rows,today,zone))
 val monthSummary=KhataAnalytics.summary(KhataAnalytics.forMonth(rows,month,zone))
 val udharSummary=KhataAnalytics.udharBalance(udharRows,repaymentRows)
 val receivable=udharSummary.receivablePaise
 val payable=udharSummary.payablePaise
 val cashflowRows=rows+repaymentRows.mapNotNull{payment->
  val record=udharRows.firstOrNull{it.id==payment.udharId}
  if(record==null)null else KhataTransaction(amountPaise=payment.amountPaise,kind=if(record.kind=="UDHAR_GIVEN")"REPAYMENT_IN" else "REPAYMENT_OUT",paymentMode=payment.paymentMode,party="",note=payment.note,createdAt=payment.paidAt,category="REPAYMENT")
 }
 val cashBalance=MoneyMath.balance(cashflowRows.filter{it.paymentMode=="CASH"})
 val upiBalance=MoneyMath.balance(cashflowRows.filter{it.paymentMode in setOf("UPI","GOOGLE_PAY","PHONEPE","PAYTM")})
 val bankBalance=MoneyMath.balance(cashflowRows.filter{it.paymentMode=="BANK_TRANSFER"})
 val netBalance=MoneyMath.balance(cashflowRows)
 val todayNet=todaySummary.incomePaise-todaySummary.expensePaise
 val totalPaid=repaymentRows.sumOf{it.amountPaise}
 fun money(v:Long)="₹"+String.format(Locale.US,"%,.2f",v/100.0)
 val blue=Color(0xFF2456C8)
 val navy=Color(0xFF14264B)
 val muted=Color(0xFF66738A)
 @Composable fun metric(title:String,subtitle:String,value:Long,emoji:String,bg:Color,fg:Color){
  Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=bg),elevation=CardDefaults.cardElevation(1.dp)){
   Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
    Box(Modifier.size(40.dp).background(Color.White.copy(alpha=.72f),RoundedCornerShape(14.dp)),contentAlignment=Alignment.Center){Text(emoji,style=MaterialTheme.typography.titleLarge)}
    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
     Text(title,style=MaterialTheme.typography.labelLarge,color=fg)
     Text(subtitle,style=MaterialTheme.typography.labelSmall,color=fg.copy(alpha=.78f))
     Text(money(value),style=MaterialTheme.typography.titleLarge,color=fg)
    }
   }
  }
 }
 Column(mod.fillMaxSize().background(Color(0xFFF4F7FC)).verticalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(13.dp)){
  Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(24.dp),colors=CardDefaults.cardColors(containerColor=Color.White),elevation=CardDefaults.cardElevation(2.dp)){
   Column(Modifier.fillMaxWidth().padding(15.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
     Box(Modifier.size(42.dp).background(Color(0xFFEAF0FF),RoundedCornerShape(14.dp)),contentAlignment=Alignment.Center){Text("📘",style=MaterialTheme.typography.headlineSmall)}
     Column(Modifier.weight(1f)){
      Text("DailyKhata",style=MaterialTheme.typography.titleLarge,color=navy)
      Text("BUSINESS & PERSONAL ACCOUNTING",style=MaterialTheme.typography.labelSmall,color=muted)
     }
     Box(Modifier.background(Color(0xFFFFEEF0),RoundedCornerShape(12.dp)).padding(horizontal=10.dp,vertical=7.dp)){Text("PRO",style=MaterialTheme.typography.labelMedium,color=Color(0xFFCB3447))}
    }
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
     Box(Modifier.size(48.dp).background(Color(0xFFE9F1FF),RoundedCornerShape(24.dp)),contentAlignment=Alignment.Center){Text(if(profileName.isBlank()) "👤" else profileName.trim().take(1).uppercase(Locale("hi","IN")),style=MaterialTheme.typography.headlineSmall,color=blue)}
     Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
      Text(if(profileName.isBlank()) "प्रोफाइल बनाएँ" else "नमस्ते, $profileName",style=MaterialTheme.typography.titleMedium,color=navy)
      Text(if(profilePhone.isBlank()) "DailyKhata में आपका स्वागत है 👋" else "मोबाइल: $profilePhone",style=MaterialTheme.typography.bodySmall,color=muted)
     }
     TextButton(onClick={profileNameDraft=profileName;showProfileDialog=true}){Text(if(profileName.isBlank()) "बनाएँ" else "बदलें")}
     Column(Modifier.background(Color(0xFFF0F4FC),RoundedCornerShape(14.dp)).padding(horizontal=10.dp,vertical=8.dp),horizontalAlignment=Alignment.CenterHorizontally){
      Text("📅",style=MaterialTheme.typography.titleMedium)
      Text(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy",Locale("hi","IN")).format(today),style=MaterialTheme.typography.labelSmall,color=blue)
      Text(java.time.format.DateTimeFormatter.ofPattern("EEEE",Locale("hi","IN")).format(today),style=MaterialTheme.typography.labelSmall,color=muted)
     }
    }
   }
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
   Text("आज का डैशबोर्ड",style=MaterialTheme.typography.titleLarge,color=navy,modifier=Modifier.weight(1f))
   Text("LIVE • TODAY",style=MaterialTheme.typography.labelSmall,color=Color(0xFF16845B))
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
   Box(Modifier.weight(1f)){metric("आज की बिक्री","TODAY SALES",todaySummary.incomePaise,"📈",Color(0xFFE4F7EA),Color(0xFF176B3A))}
   Box(Modifier.weight(1f)){metric("आज का खर्च","TODAY EXPENSE",todaySummary.expensePaise,"💸",Color(0xFFFFE9EC),Color(0xFFAA2940))}
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
   Box(Modifier.weight(1f)){metric("शुद्ध कमाई","TODAY NET INCOME",todayNet,"💰",Color(0xFFE5F0FF),Color(0xFF2453A8))}
   Box(Modifier.weight(1f)){metric("कुल उधार","TOTAL RECEIVABLE",receivable,"👥",Color(0xFFFFF3D9),Color(0xFF93610B))}
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
   Box(Modifier.weight(1f)){metric("कुल भुगतान","TOTAL PAID",totalPaid,"🤝",Color(0xFFF0E9FF),Color(0xFF6940A6))}
   Box(Modifier.weight(1f)){metric("उपलब्ध बैलेंस","AVAILABLE BALANCE",netBalance,"🏦",Color(0xFFE2F5FA),Color(0xFF12647A))}
  }
  Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=Color.White)){
   Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
    Text("त्वरित कार्य",style=MaterialTheme.typography.titleMedium,color=navy)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
     listOf("➕" to "नया लेन-देन","👤" to "Quick Entry","🎙" to "Voice Entry").forEachIndexed{index,item->
      Card(Modifier.weight(1f).height(82.dp),shape=RoundedCornerShape(16.dp),colors=CardDefaults.cardColors(containerColor=when(index){0->Color(0xFFEAF1FF);1->Color(0xFFE7F7F0);else->Color(0xFFFFF1E5)})){
       Column(Modifier.fillMaxSize().padding(7.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
        Text(item.first,style=MaterialTheme.typography.titleLarge)
        Text(item.second,style=MaterialTheme.typography.labelSmall,color=navy)
       }
      }
     }
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
     Button(onClick={selectedItem="नया लेन-देन";quickKind="INCOME";showQuick=true},modifier=Modifier.weight(1f),colors=ButtonDefaults.buttonColors(containerColor=blue),shape=RoundedCornerShape(13.dp)){Text("+ आय जोड़ें")}
     OutlinedButton(onClick={selectedItem="खर्च";quickKind="EXPENSE";showQuick=true},modifier=Modifier.weight(1f),shape=RoundedCornerShape(13.dp)){Text("− खर्च जोड़ें")}
    }
   }
  }
  Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=Color.White)){
   Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
    Row(verticalAlignment=Alignment.CenterVertically){
     Text("बैलेंस विवरण",style=MaterialTheme.typography.titleMedium,color=navy,modifier=Modifier.weight(1f))
     Text("CASH • UPI • BANK",style=MaterialTheme.typography.labelSmall,color=muted)
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
     listOf("💵" to "Cash" to cashBalance,"📲" to "UPI" to upiBalance,"🏦" to "Bank" to bankBalance).forEach{item->
      Column(Modifier.weight(1f).background(Color(0xFFF4F7FC),RoundedCornerShape(14.dp)).padding(9.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
       Text(item.first.first+" "+item.first.second,style=MaterialTheme.typography.labelMedium,color=muted)
       Text(money(item.second),style=MaterialTheme.typography.titleSmall,color=navy)
      }
     }
    }
    Text("उधार शेष • लेना है: "+money(receivable)+"   देना है: "+money(payable),style=MaterialTheme.typography.bodySmall,color=muted)
   }
  }
  Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=Color.White)){
   Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
    Row(verticalAlignment=Alignment.CenterVertically){
     Text("आज और इस महीने का हिसाब",style=MaterialTheme.typography.titleMedium,color=navy,modifier=Modifier.weight(1f))
     Text("📊",style=MaterialTheme.typography.titleMedium)
    }
    Text("आज • आय "+money(todaySummary.incomePaise)+"   खर्च "+money(todaySummary.expensePaise),style=MaterialTheme.typography.bodyMedium,color=muted)
    Divider(color=Color(0xFFE8EDF5))
    Text("इस महीने • "+month.toString(),style=MaterialTheme.typography.labelLarge,color=blue)
    Text("आय "+money(monthSummary.incomePaise)+"   खर्च "+money(monthSummary.expensePaise),style=MaterialTheme.typography.bodyMedium,color=muted)
   }
  }
  Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=Color.White)){
   Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
    Row(verticalAlignment=Alignment.CenterVertically){
     Text("मेरे काम / रिमाइंडर",style=MaterialTheme.typography.titleMedium,color=navy,modifier=Modifier.weight(1f))
     TextButton(onClick={showReminderDialog=true}){Text("+ जोड़ें")}
    }
    if(reminders.isEmpty())Text("यहाँ अपने जरूरी काम और भुगतान की याद रखें।",style=MaterialTheme.typography.bodySmall,color=muted)
    reminders.take(3).forEach{Text("• $it",style=MaterialTheme.typography.bodyMedium,color=navy)}
   }
  }
  Row(verticalAlignment=Alignment.CenterVertically){
   Text("आज के लेन-देन",style=MaterialTheme.typography.titleLarge,color=navy,modifier=Modifier.weight(1f))
   Text("RECENT",style=MaterialTheme.typography.labelSmall,color=blue)
  }
  Card(Modifier.fillMaxWidth().heightIn(min=120.dp,max=420.dp),shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=Color.White)){
   Transactions(rows.take(150),Modifier.fillMaxWidth(),onEdit,onDelete)
  }
 }
 if(showQuick && selectedItem!=null){
  AlertDialog(onDismissRequest={showQuick=false;selectedItem=null},title={Text(if(quickKind=="EXPENSE")"खर्च की रकम" else "आय की रकम")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text(selectedItem.orEmpty())
   Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
    FilterChip(selected=quickKind=="INCOME",onClick={quickKind="INCOME"},label={Text("आय")})
    FilterChip(selected=quickKind=="EXPENSE",onClick={quickKind="EXPENSE"},label={Text("खर्च")})
   }
   OutlinedTextField(value=quickAmount,onValueChange={quickAmount=it},label={Text("रकम ₹")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
  }},confirmButton={TextButton(onClick={
   val amount=MoneyInput.parsePaise(quickAmount)
   if(amount!=null&&amount>0L){onQuickExpense(selectedItem?:"लेन-देन",amount,quickKind);quickAmount="";showQuick=false;selectedItem=null}
  }){Text("सेव करें")}},dismissButton={TextButton(onClick={showQuick=false;selectedItem=null}){Text("रद्द करें")}})
 }
 if(showProfileDialog){
  AlertDialog(
   onDismissRequest={if(profileName.isNotBlank())showProfileDialog=false},
   title={Text("आपकी प्रोफाइल")},
   text={Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
    Text("अपना नाम दर्ज करें। यह नाम आपके DailyKhata डैशबोर्ड पर दिखेगा।")
    OutlinedTextField(value=profileNameDraft,onValueChange={profileNameDraft=it},label={Text("आपका नाम")},singleLine=true)
    Text("मोबाइल OTP लॉगिन इस बिल्ड में अभी सक्रिय नहीं है।",style=MaterialTheme.typography.bodySmall,color=Color(0xFFAA2940))
   }},
   confirmButton={TextButton(onClick={
    val clean=profileNameDraft.trim()
    if(clean.isNotBlank()){
     profileName=clean
     prefs.edit().putString("profile_name",clean).apply()
     showProfileDialog=false
    }
   },enabled=profileNameDraft.isNotBlank()){Text("प्रोफाइल सेव करें")}},
   dismissButton={if(profileName.isNotBlank())TextButton(onClick={showProfileDialog=false}){Text("बाद में")}}
  )
 }
 if(showReminderDialog){
  AlertDialog(onDismissRequest={showReminderDialog=false},title={Text("नया रिमाइंडर")},text={OutlinedTextField(value=reminderText,onValueChange={reminderText=it},label={Text("काम / रिमाइंडर")})},confirmButton={TextButton(onClick={
   if(reminderText.isNotBlank()){
    reminders=reminders+reminderText.trim()
    prefs.edit().putStringSet("reminders",reminders.toSet()).apply()
    if(android.os.Build.VERSION.SDK_INT>=33&&context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)reminderPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS) else ReminderNotifications.show(context,reminderText.trim())
   }
   reminderText="";showReminderDialog=false
  }){Text("जोड़ें")}},dismissButton={TextButton(onClick={showReminderDialog=false}){Text("रद्द करें")}})
 }
}
@Composable fun Transactions(rows:List<KhataTransaction>,mod:Modifier,onEdit:(KhataTransaction)->Unit,onDelete:(KhataTransaction)->Unit) {
 LazyColumn(mod){items(rows,key={it.id}){x->Card(Modifier.fillMaxWidth().padding(4.dp)){Row(Modifier.padding(8.dp)){Column(Modifier.weight(1f)){Text(x.party.ifBlank{x.kind});Text(x.note);Text(SimpleDateFormat("dd-MM-yyyy",Locale.getDefault()).format(Date(x.createdAt)))};Text("₹"+x.amountPaise/100.0);TextButton(onClick={onEdit(x)}){Text(stringResource(R.string.edit))};TextButton(onClick={onDelete(x)}){Text(stringResource(R.string.delete))}}}}}
}
@Composable fun Ledger(rows:List<KhataTransaction>,mod:Modifier) {
 Column(mod.padding(14.dp)){Text(stringResource(R.string.party_ledger),style=MaterialTheme.typography.headlineSmall);val grouped=rows.filter{it.party.isNotBlank()}.groupBy{it.party};LazyColumn{items(grouped.keys.toList()){p->ListItem(headlineContent={Text(p)},supportingContent={Text(stringResource(R.string.transactions_count,grouped[p]!!.size))},trailingContent={Text("₹"+MoneyMath.balance(grouped[p]!!)/100.0)})}}}
}
@Composable fun Reports(rows:List<KhataTransaction>,udharRows:List<UdharRecord>,repaymentRows:List<Repayment>,parties:List<Party>,mod:Modifier) {
 val zone=java.time.ZoneId.systemDefault()
 val today=java.time.LocalDate.now(zone)
 val month=java.time.YearMonth.from(today)
 fun reportDay(timestamp:Long)=java.time.Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
 val dayUdhar=udharRows.filter { reportDay(it.createdAt)==today }
 val monthUdhar=udharRows.filter { java.time.YearMonth.from(reportDay(it.createdAt))==month }
 val dayPayments=repaymentRows.filter { reportDay(it.paidAt)==today }
 val monthPayments=repaymentRows.filter { java.time.YearMonth.from(reportDay(it.paidAt))==month }
 fun repaymentTotal(payments:List<Repayment>,kind:String):Long=payments.filter { payment -> udharRows.any { it.id==payment.udharId && it.kind==kind } }.fold(0L) { total,payment -> Math.addExact(total,payment.amountPaise) }
 val daily=KhataAnalytics.summary(KhataAnalytics.forDay(rows,today,zone)).copy(
  udharGivenPaise=dayUdhar.filter { it.kind=="UDHAR_GIVEN" }.fold(0L) { total,item -> Math.addExact(total,item.amountPaise) },
  udharTakenPaise=dayUdhar.filter { it.kind=="UDHAR_TAKEN" }.fold(0L) { total,item -> Math.addExact(total,item.amountPaise) },
  recoveredPaise=repaymentTotal(dayPayments,"UDHAR_GIVEN"),
  paidPaise=repaymentTotal(dayPayments,"UDHAR_TAKEN")
 )
 val monthly=KhataAnalytics.summary(KhataAnalytics.forMonth(rows,month,zone)).copy(
  udharGivenPaise=monthUdhar.filter { it.kind=="UDHAR_GIVEN" }.fold(0L) { total,item -> Math.addExact(total,item.amountPaise) },
  udharTakenPaise=monthUdhar.filter { it.kind=="UDHAR_TAKEN" }.fold(0L) { total,item -> Math.addExact(total,item.amountPaise) },
  recoveredPaise=repaymentTotal(monthPayments,"UDHAR_GIVEN"),
  paidPaise=repaymentTotal(monthPayments,"UDHAR_TAKEN")
 )
 val context=LocalContext.current
 val partyNames=parties.associate { it.id to it.name }
 val exportRows=buildList {
  addAll(rows)
  udharRows.forEach { record -> add(KhataTransaction(id=record.id,amountPaise=record.amountPaise,kind=record.kind,paymentMode="UDHAR",party=partyNames[record.partyId] ?: "Party #"+record.partyId,note=record.note,createdAt=record.createdAt,category="UDHAR")) }
  repaymentRows.forEach { payment ->
   val record=udharRows.firstOrNull { it.id==payment.udharId }
   if(record!=null) add(KhataTransaction(id=payment.id,amountPaise=payment.amountPaise,kind=if(record.kind=="UDHAR_GIVEN") "REPAYMENT_IN" else "REPAYMENT_OUT",paymentMode=payment.paymentMode,party=partyNames[record.partyId] ?: "Party #"+record.partyId,note=payment.note,createdAt=payment.paidAt,category="REPAYMENT"))
  }
 }
 val outstanding=KhataAnalytics.udharBalance(udharRows,repaymentRows)
 val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
  if (uri != null) runCatching { ReportExport.writeCsv(context, uri, exportRows) }
   .onFailure { android.widget.Toast.makeText(context, it.message ?: "CSV export failed", android.widget.Toast.LENGTH_LONG).show() }
 }
 val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
  if (uri != null) runCatching { ReportExport.writePdf(context, uri, exportRows) }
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
  Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) { Text("कुल उधार स्थिति",style=MaterialTheme.typography.titleMedium); Text("आपको प्राप्त होना: ₹" + "%.2f".format(outstanding.receivablePaise/100.0)); Text("आपको भुगतान करना: ₹" + "%.2f".format(outstanding.payablePaise/100.0)); Text("कुल वसूली: ₹" + "%.2f".format(outstanding.recoveredPaise/100.0) + " • कुल भुगतान: ₹" + "%.2f".format(outstanding.paidPaise/100.0)) } }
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
    KhataAnalytics.forDateRange(exportRows,java.time.LocalDate.parse(startText.trim()),java.time.LocalDate.parse(endText.trim()),zone)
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
  KhataAnalytics.categoryTotals(exportRows).forEach { (category,total) -> ListItem(headlineContent={Text(category)},trailingContent={Text("₹"+ "%.2f".format(total/100.0))}) }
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
 AlertDialog(onDismissRequest=dismiss,title={Text(stringResource(R.string.transaction))},text={Column(verticalArrangement=Arrangement.spacedBy(6.dp)){OutlinedTextField(amount,{amount=it},label={Text(stringResource(R.string.amount))},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal));OutlinedTextField(party,{party=it},label={Text(stringResource(R.string.party))});OutlinedTextField(note,{note=it},label={Text(stringResource(R.string.description))});OutlinedTextField(category,{category=it},label={Text(stringResource(R.string.category))});kinds.forEach{FilterChip(selected=kind==it,onClick={kind=it},label={Text(it)})};Row(Modifier.horizontalScroll(rememberScrollState())){listOf("CASH" to "Cash","UPI" to "UPI","GOOGLE_PAY" to "Google Pay","PHONEPE" to "PhonePe","PAYTM" to "Paytm","BANK_TRANSFER" to "Bank Transfer","OTHER" to "Other").forEach{(value,label)->FilterChip(selected=mode==value,onClick={mode=value},label={Text(label)})}}}},
 confirmButton={TextButton(onClick={val v=MoneyInput.parsePaise(amount);if(v!=null&&v>0)save(KhataTransaction(id=old?.id?:0,amountPaise=v,kind=kind,paymentMode=mode,party=party.trim(),note=note.trim(),category=category.trim().ifBlank { "OTHER" },createdAt=old?.createdAt?:System.currentTimeMillis(),fingerprint=old?.fingerprint.orEmpty()))}){Text(stringResource(R.string.save))}},
 dismissButton={TextButton(onClick=dismiss){Text(stringResource(R.string.cancel))}})
}
