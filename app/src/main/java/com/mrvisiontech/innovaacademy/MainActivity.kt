package com.mrvisiontech.innovaacademy

import android.os.Bundle
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import android.util.Base64
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { Academy() } }
 private val prefs by lazy { getSharedPreferences("academy_config", MODE_PRIVATE) }
 @Composable fun Academy() {
  var bn by rememberSaveable { mutableStateOf(prefs.getBoolean("bn",true)) }; var theme by rememberSaveable { mutableStateOf(prefs.getString("theme","System") ?: "System") }; var demoPicker by remember { mutableStateOf(false) }; var config by rememberSaveable { mutableStateOf(false) }; var showPassword by remember { mutableStateOf(false) }; var about by remember { mutableStateOf(false) }; var role by remember { mutableStateOf("") }; var demo by remember { mutableStateOf(false) }
  var endpoint by remember { mutableStateOf(prefs.getString("endpoint", "").orEmpty()) }; var key by remember { mutableStateOf(prefs.getString("key", "").orEmpty()) }; var email by remember { mutableStateOf("") }; var password by remember { mutableStateOf("") }; var error by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }; var selected by remember { mutableStateOf("") }
  var accessToken by remember { mutableStateOf("") }
  var confirmExit by remember { mutableStateOf(false) }
  var tab by rememberSaveable { mutableStateOf("Home") }
  BackHandler { when { about -> about=false; selected.isNotEmpty() -> selected=""; config -> config=false; tab!="Home" -> tab="Home"; else -> confirmExit=true } }
  fun tr(a:String,b:String)=if(bn) a else b
  LaunchedEffect(bn,theme){prefs.edit().putBoolean("bn",bn).putString("theme",theme).apply()}
  fun label(m:String)=if(!bn)m else mapOf("Home" to "হোম","Modules" to "মডিউল","Notices" to "বিজ্ঞপ্তি","Profile" to "প্রোফাইল","Class routine" to "ক্লাস রুটিন","Attendance" to "উপস্থিতি","Homework" to "বাড়ির কাজ","Study materials" to "পাঠ্যসামগ্রী","Document library" to "ডকুমেন্ট লাইব্রেরি","Results" to "ফলাফল","Online MCQ" to "অনলাইন পরীক্ষা","Fees" to "ফি","My batches" to "আমার ব্যাচ","My children" to "আমার সন্তান","Attendance entry" to "উপস্থিতি নথিভুক্ত","Marks entry" to "নম্বর এন্ট্রি","Teacher feedback" to "শিক্ষকের মতামত","Admissions" to "ভর্তি","Students" to "ছাত্রছাত্রী","Teachers" to "শিক্ষক","Guardians" to "অভিভাবক","Classes" to "শ্রেণি","Subjects" to "বিষয়","Batches" to "ব্যাচ","Reports" to "রিপোর্ট","ID cards" to "পরিচয়পত্র","Accounts" to "অ্যাকাউন্ট","Exams" to "পরীক্ষা","admin" to "প্রশাসক","student" to "ছাত্র","teacher" to "শিক্ষক","guardian" to "অভিভাবক")[m] ?: m
  val menus = mapOf("student" to listOf("Class routine","Attendance","Homework","Study materials","Document library","Results","Online MCQ","Fees"),"teacher" to listOf("Class routine","My batches","Attendance entry","Homework","Marks entry","Online MCQ","Study materials","Document library"),"guardian" to listOf("Class routine","My children","Attendance","Results","Online MCQ","Fees","Homework","Study materials","Document library","Teacher feedback"),"admin" to listOf("Class routine","Admissions","Students","Teachers","Guardians","Classes","Subjects","Batches","Attendance entry","Attendance","Fees","Homework","Study materials","Document library","Reports","ID cards","Notices","Accounts","Exams","Online MCQ"))
  val dark = theme=="Dark" || (theme=="System" && isSystemInDarkTheme())
  val view=LocalView.current
  SideEffect { WindowCompat.getInsetsController(window,view).isAppearanceLightStatusBars=!dark; WindowCompat.getInsetsController(window,view).isAppearanceLightNavigationBars=!dark }
  MaterialTheme(colorScheme=if(dark) darkColorScheme(primary=Color(0xFF83D9BC),primaryContainer=Color(0xFF00513E),onPrimaryContainer=Color(0xFFB5F5DB),secondaryContainer=Color(0xFF234D40)) else lightColorScheme(primary=Color(0xFF006B54),primaryContainer=Color(0xFFD1F5E5),onPrimaryContainer=Color(0xFF00382B),secondaryContainer=Color(0xFFE0F2E9),background=Color(0xFFF7FAF8),surface=Color(0xFFF7FAF8))) {
   Surface(modifier=Modifier.fillMaxSize()) { Column(Modifier.safeDrawingPadding()) {
    key(role,selected,tab) { Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal=16.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){ Text("INNOVA ACADEMY",style=MaterialTheme.typography.titleLarge); TextButton(onClick={bn=!bn}){Text(if(bn) "EN" else "বাংলা")} }
    if(role.isEmpty()) Text("Learn Today, Lead Tomorrow",style=MaterialTheme.typography.bodyMedium)
    if(role.isEmpty() && config || tab=="Profile") Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) { listOf("System","Light","Dark").forEach { t -> FilterChip(selected=theme==t,onClick={theme=t},label={Text(t)}) } }
    if(confirmExit) AlertDialog(onDismissRequest={confirmExit=false},title={Text(tr("অ্যাপ বন্ধ করবেন?","Exit app?"))},confirmButton={TextButton(onClick={finish()}){Text("OK")}},dismissButton={TextButton(onClick={confirmExit=false}){Text(tr("বাতিল","Cancel"))}})
    if(about) AlertDialog(onDismissRequest={about=false},title={Text("INNOVA ACADEMY")},text={Text("Version 1.2.9\nDeveloped by MR VisionTech\nCoaching Management & Learning Platform")},confirmButton={TextButton(onClick={about=false}){Text("OK")}})
    if(role.isEmpty()) {
     Column(Modifier.fillMaxWidth().padding(vertical=12.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
      Box(Modifier.size(72.dp).background(Brush.linearGradient(listOf(Color(0xFF006B54),Color(0xFF159D86))),RoundedCornerShape(22.dp)),contentAlignment=Alignment.Center){Icon(Icons.Filled.School,null,tint=Color.White,modifier=Modifier.size(40.dp))}
      Text(tr("স্বাগতম","Welcome back"),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
      Text(tr("আপনার অ্যাকাউন্টে প্রবেশ করুন","Sign in to your academy account"),style=MaterialTheme.typography.bodyMedium)
     }
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){TextButton(onClick={config=!config}){Icon(Icons.Filled.Settings,null,modifier=Modifier.size(18.dp));Spacer(Modifier.width(6.dp));Text(if(config) tr("সেটিংস বন্ধ করুন","Hide setup") else tr("সার্ভার সেটআপ","Server setup"))}}
     if(config) {
     OutlinedTextField(endpoint,{endpoint=it},label={Text("Supabase project URL")},singleLine=true,modifier=Modifier.fillMaxWidth())
     OutlinedTextField(key,{key=it},label={Text("Publishable / anon key")},singleLine=true,modifier=Modifier.fillMaxWidth())
     TextButton(onClick={if(Regex("https://[a-zA-Z0-9-]+\\.supabase\\.co").matches(endpoint.trim().trimEnd('/')) && validPublicKey(key.trim())){prefs.edit().putString("endpoint",endpoint.trim().trimEnd('/')).putString("key",key.trim()).apply();config=false}else error="Invalid server configuration"}){Text("Save configuration")}
     }
     OutlinedTextField(email,{email=it},label={Text(tr("ইমেইল","Email"))},leadingIcon={Icon(Icons.Filled.Email,null)},singleLine=true,modifier=Modifier.fillMaxWidth())
     OutlinedTextField(password,{password=it},label={Text(tr("পাসওয়ার্ড","Password"))},leadingIcon={Icon(Icons.Filled.Lock,null)},visualTransformation=if(showPassword) VisualTransformation.None else PasswordVisualTransformation(),trailingIcon={IconButton(onClick={showPassword=!showPassword}){Icon(if(showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,if(showPassword) "Hide password" else "Show password")}},singleLine=true,modifier=Modifier.fillMaxWidth())
     Button(enabled=!busy && email.isNotBlank() && password.isNotBlank() && endpoint.isNotBlank() && key.isNotBlank(),onClick={busy=true;error="";val host=endpoint.trim().trimEnd('/');val api=key.trim();val e=email.trim();val p=password;thread { try {
      require(Regex("https://[a-zA-Z0-9-]+\\.supabase\\.co").matches(host)); require(validPublicKey(api))
      val auth=request("$host/auth/v1/token?grant_type=password",api,null,JSONObject().put("email",e).put("password",p).toString())
      val token=JSONObject(auth).getString("access_token")
      val uid=java.util.UUID.fromString(JSONObject(auth).getJSONObject("user").getString("id")).toString()
      val profile=org.json.JSONArray(request("$host/rest/v1/profiles?select=role,active&active=eq.true&id=eq.$uid",api,token,null)).getJSONObject(0).getString("role")
      require(profile in menus.keys); runOnUiThread {prefs.edit().putString("endpoint",host).putString("key",api).apply();accessToken=token;role=profile;demo=false;password="";busy=false}
     } catch(ex:Exception){runOnUiThread{error="Login failed. Check configuration, credentials and assigned profile.";busy=false}} }},modifier=Modifier.fillMaxWidth()){Text(if(busy) "Connecting…" else tr("লগইন","Sign in"))}
     TextButton(enabled=!busy && email.isNotBlank(),onClick={busy=true;val host=endpoint.trim().trimEnd('/');val api=key.trim();val e=email.trim();thread {try {require(Regex("https://[a-zA-Z0-9-]+\\.supabase\\.co").matches(host));request("$host/auth/v1/recover",api,null,JSONObject().put("email",e).toString());runOnUiThread{error="If the account exists, check your email for reset instructions.";busy=false}}catch(ex:Exception){runOnUiThread{error="Reset request failed. Check server settings.";busy=false}}}}){Text(tr("পাসওয়ার্ড ভুলে গেছেন?","Forgot password?"))}
     if(error.isNotEmpty()) Text(error,color=MaterialTheme.colorScheme.error)
     HorizontalDivider()
     OutlinedButton(enabled=!busy,onClick={demoPicker=true},modifier=Modifier.fillMaxWidth()){Icon(Icons.Filled.PlayArrow,null);Text(tr("নমুনা মোড","Explore demo"))}
     if(demoPicker) AlertDialog(onDismissRequest={demoPicker=false},title={Text(tr("নমুনা অ্যাকাউন্ট","Demo account"))},text={Column {Text(tr("বাস্তব তথ্য নয়","No real data"));menus.keys.forEach { r -> TextButton(onClick={demoPicker=false;role=r;demo=true;password=""},modifier=Modifier.fillMaxWidth()){Text(r.replaceFirstChar{it.uppercase()})} }}},confirmButton={TextButton(onClick={demoPicker=false}){Text(tr("বাতিল","Cancel"))}})

    } else {
     if(selected.isEmpty() && tab!="Profile" && tab!="Notices") {
     Text(if(tab=="Home") label(role).replaceFirstChar{it.uppercase()}+tr(" ড্যাশবোর্ড"," Dashboard") else tr("সকল মডিউল","All modules"),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
     if(tab=="Home") {
      Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF005B48),Color(0xFF128A75))),RoundedCornerShape(20.dp)).padding(18.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
       Icon(moduleIcon(when(role){"admin"->"Accounts";"teacher"->"Teachers";"guardian"->"Guardians";else->"Students"}),null,tint=Color.White,modifier=Modifier.size(32.dp))
       Text(tr("স্বাগতম","Welcome back"),color=Color.White,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
       Text(if(demo) tr("নমুনা মোড • বাস্তব তথ্য নয়","Demo mode • No real data") else email,color=Color.White)
      }
      if(demo) { val stats=when(role){"admin"->listOf("Students" to "248","Teachers" to "12","Attendance" to "94%","Collection" to "₹1,24,000");"teacher"->listOf("Batches" to "3","Classes today" to "2");"guardian"->listOf("Children" to "1","Attendance" to "94%");else->listOf("Attendance" to "94%","Homework due" to "2")}; stats.chunked(2).forEach { pair -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){pair.forEach { (label,value) -> OutlinedCard(Modifier.weight(1f)){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){Icon(moduleIcon(label),null,tint=MaterialTheme.colorScheme.primary);Text(value,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text(label,style=MaterialTheme.typography.labelMedium)}}} } }; Text("Illustrative sample figures",style=MaterialTheme.typography.labelSmall) }
      Text(tr("দ্রুত কাজ","Quick actions"),style=MaterialTheme.typography.titleMedium)
     }
     val quick=when(role){"admin"->listOf("Admissions","Attendance entry","Fees","Notices","Exams","Reports");"teacher"->listOf("Class routine","Attendance entry","Homework","Marks entry");"guardian"->listOf("Attendance","Results","Fees","Homework");else->listOf("Class routine","Homework","Results","Online MCQ")}
     val visible=if(tab=="Home") quick else menus[role].orEmpty()
     visible.chunked(2).forEach { pair -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) { pair.forEach { m -> OutlinedCard(onClick={selected=m},modifier=Modifier.weight(1f).heightIn(min=72.dp)){Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){Icon(moduleIcon(m),null,tint=MaterialTheme.colorScheme.primary,modifier=Modifier.size(26.dp));Text(label(m),style=MaterialTheme.typography.bodyMedium,modifier=Modifier.weight(1f))}} }; if(pair.size==1) Spacer(Modifier.weight(1f)) } }
     if(tab=="Home") OutlinedButton(onClick={tab="Modules"},modifier=Modifier.fillMaxWidth()){Text(tr("সকল মডিউল দেখুন","View all modules"))}

     }
     if(selected.isNotEmpty()) TextButton(onClick={selected=""}){Text(tr("‹ ড্যাশবোর্ডে ফিরুন","‹ Back to dashboard"))}
     if(role=="admin" && selected=="Accounts") AccountPanel(demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(role=="admin" && selected in listOf("Admissions","Students")) AdmissionPanel(demo,selected=="Admissions",{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(role=="admin" && selected in listOf("Teachers","Guardians")) key(selected) { DirectoryPanel(selected=="Teachers",demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) } }
     else if(role=="admin" && selected in listOf("Classes","Subjects","Batches")) key(selected) { AcademicPanel(selected,demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) } }
     else if(selected in listOf("Attendance","Attendance entry")) key(selected) { AttendancePanel(selected=="Attendance entry",demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) } }
     else if((role=="teacher" && selected=="My batches") || (role=="guardian" && selected=="My children")) LinkedPanel(role=="guardian",demo,bn) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected=="Class routine") RoutinePanel(role=="admin",demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(role=="admin" && selected=="ID cards") IdCardPanel(demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected=="Document library") MaterialsPanel(role,demo,endpoint,key,accessToken) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected=="Notices") NoticePanel(role,demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected=="Online MCQ") McqPanel(role,demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected in listOf("Exams","Marks entry","Results")) ExamPanel(role,demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(role=="admin" && selected=="Reports") ReportsPanel(demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected=="Fees") FeesPanel(role=="admin",demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     else if(selected in listOf("Homework","Study materials")) key(selected) { ClassroomPanel(selected,role,demo,{selected=""}) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) } }
     else if(selected.isNotEmpty()) AlertDialog(onDismissRequest={selected=""},title={Text(selected)},text={Text(tr("এই মডিউল পরবর্তী সংস্করণে যুক্ত হবে।","This module is planned for a later release."))},confirmButton={TextButton(onClick={selected=""}){Text("OK")}})
     if(selected.isEmpty() && tab=="Notices") NoticePanel(role,demo) { path,body -> request(endpoint.trim().trimEnd('/')+path,key.trim(),accessToken,body) }
     if(selected.isEmpty() && tab=="Profile") { Text(tr("প্রোফাইল ও সেটিংস","Profile & settings"),style=MaterialTheme.typography.headlineSmall); OutlinedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){Icon(Icons.Filled.AccountCircle,null,modifier=Modifier.size(48.dp));Text(if(demo) tr("নমুনা অ্যাকাউন্ট","Demo account") else email);Text(label(role))}}; Text(tr("ভাষা","Language")); Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){FilterChip(bn,{bn=true},{Text("বাংলা")});FilterChip(!bn,{bn=false},{Text("English")})}; Text(tr("নিরাপত্তা","Security")); Text(tr("পাসওয়ার্ড রিসেট করতে লগ আউট করে Forgot password ব্যবহার করুন।","To reset your password, sign out and use Forgot password.")); OutlinedButton(onClick={role="";selected="";demo=false;password="";accessToken="";tab="Home"}){Text(tr("লগ আউট","Sign out"))}
     }
    }; if(role.isEmpty() || tab=="Profile") { HorizontalDivider();TextButton(onClick={about=true}){Text("About • MR VisionTech • v1.2.9")} }
   } }
   if(role.isNotEmpty() && selected.isEmpty()) NavigationBar { listOf("Home","Modules","Notices","Profile").forEach { item -> NavigationBarItem(selected=tab==item,onClick={tab=item},icon={Icon(moduleIcon(item),null)},label={Text(label(item))}) } }
   } }
  }
 }
 private fun moduleIcon(m:String):ImageVector=when(m){
 "Home"->Icons.Filled.Home; "Modules"->Icons.Filled.Apps; "Profile"->Icons.Filled.AccountCircle; "Notices"->Icons.Filled.Notifications
 "Fees","Collection"->Icons.Filled.AccountBalanceWallet; "Attendance","Attendance entry"->Icons.Filled.CheckCircle; "Class routine","Classes today"->Icons.Filled.DateRange
 "Homework","Homework due","Study materials"->Icons.Filled.Book; "Document library"->Icons.Filled.Folder; "Results","Reports","Marks entry"->Icons.Filled.BarChart
 "Students"->Icons.Filled.School; "Teachers","Guardians","Children","My children","Batches","My batches"->Icons.Filled.Group
 "Admissions"->Icons.Filled.PersonAdd; "Accounts"->Icons.Filled.ManageAccounts; "ID cards"->Icons.Filled.Badge; "Exams","Online MCQ"->Icons.Filled.Quiz
 "Classes","Subjects"->Icons.Filled.Class; else->Icons.Filled.Info }

 private fun validPublicKey(key:String):Boolean {
  if(key.startsWith("sb_publishable_")) return true
  return runCatching { JSONObject(String(Base64.decode(key.split(".")[1],Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)).optString("role")=="anon" }.getOrDefault(false)
 }
 internal fun request(url:String,key:String,token:String?,body:String?,method:String="POST"):String {
  require(validPublicKey(key)) { "Only public API keys are allowed" }
  val target=URL(url)
  require(target.protocol=="https" && target.host.matches(Regex("[a-zA-Z0-9-]+\\.supabase\\.co")) && target.userInfo==null && target.port==-1)
  val c=target.openConnection() as HttpsURLConnection
  try { c.instanceFollowRedirects=false;c.connectTimeout=15000;c.readTimeout=15000;c.setRequestProperty("apikey",key);if(token!=null)c.setRequestProperty("Authorization","Bearer $token");if(body!=null){c.requestMethod=method;c.doOutput=true;c.setRequestProperty("Content-Type","application/json");c.outputStream.use{it.write(body.toByteArray())}};check(c.responseCode in 200..299);return c.inputStream.bufferedReader().use{it.readText()} } finally {c.disconnect()}
 }
}
