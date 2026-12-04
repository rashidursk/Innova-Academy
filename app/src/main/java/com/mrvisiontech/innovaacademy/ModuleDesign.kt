package com.mrvisiontech.innovaacademy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.School

internal val StudentAccent = Color(0xFF2457B5)
internal val TeacherAccent = Color(0xFF6941A5)
internal val GuardianAccent = Color(0xFFAD235F)
internal val AttendanceAccent = Color(0xFF147447)
internal val FeeAccent = Color(0xFF9A4C08)

@Composable internal fun ModuleBanner(title:String, subtitle:String, accent:Color){
 Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(accent,androidx.compose.ui.graphics.lerp(accent,Color.Black,0.22f))),RoundedCornerShape(18.dp)).padding(horizontal=14.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
 Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
 Text(title,color=Color.White,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
 Text(subtitle,color=Color.White,style=MaterialTheme.typography.bodySmall)
 }
 Box(Modifier.size(38.dp).background(Color.White.copy(alpha=0.15f),RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center){Icon(Icons.Filled.School,null,tint=Color.White,modifier=Modifier.size(24.dp))}
 }
}
@Composable internal fun ModuleSection(title:String, subtitle:String=""){
 Column(verticalArrangement=Arrangement.spacedBy(3.dp)){
 Text(title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
 if(subtitle.isNotBlank()) Text(subtitle,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
 }
}
@Composable internal fun ModuleMetrics(items:List<Triple<String,String,Color>>){
 Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
 items.chunked(if(items.size==3) 3 else 2).forEach{pair->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
 pair.forEach{(label,value,accent)->Card(Modifier.weight(1f),colors=CardDefaults.cardColors(containerColor=androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.surface,accent,0.12f))){
 Column(Modifier.padding(9.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
 Box(Modifier.width(28.dp).height(4.dp).background(accent,RoundedCornerShape(4.dp)))
 Text(label,style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
 Text(value,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
 }}}
 if(pair.size==1) Spacer(Modifier.weight(1f))
 }}
 }
}
@Composable internal fun ModuleIdentity(name:String,code:String,accent:Color,active:Boolean){
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
 Box(Modifier.size(40.dp).background(accent,RoundedCornerShape(16.dp)),contentAlignment=Alignment.Center){Text(name.trim().take(1).uppercase().ifBlank{"?"},color=Color.White,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)}
 Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
 Text(name,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
 if(code.isNotBlank()) Text(shortDisplayId(code),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
 Text(if(active) "Active" else "Inactive",style=MaterialTheme.typography.labelMedium,color=if(active)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
 }
 }
}

internal val ExamAccent = Color(0xFF925D0A)
internal val McqAccent = Color(0xFF5145B5)
internal val RoutineAccent = Color(0xFF126C85)
internal val LibraryAccent = Color(0xFF007C91)
internal val ReportAccent = Color(0xFF176B59)
internal val NoticeAccent = Color(0xFFAD235F)
internal val SettingsAccent = Color(0xFF475569)

@Composable internal fun ModuleTag(label:String, accent:Color){
 Surface(color=accent,contentColor=Color.White,shape=RoundedCornerShape(10.dp)){
 Text(label,Modifier.padding(horizontal=10.dp,vertical=5.dp),style=MaterialTheme.typography.labelMedium)
 }
}
@Composable internal fun ModuleRecord(title:String,subtitle:String,accent:Color){
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically){
 Box(Modifier.width(5.dp).height(42.dp).background(accent,RoundedCornerShape(4.dp)))
 Column(Modifier.weight(1f)){Text(title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold);Text(subtitle,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
 }
}

@Composable internal fun AcademyLoading(message:String){
 Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceContainerHigh)){
 Column(Modifier.fillMaxWidth().padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
 Box(Modifier.size(48.dp).background(Brush.linearGradient(listOf(Color(0xFF075985),Color(0xFF006B54))),RoundedCornerShape(22.dp)),contentAlignment=Alignment.Center){
 Icon(Icons.Filled.School,null,tint=Color.White,modifier=Modifier.size(28.dp))
 }
 Text("INNOVA ACADEMY",fontWeight=FontWeight.Bold)
 Text(message,style=MaterialTheme.typography.bodyMedium)
 LinearProgressIndicator(Modifier.fillMaxWidth())
 }
 }
}
@Composable internal fun AcademyStatus(title:String,message:String,isError:Boolean,retry:(()->Unit)?=null){
 val scheme=MaterialTheme.colorScheme
 Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=if(isError)scheme.errorContainer else scheme.surfaceContainerHigh,contentColor=if(isError)scheme.onErrorContainer else scheme.onSurface)){
 Row(Modifier.padding(16.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
 Box(Modifier.size(40.dp).background(if(isError)scheme.error else scheme.primary,RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center){Text(if(isError)"!" else "i",color=if(isError)scheme.onError else scheme.onPrimary,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge)}
 Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)){
 Text(title,fontWeight=FontWeight.Bold);Text(message,style=MaterialTheme.typography.bodySmall)
 if(retry!=null) OutlinedButton(onClick=retry){Text("Retry")}
 }
 }
 }
}
