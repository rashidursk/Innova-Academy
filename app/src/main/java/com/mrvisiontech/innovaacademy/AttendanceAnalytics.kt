package com.mrvisiontech.innovaacademy

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject

@Composable internal fun AttendanceAnalytics(rows:List<JSONObject>){
 var grouping by remember { mutableStateOf("Month") }
 var expanded by remember { mutableStateOf(false) }
 val groups=remember(rows,grouping){rows.groupBy{r->when(grouping){"Student"->r.optString("name")+" / "+r.optString("batch");"Batch"->r.optString("batch");else->r.optString("day").take(7)}}.toSortedMap()}
 Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
 Text("Attendance Analytics",style=MaterialTheme.typography.titleMedium)
 Text("Based on filtered records only. Present and Late count as attended; Leave is included in total.",style=MaterialTheme.typography.bodySmall)
 val rate=if(rows.isEmpty())0f else rows.count{it.optString("status") in listOf("Present","Late")}.toFloat()/rows.size
 if(rows.isNotEmpty()) {Text("Attendance Rate: ${ (rate*100).toInt() }%");LinearProgressIndicator(progress={rate},modifier=Modifier.fillMaxWidth());if(rate<0.75f)Text("Low Attendance: Below 75%",color=MaterialTheme.colorScheme.error)}
 Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("Month","Batch","Student").forEach{g->FilterChip(selected=grouping==g,onClick={grouping=g;expanded=false},label={Text(g)})}}
 groups.entries.take(if(expanded)groups.size else 10).forEach{(label,records)->
 val fraction=records.count{it.optString("status") in listOf("Present","Late")}.toFloat()/records.size
 Text("$label • ${records.size} Records • ${(fraction*100).toInt()}%")
 LinearProgressIndicator(progress={fraction},modifier=Modifier.fillMaxWidth(),color=if(fraction<0.75f)MaterialTheme.colorScheme.error else AttendanceAccent)
 }
 if(groups.size>10)TextButton(onClick={expanded=!expanded}){Text(if(expanded)"Show Less" else "Show All Groups")}
 if(grouping=="Student")Text("Students with identical names in the same batch are grouped together.",style=MaterialTheme.typography.bodySmall)
 }}
}
