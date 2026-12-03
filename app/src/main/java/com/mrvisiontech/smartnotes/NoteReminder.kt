package com.mrvisiontech.smartnotes

import android.app.*
import android.content.*
import android.net.Uri
import android.os.Build

object NoteReminder {
    private fun prefs(c:Context)=c.getSharedPreferences("note_reminders",Context.MODE_PRIVATE)
    fun time(c:Context,id:Long)=prefs(c).getLong(id.toString(),0L)
    private fun pending(c:Context,id:Long)=PendingIntent.getBroadcast(c,0,Intent(c,ReminderReceiver::class.java).setData(Uri.parse("mrnotes://reminder/$id")).putExtra("id",id),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun schedule(c:Context,id:Long,at:Long){
        require(at>System.currentTimeMillis()) { "Choose a future time" }
        val alarm=c.getSystemService(AlarmManager::class.java)
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pending(c,id))
        prefs(c).edit().putLong(id.toString(),at).apply()
    }
    fun cancel(c:Context,id:Long){ c.getSystemService(AlarmManager::class.java).cancel(pending(c,id)); prefs(c).edit().remove(id.toString()).apply() }
    fun upcoming(c:Context)=prefs(c).all.mapNotNull { (k,v)-> val id=k.toLongOrNull(); if(id!=null && v is Long && v>0) id to v else null }.sortedBy { it.second }
}
class ReminderReceiver:BroadcastReceiver(){
    override fun onReceive(context:Context,intent:Intent){
        if(intent.action==Intent.ACTION_BOOT_COMPLETED){ NoteReminder.upcoming(context).forEach { (id,at)-> NoteReminder.schedule(context,id,maxOf(at,System.currentTimeMillis()+1000)) };return }
        val id=intent.getLongExtra("id",-1); if(id<0)return
        val due=NoteReminder.time(context,id); if(due==0L || due>System.currentTimeMillis())return
        val manager=context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("note_reminders","Note reminders",NotificationManager.IMPORTANCE_DEFAULT))
        val open=PendingIntent.getActivity(context,0,Intent(context,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if(Build.VERSION.SDK_INT<33 || context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED){
            manager.notify("note-$id",1,Notification.Builder(context,"note_reminders").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("MR Smart Notes").setContentText("A note reminder is due").setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(open).setAutoCancel(true).build())
        }
        NoteReminder.cancel(context,id)
    }
}
