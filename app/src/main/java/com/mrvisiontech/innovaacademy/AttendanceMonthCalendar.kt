package com.mrvisiontech.innovaacademy

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.YearMonth
import org.json.JSONObject

@Composable internal fun AttendanceMonthCalendar(rows: List<JSONObject>) {
 var month by remember { mutableStateOf(YearMonth.now()) }
 var selected by remember(month) { mutableStateOf(0) }
 val days = remember(rows,month) { rows.filter { it.optString("day").startsWith(month.toString()+"-") }.groupBy { it.optString("day").takeLast(2).toIntOrNull() ?: 0 } }
 Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(10.dp), verticalArrangement=Arrangement.spacedBy(4.dp)) {
 Text("Monthly Attendance Calendar",style=MaterialTheme.typography.titleMedium)
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
 TextButton(onClick={month=month.minusMonths(1)}){Text("Previous")}
 Text(month.toString(),modifier=Modifier.padding(top=12.dp))
 TextButton(onClick={month=month.plusMonths(1)},enabled=month<YearMonth.now()){Text("Next")}
 }
 Row(Modifier.fillMaxWidth()){listOf("M","T","W","T","F","S","S").forEach{Text(it,modifier=Modifier.weight(1f),style=MaterialTheme.typography.labelSmall)}}
 val offset=month.atDay(1).dayOfWeek.value-1
 (List(offset){0}+(1..month.lengthOfMonth()).toList()).chunked(7).forEach{week->
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(2.dp)) {
 (week+List(7-week.size){0}).forEach{day->
 if(day==0)Spacer(Modifier.weight(1f)) else {
 val records=days[day].orEmpty()
 val color=when{selected==day->MaterialTheme.colorScheme.primaryContainer;records.any{it.optString("status")=="Absent"}->MaterialTheme.colorScheme.errorContainer;records.isNotEmpty()->MaterialTheme.colorScheme.secondaryContainer;else->MaterialTheme.colorScheme.surfaceVariant}
 Surface(onClick={selected=day},modifier=Modifier.weight(1f),color=color,shape=MaterialTheme.shapes.small){Text(day.toString(),modifier=Modifier.padding(vertical=10.dp),textAlign=androidx.compose.ui.text.style.TextAlign.Center,style=MaterialTheme.typography.labelMedium)}
 }
 }
 }
 }
 val records=days[selected].orEmpty()
 if(selected>0)Text("${month.atDay(selected)}: ${records.size} records • ${records.count{it.optString("status")=="Present"}} Present • ${records.count{it.optString("status")=="Absent"}} Absent • ${records.count{it.optString("status")=="Late"}} Late • ${records.count{it.optString("status")=="Leave"}} Leave")
 Text("Red: absence recorded. Grey: no matching record. Calendar uses filtered history only, not a complete server archive.",style=MaterialTheme.typography.bodySmall)
 }}
}
