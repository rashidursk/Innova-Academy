package com.mrvisiontech.innovaacademy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal data class DashboardPalette(val name:String,val bn:String,val primary:Color,val light:Color,val dark:Color,val end:Color)
internal val dashboardPalettes=listOf(
 DashboardPalette("Innova","ইনোভা",Color(0xFF073B78),Color(0xFFDCEEFF),Color(0xFF9CCFFF),Color(0xFF087EA4)),
 DashboardPalette("Emerald","এমেরাল্ড",Color(0xFF006B54),Color(0xFFD1F5E5),Color(0xFF83D9BC),Color(0xFF128A75)),
 DashboardPalette("Ocean","ওশান",Color(0xFF075985),Color(0xFFD5EDFF),Color(0xFF91D1FF),Color(0xFF087EA4)),
 DashboardPalette("Royal","রয়্যাল",Color(0xFF6941A5),Color(0xFFEDE0FF),Color(0xFFD5BCFF),Color(0xFF8755C4)),
 DashboardPalette("Sunset","সানসেট",Color(0xFF9A4C08),Color(0xFFFFE4C9),Color(0xFFFFBA82),Color(0xFFB45309))
)
@Composable internal fun DashboardPreferencesPanel(bn:Boolean,palette:String,onPalette:(String)->Unit,layout:String,onLayout:(String)->Unit,theme:String,onTheme:(String)->Unit,activity:Boolean,onActivity:(Boolean)->Unit,welcome:Boolean,onWelcome:(Boolean)->Unit,options:List<String>,quick:List<String>,onQuick:(List<String>)->Unit,label:(String)->String,onReset:()->Unit){
 fun tr(b:String,e:String)=if(bn)b else e
 OutlinedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
  Text(tr("ড্যাশবোর্ড সাজান","Customize Dashboard"),style=MaterialTheme.typography.titleLarge)
  Text(tr("রঙ নির্বাচন","Color Palette"),style=MaterialTheme.typography.titleMedium)
  dashboardPalettes.chunked(2).forEach { pair -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) { pair.forEach { p -> FilterChip(selected=palette==p.name,onClick={onPalette(p.name)},label={Text(if(bn)p.bn else p.name)},leadingIcon={Box(Modifier.size(16.dp).background(p.primary,RoundedCornerShape(5.dp)))},modifier=Modifier.weight(1f)) } } }
  Text(tr("অ্যাপ থিম","Appearance"))
  Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("System","Light","Dark").forEach { t -> FilterChip(theme==t,{onTheme(t)},{Text(if(bn) when(t){"System"->"সিস্টেম";"Light"->"লাইট";else->"ডার্ক"} else t)}) }}
  Text(tr("ড্যাশবোর্ড বিন্যাস","Dashboard Layout"))
  Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("Compact","Comfortable").forEach { l -> FilterChip(layout==l,{onLayout(l)},{Text(if(bn) if(l=="Compact") "কমপ্যাক্ট" else "প্রশস্ত" else l)}) }}
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(tr("স্বাগত কার্ড","Welcome Card"),Modifier.weight(1f));Switch(welcome,onWelcome)}
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(tr("অ্যাক্টিভিটি সেন্টার","Activity Center"),Modifier.weight(1f));Switch(activity,onActivity)}
  HorizontalDivider()
  Text(tr("দ্রুত কাজ (সর্বোচ্চ ৮টি)","Quick Actions (Up to 8)"),style=MaterialTheme.typography.titleMedium)
  var expanded by remember { mutableStateOf(false) }
 TextButton(onClick={expanded=!expanded}){Text(if(expanded) tr("বন্ধ করুন","Hide Selection") else tr("দ্রুত কাজ নির্বাচন","Select Quick Actions")+" (${quick.size}/8)")}
 if(expanded) options.chunked(2).forEach { pair -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){pair.forEach { m -> FilterChip(selected=m in quick,onClick={onQuick(if(m in quick) quick-m else (quick+m).distinct().take(8))},enabled=m in quick || quick.size<8,label={Text(label(m))},modifier=Modifier.weight(1f)) };if(pair.size==1) Spacer(Modifier.weight(1f))} }
  Text(tr("এই ফোনে পছন্দ সংরক্ষিত হবে।","Preferences are saved on this device."),style=MaterialTheme.typography.labelSmall)
  OutlinedButton(onClick=onReset,modifier=Modifier.fillMaxWidth()){Text(tr("ডিফল্ট সেটিংস ফিরিয়ে আনুন","Reset Dashboard Preferences"))}
 } }
}

@Composable internal fun SettingsSection(title:String,icon:androidx.compose.ui.graphics.vector.ImageVector,content:@Composable ()->Unit){
 var expanded by remember { mutableStateOf(false) }
 OutlinedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(8.dp)) {
  TextButton(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth()) { Icon(icon,null); Spacer(Modifier.width(12.dp)); Text(title,Modifier.weight(1f)); Text(if(expanded) "−" else "+") }
  if(expanded) content()
 } }
}
