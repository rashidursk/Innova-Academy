package com.mrvisiontech.innovaacademy

import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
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
 DashboardPalette("Royal Blue","রয়্যাল ব্লু",Color(0xFF1246A0),Color(0xFFEAF1FF),Color(0xFFAEC6FF),Color(0xFF215DB9)),
 DashboardPalette("Emerald Green","এমেরাল্ড গ্রিন",Color(0xFF146B40),Color(0xFFE8F6ED),Color(0xFF91DDB1),Color(0xFF187C4B)),
 DashboardPalette("Turquoise Teal","টারকয়েজ টিল",Color(0xFF007780),Color(0xFFE0F5F5),Color(0xFF83DDE0),Color(0xFF006B73)),
 DashboardPalette("Premium Purple","বেগুনি",Color(0xFF7938B5),Color(0xFFF3E9FF),Color(0xFFD8B9FF),Color(0xFF8145B8))
)
internal fun rolePalette(role:String)=dashboardPalettes[when(role){"teacher"->1;"student"->2;"guardian"->3;else->0}]
@Composable internal fun DashboardPreferencesPanel(bn:Boolean,palette:String,layout:String,onLayout:(String)->Unit,theme:String,onTheme:(String)->Unit,activity:Boolean,onActivity:(Boolean)->Unit,welcome:Boolean,onWelcome:(Boolean)->Unit,options:List<String>,quick:List<String>,onQuick:(List<String>)->Unit,label:(String)->String,onReset:()->Unit){
 fun tr(b:String,e:String)=if(bn)b else e
 Column(Modifier.fillMaxWidth().padding(horizontal=8.dp,vertical=4.dp),verticalArrangement=Arrangement.spacedBy(3.dp)) {
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){ Text(tr("ভূমিকার রং","Role Color"),Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium); Box(Modifier.size(12.dp).background(MaterialTheme.colorScheme.primary,RoundedCornerShape(6.dp))); Spacer(Modifier.width(6.dp)); Text(palette,color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelMedium) }
  Text(tr("অ্যাপ থিম","Appearance"))
  Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("System","Light","Dark").forEach { t -> FilterChip(theme==t,{onTheme(t)},{Text(if(bn) when(t){"System"->"সিস্টেম";"Light"->"লাইট";else->"ডার্ক"} else t)}) }}
  Text(tr("ড্যাশবোর্ড বিন্যাস","Dashboard Layout"))
  Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("Compact","Comfortable").forEach { l -> FilterChip(layout==l,{onLayout(l)},{Text(if(bn) if(l=="Compact") "কমপ্যাক্ট" else "প্রশস্ত" else l)}) }}
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(tr("স্বাগত কার্ড","Welcome Card"),Modifier.weight(1f));Switch(welcome,onWelcome,modifier=Modifier.scale(0.82f))}
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(tr("অ্যাক্টিভিটি সেন্টার","Activity Center"),Modifier.weight(1f));Switch(activity,onActivity,modifier=Modifier.scale(0.82f))}
  HorizontalDivider()
  Text(tr("দ্রুত কাজ (সর্বোচ্চ ৮টি)","Quick Actions (Up to 8)"),style=MaterialTheme.typography.titleMedium)
  var expanded by remember { mutableStateOf(false) }
 TextButton(onClick={expanded=!expanded}){Text(if(expanded) tr("বন্ধ করুন","Hide Selection") else tr("দ্রুত কাজ নির্বাচন","Select Quick Actions")+" (${quick.size}/8)")}
 if(expanded) options.chunked(2).forEach { pair -> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){pair.forEach { m -> FilterChip(selected=m in quick,onClick={onQuick(if(m in quick) quick-m else (quick+m).distinct().take(8))},enabled=m in quick || quick.size<8,label={Text(label(m))},modifier=Modifier.weight(1f)) };if(pair.size==1) Spacer(Modifier.weight(1f))} }
  Text(tr("এই ফোনে পছন্দ সংরক্ষিত হবে।","Preferences are saved on this device."),style=MaterialTheme.typography.labelSmall)
  TextButton(onClick=onReset,modifier=Modifier.fillMaxWidth()){Text(tr("ডিফল্ট সেটিংস ফিরিয়ে আনুন","Reset Dashboard Preferences"))}
 }
}

@Composable internal fun SettingsSection(title:String,icon:androidx.compose.ui.graphics.vector.ImageVector,accent:Color=MaterialTheme.colorScheme.primary,content:@Composable ()->Unit){
 var expanded by remember { mutableStateOf(false) }
 Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceContainerLow)) { Column(Modifier.padding(horizontal=6.dp,vertical=2.dp)) {
  TextButton(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth()) {
   Box(Modifier.size(34.dp).background(accent.copy(alpha=0.12f),RoundedCornerShape(10.dp)),contentAlignment=Alignment.Center){Icon(icon,null,tint=accent,modifier=Modifier.size(20.dp))}; Spacer(Modifier.width(10.dp)); Text(title,Modifier.weight(1f),color=MaterialTheme.colorScheme.onSurface,style=MaterialTheme.typography.titleSmall); Text(if(expanded) "−" else "+",color=accent)
  }
  AnimatedVisibility(visible=expanded){Column(Modifier.fillMaxWidth().padding(horizontal=6.dp,vertical=4.dp)){HorizontalDivider();content()}}
 } }
}
