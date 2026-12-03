package com.mrvisiontech.smartnotes

import android.content.Context
import androidx.work.*
import java.io.File
import java.util.concurrent.TimeUnit

internal object AutoBackup {
 fun prefs(ctx:Context)=ctx.getSharedPreferences("automatic_workspace_backup",Context.MODE_PRIVATE)
 fun schedule(ctx:Context, frequency:Int){
  prefs(ctx).edit().putInt("frequency",frequency).apply()
  val manager=WorkManager.getInstance(ctx)
  if(frequency==0){manager.cancelUniqueWork("workspace-auto-backup");return}
  val days=when(frequency){1->1L;2->7L;else->30L}
  val request=PeriodicWorkRequestBuilder<AutoBackupWorker>(days,TimeUnit.DAYS)
   .setInitialDelay(days,TimeUnit.DAYS)
   .setConstraints(Constraints.Builder().setRequiresStorageNotLow(true).build()).build()
  manager.enqueueUniquePeriodicWork("workspace-auto-backup",ExistingPeriodicWorkPolicy.UPDATE,request)
 }
}
class AutoBackupWorker(ctx:Context,params:WorkerParameters):Worker(ctx,params){
 override fun doWork():Result {
  val ctx=applicationContext; val prefs=AutoBackup.prefs(ctx)
  if(prefs.getInt("frequency",0)==0)return Result.success()
  val dir=File(ctx.noBackupFilesDir,"workspace-backups")
  val temp=File(dir,"pending-${id}.tmp")
  return try {
   check(dir.isDirectory || dir.mkdirs())
   val store=Store(ctx)
   try { temp.outputStream().use { WorkspaceBackup(ctx,store).exportTo(it) } } finally { store.close() }
   check(!isStopped && prefs.getInt("frequency",0)!=0)
   val target=File(dir,"MR-Workspace-${System.currentTimeMillis()}.zip")
   check(temp.renameTo(target))
   dir.listFiles()?.filter { it.isFile && it.name.endsWith(".zip") }?.sortedByDescending { it.name }?.drop(3)?.forEach { it.delete() }
   prefs.edit().putString("status","Saved: "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date())).apply()
   Result.success()
  } catch(e:Exception){ prefs.edit().putString("status","Backup failed; will retry").apply(); Result.retry() } finally { temp.delete() }
 }
}
