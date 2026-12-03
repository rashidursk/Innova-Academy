package com.mrvisiontech.innovaacademy

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONObject

@Composable internal fun AttendanceReportTools(rows:List<JSONObject>,disabled:Boolean){
 val context=LocalContext.current
 var absentOnly by remember { mutableStateOf(false) }
 var copied by remember { mutableStateOf(false) }
 val absent=remember(rows){rows.filter{it.optString("status")=="Absent"}}
 val report=if(absentOnly)absent else rows
 Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
 Text("Attendance Reports",style=MaterialTheme.typography.titleMedium)
 Text("Absent Records: ${absent.size} / ${rows.size}")
 Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
 FilterChip(selected=!absentOnly,onClick={absentOnly=false},label={Text("All Records")})
 FilterChip(selected=absentOnly,onClick={absentOnly=true},label={Text("Absentees")})
 }
 FinancialPdfExport(if(absentOnly)"Absentee Report" else "Attendance Report",listOf("Filtered records only (server limit: 1,000)","Present: ${report.count{it.optString("status")=="Present"}} | Late: ${report.count{it.optString("status")=="Late"}}", "Absent: ${report.count{it.optString("status")=="Absent"}} | Leave: ${report.count{it.optString("status")=="Leave"}}"),report.map{r->listOf("name","batch","day","status").joinToString(" | "){r.optString(it)}},disabled,financial=false)
 TextButton(enabled=!disabled&&absent.isNotEmpty(),onClick={
 val clipboard=context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
 clipboard.setPrimaryClip(ClipData.newPlainText("Attendance Reminder","INNOVA ACADEMY: Please review your child's attendance and contact the academy regarding any absence."));copied=true
 }){Text("Copy Attendance Reminder")}
 if(copied)Text("Generic reminder copied. No message sent.",style=MaterialTheme.typography.bodySmall)
 }}
}
