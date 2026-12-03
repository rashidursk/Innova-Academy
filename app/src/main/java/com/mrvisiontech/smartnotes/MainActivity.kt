package com.mrvisiontech.smartnotes

import android.os.Bundle
import android.graphics.Color
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import android.content.Intent
import android.provider.MediaStore
import android.text.TextWatcher
import android.text.Editable
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import java.io.File
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class Store(context: Context): SQLiteOpenHelper(context,"smartnotes.db",null,2) {
 override fun onCreate(db: SQLiteDatabase) { db.execSQL("CREATE TABLE notes(id INTEGER PRIMARY KEY, title TEXT NOT NULL, body TEXT NOT NULL, updated INTEGER NOT NULL)"); db.execSQL("CREATE TABLE documents(id INTEGER PRIMARY KEY, name TEXT NOT NULL, path TEXT NOT NULL, created INTEGER NOT NULL)"); onUpgrade(db,1,2) }
 override fun onUpgrade(db: SQLiteDatabase, oldVersion:Int,newVersion:Int) { if(oldVersion<2) { db.execSQL("ALTER TABLE notes ADD COLUMN category TEXT NOT NULL DEFAULT 'General'"); db.execSQL("ALTER TABLE notes ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0"); db.execSQL("ALTER TABLE notes ADD COLUMN deleted INTEGER NOT NULL DEFAULT 0"); db.execSQL("ALTER TABLE notes ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0") } }
}
class MainActivity: AppCompatActivity() {

 private val settingsPrefs by lazy { getSharedPreferences("workspace_settings",MODE_PRIVATE) }
 private val accents=intArrayOf(0xff2859b8.toInt(),0xff00796b.toInt(),0xff6a399e.toInt(),0xffa33b51.toInt(),0xff995a10.toInt(),0xff315c73.toInt(),0xff40543b.toInt(),0xff374151.toInt(),0xff9c386e.toInt(),0xff3949ab.toInt())
 private val accent get()=accents[settingsPrefs.getInt("accent",0).coerceIn(0,9)]
 private val backupCreate=registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){ uri -> if(uri!=null) safely { WorkspaceBackup(this,store).export(uri); settingsPrefs.edit().putLong("last_backup",System.currentTimeMillis()).apply(); show("Backup & Restore"); Toast.makeText(this,"Backup saved",Toast.LENGTH_LONG).show() } }
 private val backupOpen=registerForActivityResult(ActivityResultContracts.OpenDocument()){ uri -> if(uri!=null) workspaceDialog(this).setTitle(tr("Restore workspace?")).setMessage("Notes, attachments and documents will be imported as new copies. Existing data is not replaced. Previously imported identical backups are blocked. Private Vault is excluded.").setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Import")){_,_-> safely { WorkspaceBackup(this,store).restore(uri); show("Home"); Toast.makeText(this,"Backup imported",Toast.LENGTH_LONG).show() }}.show() }
 private val autoBackupExport=registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){ uri -> if(uri!=null) safely {
  val latest=File(noBackupFilesDir,"workspace-backups").listFiles()?.filter { it.isFile && it.name.endsWith(".zip") }?.maxByOrNull { it.name } ?: error("No automatic backup available")
  contentResolver.openOutputStream(uri,"w")!!.use { out -> latest.inputStream().use { it.copyTo(out) } }; Toast.makeText(this,"Backup exported",Toast.LENGTH_LONG).show()
 } }
 private fun automaticBackupSettings(){
  val options=arrayOf("Off","Daily","Weekly","Every 30 days")
  val prefs=AutoBackup.prefs(this)
  workspaceDialog(this).setTitle(tr("Automatic local backup")).setSingleChoiceItems(options,prefs.getInt("frequency",0).coerceIn(0,3)){ dialog, which ->
   AutoBackup.schedule(this,which); dialog.dismiss(); show("Backup & Restore")
  }.setNegativeButton(tr("Cancel"),null).show()
 }
 private fun backupScreen(){ section(tr("Backup & restore"),"Keep a separate copy of your workspace"); content.addView(text(tr("ZIP backups include notes, formatting, attachments and documents. They are not encrypted. Private Vault is excluded. Keep backup files in a safe location."),14f)); content.addView(actionCard(tr("Create backup"),"Choose a destination on your device","Backup & Restore",accent){backupCreate.launch("MR-Workspace-${System.currentTimeMillis()}.zip")}); content.addView(actionCard(tr("Restore backup"),"Import notes and documents without replacing existing data","Backup & Restore",accent){backupOpen.launch(arrayOf("application/zip","application/octet-stream"))}); content.addView(actionCard(tr("Automatic backup"), "Local copies • keeps latest 3 • not encrypted", "Backup & Restore",accent){automaticBackupSettings()}); content.addView(button(tr("Export latest automatic backup")){autoBackupExport.launch("MR-Automatic-Backup.zip")}); val auto=AutoBackup.prefs(this); content.addView(text(tr("Schedule: ")+arrayOf("Off","Daily","Weekly","Every 30 days")[auto.getInt("frequency",0).coerceIn(0,3)]+"\nAutomatic backup status: "+auto.getString("status","Not run yet"))); val last=settingsPrefs.getLong("last_backup",0); if(last>0) content.addView(text(tr("Last backup: ")+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(last)))) }
 private fun tr(s:String)=UiLanguage.translate(this,s)
 private fun settingsScreen(){
 content.addView(actionCard(tr("Language"),when(settingsPrefs.getString("language","system")){"bn"->"বাংলা";"en"->"English";else->"System default"},"Settings",accent){workspaceDialog(this).setTitle(tr("Language")).setSingleChoiceItems(arrayOf("System default","English","বাংলা"),listOf("system","en","bn").indexOf(settingsPrefs.getString("language","system")).coerceAtLeast(0)){d,i->settingsPrefs.edit().putString("language",listOf("system","en","bn")[i]).apply();d.dismiss();show("Settings")}.setNegativeButton(tr("Cancel"),null).show()})
 content.addView(text(tr("Appearance"),14f).apply { setTextColor(accent) })
 content.addView(actionCard(tr("Customize UI"),layoutNames[layoutStyle],"Palette",accent){ customizeUI() })
 content.addView(actionCard(tr("Navigation style"),navNames[navChoice],"More",accent){ workspaceDialog(this).setTitle(tr("Navigation style")).setSingleChoiceItems(navNames,navChoice){d,i->settingsPrefs.edit().putInt("nav_style",i).apply();d.dismiss();show("Settings")}.setNegativeButton(tr("Cancel"),null).show() })
 content.addView(actionCard(tr("Appearance"),"System, light or dark","Appearance",accent){ val labels=arrayOf("System","Light","Dark"); workspaceDialog(this).setTitle(tr("Appearance")).setSingleChoiceItems(labels,settingsPrefs.getInt("mode",0)){d,i-> settingsPrefs.edit().putInt("mode",i).apply(); d.dismiss(); delegate.localNightMode=nightMode(); show("Settings") }.setNegativeButton(tr("Cancel"),null).show() });
 content.addView(actionCard(tr("Accent color"),"Choose from ten colors","Palette",accent){ chooseAccent() });
 content.addView(actionCard(tr("Font family"),"Choose workspace typography","Typography",accent){ workspaceDialog(this).setTitle(tr("Font family")).setSingleChoiceItems(arrayOf("Default","Serif","Monospace","Condensed","Light","Medium","Black","Casual","Cursive","Serif display"),settingsPrefs.getInt("font_family",0)){d,i->settingsPrefs.edit().putInt("font_family",i).apply(); d.dismiss(); show("Settings")}.setNegativeButton(tr("Cancel"),null).show() });
 content.addView(actionCard(tr("Text size"),"Adjust workspace text","Typography",accent){workspaceDialog(this).setTitle(tr("Text size")).setSingleChoiceItems(arrayOf("Small","Default","Large"),settingsPrefs.getInt("font",1)){d,i->settingsPrefs.edit().putInt("font",i).apply(); d.dismiss(); show("Settings")}.setNegativeButton(tr("Cancel"),null).show()});
 content.addView(text(tr("Security & privacy"),14f).apply { setTextColor(accent) });
 content.addView(actionCard(tr("Security"),"App lock and privacy","Private Vault",accent){show("Security")});
 content.addView(text(tr("Storage & backup"),14f).apply { setTextColor(accent) });
 content.addView(actionCard(tr("Backup & restore"),"Manage workspace backups","Backup & Restore",accent){show("Backup & Restore")});
 content.addView(actionCard(tr("About"),"Version and developer information","About",accent){show("About")})
 }

 private fun chooseAccent(){ val names=listOf("Ocean blue","Teal","Purple","Rose","Amber","Slate blue","Forest","Graphite","Magenta","Indigo"); val panel=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(12),dp(8),dp(12),dp(8)) }; val dialog=workspaceDialog(this).setTitle(tr("Accent color")).setView(panel).setNegativeButton(tr("Cancel"),null).create(); names.indices.chunked(2).forEach { pair -> val row=LinearLayout(this); pair.forEach { i -> val swatch=compact((if(accents[i]==accent) "✓ " else "")+names[i]){settingsPrefs.edit().putInt("accent",i).apply(); dialog.dismiss(); show("Settings")}.apply { backgroundTintList=android.content.res.ColorStateList.valueOf(accents[i]); setTextColor(Color.WHITE) }; row.addView(swatch,LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(dp(3),dp(3),dp(3),dp(3)) }) }; panel.addView(row) }; dialog.show() }
 private fun nightMode()=when(settingsPrefs.getInt("mode",0)){1->androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO;2->androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES;else->androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM}
 private fun workspaceTypeface()=android.graphics.Typeface.create(when(settingsPrefs.getInt("font_family",0)){1->"serif";2->"monospace";3->"sans-serif-condensed";4->"sans-serif-light";5->"sans-serif-medium";6->"sans-serif-black";7->"casual";8->"cursive";9->"serif-monospace";else->"sans-serif"},android.graphics.Typeface.NORMAL)
 private fun fontScale()=when(settingsPrefs.getInt("font",1)){0->0.9f;2->1.15f;else->1f}
 private lateinit var store: Store
 private lateinit var content: LinearLayout
 private lateinit var screenRoot: LinearLayout
 private var vaultGrid = false
 private var vaultTypeFilter = "All types"
 private var vaultSort = 0
 private var screen = "Home"
 private var noteGrid=false
 private var scanIndex=0
 private var nativeCamera:NativeScanCamera?=null
 private val nativePermission=registerForActivityResult(ActivityResultContracts.RequestPermission()){granted->if(granted && !workspaceLocked() && screen=="Scan")openNativeCamera()}
 private fun openNativeCamera(){if(androidx.core.content.ContextCompat.checkSelfPermission(this,android.Manifest.permission.CAMERA)!=android.content.pm.PackageManager.PERMISSION_GRANTED){nativePermission.launch(android.Manifest.permission.CAMERA);return}; nativeCamera=NativeScanCamera(this){bitmap->if(!workspaceLocked() && !isDestroyed){scanIndex=pages.size;addScanPage(bitmap,true)}else bitmap.recycle()};nativeCamera?.show()}
 private val pages = mutableListOf<Bitmap>()
 private var captureFile: File? = null
 private val camera = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok -> val f=captureFile; if(ok && f!=null) { BitmapFactory.decodeFile(f.path)?.let { addScanPage(it) } }; f?.delete(); captureFile=null }
 private val filePicker=registerForActivityResult(ActivityResultContracts.GetContent()) { uri -> if(uri!=null) safely { val name=contentResolver.query(uri,null,null,null,null)?.use { c -> if(c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME)) else null } ?: "Imported file"; val f=File(filesDir,"import-${System.nanoTime()}-${File(name).name}"); contentResolver.openInputStream(uri)!!.use { input -> f.outputStream().use { input.copyTo(it) } }; val importedId=store.writableDatabase.insertOrThrow("documents",null,ContentValues().apply { put("name",name); put("path",f.absolutePath); put("created",System.currentTimeMillis()) }); folderPrefs.edit().putString("file_$importedId",activeFolder).apply(); show("Files") } }
 private fun safely(action:()->Unit){ try { action() } catch(e:Exception){ Toast.makeText(this,e.message ?: "Operation failed",Toast.LENGTH_LONG).show() } }
 private fun registerFile(f:File,name:String=f.name){ store.writableDatabase.insertOrThrow("documents",null,ContentValues().apply { put("name",name); put("path",f.absolutePath); put("created",System.currentTimeMillis()) }) }
 private fun fileUri(f:File):android.net.Uri {
  val root=filesDir.canonicalFile
  require(f.canonicalFile.path.startsWith(root.path+File.separator) || f.canonicalFile.parentFile==File(cacheDir,"camera").canonicalFile){"File outside workspace"}
  val source=f.canonicalFile
  val captureDir=File(cacheDir,"camera").canonicalFile
  val target=if(source.parentFile==captureDir) source else {
   val attachmentRoot=File(root,"note-attachments").canonicalFile
   require(source.parentFile==root || source.path.startsWith(attachmentRoot.path+File.separator)){"File not shareable"}
   val dir=File(cacheDir,"shared/${java.util.UUID.randomUUID()}"); check(dir.mkdirs())
   File(dir,source.name).also { source.copyTo(it) }
  }
  return androidx.core.content.FileProvider.getUriForFile(this,"$packageName.files",target)
 }
 private fun mime(name:String)=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.',' '.toString()).lowercase()) ?: "application/octet-stream"
 private val folderPrefs by lazy { getSharedPreferences("document_folders",MODE_PRIVATE) }
 private var activeFolder=""
 private fun folderOf(id:Long)=folderPrefs.getString("file_$id","") ?: ""
 private fun folderNames()=folderPrefs.getStringSet("folders",emptySet())!!.toList().sorted()
 private fun chooseFolder(action:(String)->Unit){ val names=listOf("")+folderNames(); workspaceDialog(this).setTitle(tr("Choose folder")).setItems(names.map { it.ifEmpty { "Root" } }.toTypedArray()){_,i->action(names[i])}.show() }
 private fun newFolder(){ val e=field(tr("Folder name")); workspaceDialog(this).setTitle(tr("New folder")).setView(e).setPositiveButton(tr("Create")){_,_-> safely { val name=e.text.toString().trim(); require(name.isNotEmpty() && !name.contains('/') && name!="." && name!="..") { "Invalid folder name" }; val path=if(activeFolder.isEmpty()) name else "$activeFolder/$name"; folderPrefs.edit().putStringSet("folders",(folderNames()+path).toSet()).apply(); show("Files") }}.setNegativeButton(tr("Cancel"),null).show() }
 private fun previewDocument(f:File,name:String){ safely { if(mime(name).startsWith("image/")){ val opts=BitmapFactory.Options().apply { inSampleSize=2 }; val bitmap=BitmapFactory.decodeFile(f.path,opts) ?: error("Cannot open image"); val view=ImageView(this).apply { setImageBitmap(bitmap); adjustViewBounds=true }; workspaceDialog(this).setTitle(name).setView(view).setPositiveButton(tr("Close"),null).show() } else if(name.endsWith(".pdf",true)){ val fd=android.os.ParcelFileDescriptor.open(f,android.os.ParcelFileDescriptor.MODE_READ_ONLY); android.graphics.pdf.PdfRenderer(fd).use { renderer -> val count=renderer.pageCount; require(count>0); val image=ImageView(this).apply { adjustViewBounds=true }; val label=text(tr("")); var index=0; fun render(){ renderer.openPage(index).use { page -> val w=800; val h=(w.toLong()*page.height/page.width).toInt().coerceIn(1,2000); val b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888); b.eraseColor(Color.WHITE); page.render(b,null,null,android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); image.setImageBitmap(b); label.text="Page ${index+1} / $count" } }; render(); val layout=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; addView(label); addView(image) }; workspaceDialog(this).setTitle(name).setView(layout).setPositiveButton(tr("Close"),null).show() } } else startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(fileUri(f),mime(name)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) } }
 private fun folderActions(path:String){ workspaceDialog(this).setTitle(path.substringAfterLast('/')).setItems(arrayOf("Open","Rename","Delete empty folder")){_,which-> when(which){0->{activeFolder=path;show("Files")};1->{val e=field(tr("Folder name"));e.setText(path.substringAfterLast('/'));workspaceDialog(this).setTitle(tr("Rename folder")).setView(e).setPositiveButton(tr("Save")){_,_->safely {val name=e.text.toString().trim();require(name.isNotEmpty() && !name.contains('/') && name!="." && name!="..") {"Invalid folder name"};val parent=path.substringBeforeLast('/',"");val dest=if(parent.isEmpty()) name else "$parent/$name";if(dest!=path){require(dest !in folderNames()) {"Folder already exists"};val edit=folderPrefs.edit();edit.putStringSet("folders",folderNames().map { if(it==path || it.startsWith("$path/")) dest+it.removePrefix(path) else it }.toSet());store.readableDatabase.rawQuery("SELECT id FROM documents",null).use {c->while(c.moveToNext()){val id=c.getLong(0);val old=folderOf(id);if(old==path || old.startsWith("$path/")) edit.putString("file_$id",dest+old.removePrefix(path))}};edit.apply()};show("Files")}}.setNegativeButton(tr("Cancel"),null).show()};2->{workspaceDialog(this).setTitle(tr("Delete empty folder?")).setMessage(path).setPositiveButton(tr("Delete")){_,_->safely {require(folderNames().none {it.startsWith("$path/")}) {"Folder contains subfolders"};store.readableDatabase.rawQuery("SELECT id FROM documents",null).use {c->while(c.moveToNext()) require(folderOf(c.getLong(0))!=path) {"Folder contains files"}};folderPrefs.edit().putStringSet("folders",(folderNames()-path).toSet()).apply();show("Files")}}.setNegativeButton(tr("Cancel"),null).show()}}}.show() }
 private data class BulkFile(val id:Long,val name:String,val file:File)
 private fun bulkFiles(preselectedId:Long?=null){ val items=mutableListOf<BulkFile>(); store.readableDatabase.rawQuery("SELECT id,name,path FROM documents ORDER BY name COLLATE NOCASE",null).use { c->while(c.moveToNext()){val id=c.getLong(0);if(folderOf(id)==activeFolder) items.add(BulkFile(id,c.getString(1),File(c.getString(2))))} }; if(items.isEmpty()){Toast.makeText(this,"No files in this folder",Toast.LENGTH_SHORT).show();return}; val selected=BooleanArray(items.size){ index -> items[index].id==preselectedId }; workspaceDialog(this).setTitle(tr("Select files")).setMultiChoiceItems(items.map{it.name}.toTypedArray(),selected){_,i,checked->selected[i]=checked}.setPositiveButton(tr("Actions")){_,_->val chosen=items.filterIndexed{i,_->selected[i]};if(chosen.isNotEmpty()) bulkActions(chosen)}.setNegativeButton(tr("Cancel"),null).show() }
 private fun bulkActions(items:List<BulkFile>){ workspaceDialog(this).setTitle("${items.size} selected").setItems(arrayOf("Move","Copy","Delete","Create ZIP")){_,i->when(i){0->chooseFolder{dest->val edit=folderPrefs.edit();items.forEach{edit.putString("file_${it.id}",dest)};edit.apply();show("Files")};1->chooseFolder{dest->safely{items.forEach{item->val out=File.createTempFile("copy-",".bin",filesDir);try{item.file.copyTo(out,true);val id=store.writableDatabase.insertOrThrow("documents",null,ContentValues().apply{put("name",item.name);put("path",out.absolutePath);put("created",System.currentTimeMillis())});folderPrefs.edit().putString("file_$id",dest).apply()}catch(e:Exception){out.delete();throw e}};show("Files")}};2->workspaceDialog(this).setTitle("Delete ${items.size} files?").setMessage("This cannot be undone.").setPositiveButton(tr("Delete")){_,_->safely{items.forEach{if(!it.file.exists() || it.file.delete()){store.writableDatabase.delete("documents","id=?",arrayOf(it.id.toString()));folderPrefs.edit().remove("file_${it.id}").apply()}};show("Files")}}.setNegativeButton(tr("Cancel"),null).show();3->safely{val out=File(filesDir,"Archive-${System.nanoTime()}.zip");try{java.util.zip.ZipOutputStream(out.outputStream().buffered()).use{zip->items.forEachIndexed{index,item->val name=File(item.name).name.replace('\\','_');zip.putNextEntry(java.util.zip.ZipEntry("${index+1}-$name"));item.file.inputStream().use{it.copyTo(zip)};zip.closeEntry()}};val id=store.writableDatabase.insertOrThrow("documents",null,ContentValues().apply{put("name",out.name);put("path",out.absolutePath);put("created",System.currentTimeMillis())});folderPrefs.edit().putString("file_$id",activeFolder).apply()}catch(e:Exception){out.delete();throw e};show("Files")}}}.show() }
 private var fileSort=0
 private var fileFilter=0
 private fun archiveExtract(source:File){
  val destination=activeFolder
  workspaceDialog(this).setTitle(tr("Extract ZIP?")).setMessage("Files will be imported into the current folder. Archive directory paths are not used.").setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Extract")){_,_->safely {
   val staged=mutableListOf<Pair<File,String>>(); var total=0L; var entries=0; val db=store.writableDatabase; val ids=mutableListOf<Long>()
   try {
    java.util.zip.ZipInputStream(source.inputStream().buffered()).use { zip ->
     while(true){ val entry=zip.nextEntry ?: break; entries++; require(entries<=1000){"Too many archive entries"}; val path=entry.name.replace('\\','/'); require(!path.startsWith('/') && !path.contains(':') && path.split('/').none{it==".."}){"Unsafe archive path"}
      if(!entry.isDirectory){ val name=path.substringAfterLast('/'); require(name.isNotBlank() && name!="."){"Invalid entry name"}; val out=File.createTempFile("extract-",".bin",filesDir); staged.add(out to name); out.outputStream().use { output -> val buffer=ByteArray(32768); while(true){val n=zip.read(buffer); if(n<0)break; total+=n; require(total<=128L*1024*1024){"Archive exceeds 128 MB limit"}; output.write(buffer,0,n)} } }; zip.closeEntry()
     }
    }; require(staged.isNotEmpty()){"No files in archive"}; db.beginTransaction(); try { staged.forEach{(f,name)->ids.add(db.insertOrThrow("documents",null,ContentValues().apply{put("name",name);put("path",f.absolutePath);put("created",System.currentTimeMillis())}))};db.setTransactionSuccessful() } finally {db.endTransaction()}
   } catch(e:Exception){staged.forEach{it.first.delete()};throw e}
   val edit=folderPrefs.edit();ids.forEach{edit.putString("file_$it",destination)};edit.apply();show("Files");Toast.makeText(this,"Extracted ${ids.size} files",Toast.LENGTH_SHORT).show()
  }}.show()
 }
 private fun recentDocuments(){
 val rows=mutableListOf<Pair<String,File>>()
 store.readableDatabase.rawQuery("SELECT name,path FROM documents ORDER BY created DESC LIMIT 30",null).use { c -> while(c.moveToNext()) rows.add(c.getString(0) to File(c.getString(1))) }
 if(rows.isEmpty()){Toast.makeText(this,"No recent documents",Toast.LENGTH_SHORT).show();return}
 workspaceDialog(this).setTitle(tr("Recently added files")).setItems(rows.map { it.first }.toTypedArray()){_,i->previewDocument(rows[i].second,rows[i].first)}.setNegativeButton(tr("Close"),null).show()
 }
 private fun filesScreen(){ val search=searchField(tr("Search files and folders")); content.addView(search); content.addView(tools(menuCard(tr("Recent files"),"Backup & Restore",richColor("Backup")){recentDocuments()},menuCard(if(settingsPrefs.getBoolean("file_grid",false)) "List view" else "Grid view","Files",richColor("Files")){settingsPrefs.edit().putBoolean("file_grid",!settingsPrefs.getBoolean("file_grid",false)).apply();show("Files")})); content.addView(text(tr("Location: Root")+if(activeFolder.isEmpty()) "" else " / "+activeFolder.replace("/"," / "),14f)); if(activeFolder.isNotEmpty()) content.addView(tools(compact(tr("Root")){activeFolder="";show("Files")},compact(tr("Up one level")){activeFolder=activeFolder.substringBeforeLast('/',"");show("Files")})); val folderMenu=actionMenu("Folder & storage options",compact(tr("Folders")){chooseFolder { activeFolder=it; show("Files") }},compact(tr("New folder")){newFolder()},compact(tr("Storage")){ var bytes=0L; var count=0; store.readableDatabase.rawQuery("SELECT path FROM documents",null).use { c->while(c.moveToNext()){bytes+=File(c.getString(0)).length();count++} }; workspaceDialog(this).setTitle(tr("Document storage")).setMessage("$count files · "+android.text.format.Formatter.formatFileSize(this,bytes)).setPositiveButton(tr("OK"),null).show() }); content.addView(menuCard(tr("Folders & storage"),"Files",richColor("Files")){folderMenu.performClick()}); content.addView(tools(menuCard(tr("Select"),"Notes",richColor("Notes")){bulkFiles()},menuCard(tr("Sort"),"Typography",richColor("OCR")){workspaceDialog(this).setTitle(tr("Sort files")).setSingleChoiceItems(arrayOf("Newest","Name A-Z","Oldest"),fileSort){d,i->fileSort=i;d.dismiss();show("Files")}.show()},menuCard(tr("Filter"),"Search",richColor("Vault")){workspaceDialog(this).setTitle(tr("File type")).setSingleChoiceItems(arrayOf("All","PDF","Images","Audio","ZIP","Videos","Documents"),fileFilter){d,i->fileFilter=i;d.dismiss();show("Files")}.show()})); val categories=listOf(Triple("Images","Image",2),Triple("Videos","Video",5),Triple("Audio","Audio",3),Triple("PDF","PDF Tools",1),Triple("Documents","Notes",6),Triple("All files","Files",0)); categories.chunked(3).forEach { group -> content.addView(tools(*group.map { (label,icon,index) -> menuCard(if(fileFilter==index) "✓ $label" else label,icon,richColor(icon)){fileFilter=index;show("Files")} }.toTypedArray())) }; val list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }; content.addView(list)
 fun refresh(){ list.removeAllViews(); var fileRow:LinearLayout?=null; val children=folderNames().filter { it.substringBeforeLast('/',"")==activeFolder && it.substringAfterLast('/').contains(search.text.toString(),true) }; if(children.isNotEmpty()) list.addView(text(tr("Folders"))); children.forEach { path-> val card=actionCard(path.substringAfterLast('/'),"Folder · tap to open","Files",0xffc17b18.toInt()){activeFolder=path;show("Files")};card.setOnLongClickListener {folderActions(path);true};card.addView(compact(tr("⋮")){folderActions(path)},LinearLayout.LayoutParams(dp(48),-2));list.addView(card) }; store.readableDatabase.query("documents",null,"name LIKE ?",arrayOf("%${search.text}%"),null,null,when(fileSort){1->"name COLLATE NOCASE";2->"created ASC";3->"name COLLATE NOCASE";else->"created DESC"}).use { c -> while(c.moveToNext()){ val id=c.getLong(0); if(folderOf(id)!=activeFolder) continue; val name=c.getString(1); if(!when(fileFilter){1->name.endsWith(".pdf",true);2->mime(name).startsWith("image/");3->mime(name).startsWith("audio/");4->name.endsWith(".zip",true);5->mime(name).startsWith("video/");6->name.substringAfterLast('.',"").lowercase() in setOf("doc","docx","txt","xls","xlsx","ppt","pptx","odt","csv","rtf");else->true}) continue; val f=File(c.getString(2)); val fileCard=actionCard(name,"${android.text.format.Formatter.formatFileSize(this,f.length())} · ${java.text.DateFormat.getDateInstance().format(java.util.Date(c.getLong(3)))}",if(mime(name).startsWith("image/")) "Image" else if(name.endsWith(".pdf",true)) "PDF Tools" else "Files",richColor(when { mime(name).startsWith("image/")->"Image"; mime(name).startsWith("audio/")->"Audio"; mime(name).startsWith("video/")->"Video"; name.endsWith(".pdf",true)->"PDF"; name.endsWith(".zip",true)->"Archive"; name.endsWith(".apk",true)->"APK";else->"Files" })){ workspaceDialog(this).setTitle(name).setItems((arrayOf("Open / Preview","Share","Rename","Delete","Move to folder","Copy to folder","File details") + if(name.endsWith(".zip",true)) arrayOf("Extract ZIP") else emptyArray<String>())){_,which -> safely { when(which){ 0 -> previewDocument(f,name); 1 -> startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type=mime(name); putExtra(Intent.EXTRA_STREAM,fileUri(f)); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) },"Share file")); 2 -> { val e=EditText(this).apply { setText(name) }; workspaceDialog(this).setTitle(tr("Rename")).setView(e).setPositiveButton(tr("Save")){_,_-> if(e.text.isNotBlank()){store.writableDatabase.execSQL("UPDATE documents SET name=? WHERE id=?",arrayOf(e.text.toString(),id)); refresh()} }.setNegativeButton(tr("Cancel"),null).show() }; 3 -> workspaceDialog(this).setTitle("Delete $name?").setPositiveButton(tr("Delete")){_,_-> if(!f.exists() || f.delete()){store.writableDatabase.delete("documents","id=?",arrayOf(id.toString())); refresh()} }.setNegativeButton(tr("Cancel"),null).show(); 4 -> chooseFolder { folderPrefs.edit().putString("file_$id",it).apply(); refresh() }; 5 -> chooseFolder { dest -> safely { val copy=File(filesDir,"copy-${System.nanoTime()}-${File(name).name}"); f.copyTo(copy); val newId=store.writableDatabase.insertOrThrow("documents",null,ContentValues().apply { put("name",name); put("path",copy.absolutePath); put("created",System.currentTimeMillis()) }); folderPrefs.edit().putString("file_$newId",dest).apply(); refresh() } }; 6 -> workspaceDialog(this).setTitle(tr("File details")).setMessage("Name: $name\nSize: ${f.length()} bytes\nType: ${mime(name)}\nLocation: Root/$activeFolder").setPositiveButton(tr("Close"),null).show(); 7 -> archiveExtract(f) } } }.show() }; fileCard.setOnLongClickListener { bulkFiles(id); true }; if(settingsPrefs.getBoolean("file_grid",false)){ val row=fileRow?.takeIf { it.childCount<2 } ?: LinearLayout(this).also { list.addView(it);fileRow=it }; row.addView(fileCard,LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(dp(3),dp(3),dp(3),dp(3)) }) } else list.addView(fileCard) } }; if(list.childCount==0) list.addView(emptyState(tr("No files in this folder"),"Choose another folder or import a file.","Files")) }
 refresh(); search.addTextChangedListener(object:TextWatcher { override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}; override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){refresh()}; override fun afterTextChanged(s:Editable?){} }) }
 private fun pdfTools(){ section(tr("PDF workspace"),"Choose a tool to work with your documents")
 val tools=listOf(tile("Image to PDF","Convert images",0xff008b79.toInt(),"Scan"){show("Scan")},tile("Merge PDFs","Combine files",0xffc74959.toInt(),"Merge"){selectPdfs(false)},tile("Extract page","Save one page",0xff7953c8.toInt(),"Extract"){selectPdfs(true)},tile("Rotate pages","Change orientation",0xff3268ce.toInt(),"Rotate"){selectPdfs(false,true)} ,tile("Protect PDF","Set opening password",0xff187e99.toInt(),"Private Vault"){advancedPdf("protect")},tile("Reorder pages","Choose page sequence",0xff7953c8.toInt(),"PDF Tools"){advancedPdf("reorder")},tile("Delete pages","Remove selected pages",0xffc74959.toInt(),"PDF Tools"){advancedPdf("delete")},tile("Watermark","Add text to pages",0xff5264a7.toInt(),"PDF Tools"){advancedPdf("watermark")},tile("PDF to image","Export page as PNG",0xff008b79.toInt(),"Image"){advancedPdf("image")})
 tools.chunked(2).forEach { pair -> val row=LinearLayout(this); pair.forEach { card -> row.addView(card,LinearLayout.LayoutParams(0,-1,1f).apply { setMargins(dp(4),dp(5),dp(4),dp(5)) }) }; content.addView(row,LinearLayout.LayoutParams(-1,-2)) }
 }
 private fun advancedPdf(mode:String){
 val names=mutableListOf<String>(); val paths=mutableListOf<String>()
 store.readableDatabase.rawQuery("SELECT name,path FROM documents ORDER BY created DESC",null).use { c -> while(c.moveToNext()) if(c.getString(0).endsWith(".pdf",true)){names.add(c.getString(0));paths.add(c.getString(1))} }
 if(names.isEmpty()){Toast.makeText(this,"Import PDFs first",Toast.LENGTH_SHORT).show();return}
 workspaceDialog(this).setTitle(tr("Select PDF")).setItems(names.toTypedArray()){_,i -> safely {
 val count=com.tom_roush.pdfbox.pdmodel.PDDocument.load(File(paths[i])).use { it.numberOfPages }
 val e=EditText(this).apply { hint=when(mode){"protect"->"Opening password";"watermark"->"Watermark text (English)";"image"->"Page number (1-$count)";else->"Page numbers, e.g. 3,1,2"}; if(mode=="protect") inputType=129; if(mode=="image") inputType=2 }
 workspaceDialog(this).setTitle("$count pages · $mode").setView(e).setPositiveButton(tr("Create copy")){_,_-> runAdvancedPdf(paths[i],mode,e.text.toString()) }.setNegativeButton(tr("Cancel"),null).show()
 } }.show()
 }
 private fun runAdvancedPdf(path:String,mode:String,value:String){ safely {
 require(value.isNotBlank()){ "Enter a value" }
 val out=File(filesDir,"PDF-${mode}-${System.nanoTime()}.${if(mode=="image") "png" else "pdf"}")
 try {
 if(mode=="image"){
 android.os.ParcelFileDescriptor.open(File(path),android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
 android.graphics.pdf.PdfRenderer(fd).use { renderer ->
 val index=value.trim().toInt()-1; require(index in 0 until renderer.pageCount){"Invalid page"}
 renderer.openPage(index).use { page -> val scale=minOf(2f,2400f/maxOf(page.width,page.height)); val bitmap=Bitmap.createBitmap(maxOf(1,(page.width*scale).toInt()),maxOf(1,(page.height*scale).toInt()),Bitmap.Config.ARGB_8888); try { bitmap.eraseColor(Color.WHITE); page.render(bitmap,null,null,android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); out.outputStream().use { require(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) } } finally { bitmap.recycle() } }
 } }
 } else com.tom_roush.pdfbox.pdmodel.PDDocument.load(File(path)).use { doc ->
 when(mode){
 "protect" -> { require(value.length>=8){"Use at least 8 characters"}; val owner=java.util.UUID.randomUUID().toString(); val policy=com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy(owner,value,com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission()); policy.encryptionKeyLength=256; doc.protect(policy); doc.save(out) }
 "watermark" -> { require(value.length<=80 && value.all { it.code in 32..126 }){"Use up to 80 English characters"}; for(page in doc.pages){ com.tom_roush.pdfbox.pdmodel.PDPageContentStream(doc,page,com.tom_roush.pdfbox.pdmodel.PDPageContentStream.AppendMode.APPEND,true,true).use { stream -> stream.beginText(); stream.setFont(com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA_BOLD,18f); stream.setNonStrokingColor(120,120,120); stream.newLineAtOffset(page.cropBox.lowerLeftX+20f,page.cropBox.lowerLeftY+30f); stream.showText(value); stream.endText() } }; doc.save(out) }
 else -> { val indices=value.split(',').map { it.trim().toInt()-1 }; require(indices.all { it in 0 until doc.numberOfPages } && indices.distinct().size==indices.size){"Invalid or duplicate page number"}; if(mode=="reorder") require(indices.size==doc.numberOfPages){"Include every page exactly once"}; val order=if(mode=="delete") (0 until doc.numberOfPages).filterNot { it in indices } else indices; require(order.isNotEmpty()){"Keep at least one page"}; com.tom_roush.pdfbox.pdmodel.PDDocument().use { result -> order.forEach { result.importPage(doc.getPage(it)) }; result.save(out) } }
 }
 }
 registerFile(out); show("Files")
 } catch(e:Exception){out.delete();throw e}
 } }
 private fun selectPdfs(split:Boolean,rotate:Boolean=false){ val names=mutableListOf<String>(); val paths=mutableListOf<String>(); store.readableDatabase.rawQuery("SELECT name,path FROM documents ORDER BY created DESC",null).use { c -> while(c.moveToNext()) if(c.getString(0).endsWith(".pdf",true)){names.add(c.getString(0));paths.add(c.getString(1))} }; if(names.isEmpty()){Toast.makeText(this,"Import PDFs first",Toast.LENGTH_SHORT).show();return}; val chosen=mutableListOf<Int>(); if(split||rotate){ workspaceDialog(this).setTitle(tr("Select PDF")).setItems(names.toTypedArray()){_,i -> if(rotate) transformPdf(listOf(paths[i]),null,true) else { val e=EditText(this).apply { inputType=2; hint="Page number (1-based)" }; workspaceDialog(this).setTitle(tr("Extract page")).setView(e).setPositiveButton(tr("Extract")){_,_-> e.text.toString().toIntOrNull()?.let { transformPdf(listOf(paths[i]),it,false) } }.setNegativeButton(tr("Cancel"),null).show() } }.show() } else workspaceDialog(this).setTitle(tr("Select PDFs in merge order")).setMultiChoiceItems(names.toTypedArray(),null){_,i,checked -> if(checked) chosen.add(i) else chosen.remove(i) }.setPositiveButton(tr("Merge")){_,_-> if(chosen.isNotEmpty()) transformPdf(chosen.map { paths[it] },null,false) }.setNegativeButton(tr("Cancel"),null).show() }
 private fun transformPdf(paths:List<String>,page:Int?,rotate:Boolean){ safely { val out=File(filesDir,"PDF-${System.nanoTime()}.pdf"); val doc=com.tom_roush.pdfbox.pdmodel.PDDocument(); try { paths.forEach { path -> com.tom_roush.pdfbox.pdmodel.PDDocument.load(File(path)).use { src -> val indexes=if(page==null) (0 until src.numberOfPages).toList() else listOf(page-1); indexes.forEach { i -> require(i in 0 until src.numberOfPages){"Invalid page number"}; val imported=doc.importPage(src.getPage(i)); if(rotate) imported.rotation=(imported.rotation+90)%360 } } }; doc.save(out) } finally { doc.close() }; registerFile(out); show("Files") } }
 private var ocrLanguage="eng"
 private var ocrBusy=false
 private val ocrPicker=registerForActivityResult(ActivityResultContracts.GetContent()){ uri -> if(uri!=null && !ocrBusy) {
  val language=ocrLanguage
  ocrBusy=true
  Toast.makeText(this,"Recognizing text…",Toast.LENGTH_SHORT).show()
  if(language=="ben") {
   Thread {
    val result=runCatching { BengaliOcr.read(this,uri) }
    runOnUiThread { ocrBusy=false; if(!isFinishing && !isDestroyed) result.fold({ showOcrResult(it) },{ Toast.makeText(this,it.message ?: "OCR failed",Toast.LENGTH_LONG).show() }) }
   }.start()
  } else {
   try {
    val image=com.google.mlkit.vision.common.InputImage.fromFilePath(this,uri)
    val client=if(language=="hin") com.google.mlkit.vision.text.TextRecognition.getClient(com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions.Builder().build()) else com.google.mlkit.vision.text.TextRecognition.getClient(com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS)
    client.process(image).addOnSuccessListener { if(!isFinishing && !isDestroyed) showOcrResult(it.text) }.addOnFailureListener { if(!isFinishing && !isDestroyed) Toast.makeText(this,it.message,Toast.LENGTH_LONG).show() }.addOnCompleteListener { ocrBusy=false; client.close() }
   } catch(e:Exception){ ocrBusy=false; Toast.makeText(this,e.message,Toast.LENGTH_LONG).show() }
  }
 } }
 private fun pickOcr(language:String){ if(ocrBusy){ Toast.makeText(this,"Recognition is already running",Toast.LENGTH_SHORT).show(); return }; ocrLanguage=language; ocrPicker.launch("image/*") }
 private fun showOcrResult(value:String){
 if(workspaceLocked()){enforceAppLock();return}
  show("OCR")
  section(tr("OCR result"),"Review and correct the recognized text before saving")
  val e=field(tr("Recognized text"),value).apply { minLines=6; gravity=android.view.Gravity.TOP; inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE }
  content.addView(e)
  content.addView(button(tr("Copy text")){ (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("OCR",e.text)) })
  content.addView(button(tr("Save as note")){edit(null,"OCR text",e.text.toString())})
  content.addView(button(tr("Export UTF-8 text")){ safely { val f=File(filesDir,"OCR-${System.nanoTime()}.txt"); f.writeText(e.text.toString(),Charsets.UTF_8); registerFile(f); show("Files") } })
  content.addView(button(tr("Share text")){ startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,e.text.toString()),"Share OCR text")) })
 }

 private val picker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri -> if(uri!=null) { try { contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }?.let { addScanPage(it) } } catch(e:Exception){ Toast.makeText(this,e.message,Toast.LENGTH_LONG).show() } } }
 private var vaultUnlocked=false
 private var appAuthenticated=false
 private var appAuthPending=false
 private var lockVisible=false
 private var backgroundAt=0L
 private val workspaceDialogs=java.util.Collections.newSetFromMap(java.util.WeakHashMap<androidx.appcompat.app.AlertDialog,Boolean>())
 private fun workspaceLocked()=settingsPrefs.getBoolean("app_lock",false) && !appAuthenticated
 private fun workspaceDialog(context:Context):MaterialAlertDialogBuilder = object:MaterialAlertDialogBuilder(if(uiDark && !dark) android.view.ContextThemeWrapper(context,R.style.Theme_App_DarkDialog) else context){
  override fun create():androidx.appcompat.app.AlertDialog {
   val dialog=super.create()
   workspaceDialogs.add(dialog)
   dialog.setOnShowListener { if(workspaceLocked()) dialog.dismiss() else if(settingsPrefs.getBoolean("app_lock",false) || screen=="Private Vault" || settingsPrefs.getBoolean("secure_all",false)) dialog.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE) }
   return dialog
  }
 }
 private val appAuth=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){ result ->
  appAuthPending=false
  if(result.resultCode==RESULT_OK){ appAuthenticated=true; backgroundAt=0L; lockVisible=false; show("Home") }
  else { appAuthenticated=false; enforceAppLock() }
 }
 private fun unlockWithBiometrics(){
  if(appAuthPending) return
  val manager=androidx.biometric.BiometricManager.from(this)
  val allowed=androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
  if(manager.canAuthenticate(allowed)!=androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS){ Toast.makeText(this,"No strong biometric enrolled. Use device screen lock.",Toast.LENGTH_LONG).show(); return }
  val prompt=androidx.biometric.BiometricPrompt(this,androidx.core.content.ContextCompat.getMainExecutor(this),object:androidx.biometric.BiometricPrompt.AuthenticationCallback(){
   override fun onAuthenticationSucceeded(result:androidx.biometric.BiometricPrompt.AuthenticationResult){ appAuthPending=false; if(!workspaceLocked() || isFinishing || isDestroyed) return; appAuthenticated=true; backgroundAt=0L; lockVisible=false; show("Home") }
   override fun onAuthenticationError(errorCode:Int,errString:CharSequence){ appAuthPending=false; if(!isFinishing && !isDestroyed) Toast.makeText(this@MainActivity,errString,Toast.LENGTH_SHORT).show() }
  })
  appAuthPending=true
  try { prompt.authenticate(androidx.biometric.BiometricPrompt.PromptInfo.Builder().setTitle(tr("Unlock workspace")).setAllowedAuthenticators(allowed).setNegativeButtonText("Cancel").build()) } catch(e:Exception){ appAuthPending=false; Toast.makeText(this,"Biometric authentication unavailable",Toast.LENGTH_SHORT).show() }
 }
 private fun pinHash(pin:CharArray,salt:ByteArray):ByteArray {
  val spec=javax.crypto.spec.PBEKeySpec(pin,salt,210000,256)
  return try { javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded } finally { spec.clearPassword(); pin.fill('\u0000') }
 }
 private fun pinField()=EditText(this).apply { inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD; filters=arrayOf(android.text.InputFilter.LengthFilter(12)); hint="6–12 digit PIN" }
 private fun configurePin(){
  val a=pinField(); val b=pinField(); b.hint="Confirm PIN"
  val layout=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(24),0,dp(24),0); addView(a); addView(b) }
  workspaceDialog(this).setTitle(tr("Set or change workspace PIN")).setView(layout).setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Save")){_,_->
   val pin=a.text.toString(); if(pin.length !in 6..12 || pin!=b.text.toString()){Toast.makeText(this,"PIN must match and contain 6–12 digits",Toast.LENGTH_LONG).show()} else {
    val salt=ByteArray(32).apply { java.security.SecureRandom().nextBytes(this) }
    val hash=pinHash(pin.toCharArray(),salt)
    settingsPrefs.edit().putString("pin_salt",android.util.Base64.encodeToString(salt,2)).putString("pin_hash",android.util.Base64.encodeToString(hash,2)).remove("pin_until").remove("pin_failures").apply()
    show("Security")
   }; a.text.clear(); b.text.clear()
  }.show()
 }
 private fun unlockWithPin(){
  if(appAuthPending || !workspaceLocked()) return
  val now=System.currentTimeMillis()
  if(now<settingsPrefs.getLong("pin_until",0L)){Toast.makeText(this,"PIN temporarily locked. Use device authentication or wait.",Toast.LENGTH_LONG).show();return}
  val field=pinField()
  val dialog=MaterialAlertDialogBuilder(this).setTitle(tr("Workspace PIN")).setView(field).setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Unlock")){_,_->
   if(!workspaceLocked()) return@setPositiveButton
   val valid=try { val salt=android.util.Base64.decode(settingsPrefs.getString("pin_salt",""),2); val expected=android.util.Base64.decode(settingsPrefs.getString("pin_hash",""),2); expected.size==32 && java.security.MessageDigest.isEqual(expected,pinHash(field.text.toString().toCharArray(),salt)) } catch(e:Exception){false}
   field.text.clear()
   if(valid){settingsPrefs.edit().remove("pin_failures").remove("pin_until").apply();appAuthenticated=true;backgroundAt=0L;lockVisible=false;show("Home")} else {
    val failures=settingsPrefs.getInt("pin_failures",0)+1
    settingsPrefs.edit().putInt("pin_failures",if(failures>=5) 0 else failures).putLong("pin_until",if(failures>=5) System.currentTimeMillis()+60000L else 0L).commit()
    Toast.makeText(this,if(failures>=5) "PIN locked for 60 seconds" else "Incorrect PIN",Toast.LENGTH_SHORT).show()
   }
  }.create()
  dialog.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
  dialog.show()
 }
 private fun updateSecureFlag(){
  if(screen=="Private Vault" || settingsPrefs.getBoolean("secure_all",false) || settingsPrefs.getBoolean("app_lock",false)) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
 }
 private fun enforceAppLock(){
  if(!workspaceLocked() || isFinishing || isDestroyed || lockVisible) return
  updateSecureFlag()
  vaultUnlocked=false
  workspaceDialogs.toList().forEach { it.dismiss() }
  currentFocus?.let { (getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).hideSoftInputFromWindow(it.windowToken,0); it.clearFocus() }
  lockVisible=true
  screen="Locked"
  // Keep callback output detached from the visible authentication screen.
  if(::content.isInitialized) content.removeAllViews()
  content=LinearLayout(this)
  val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=android.view.Gravity.CENTER; setBackgroundColor(canvasColor) }
  ViewCompat.setOnApplyWindowInsetsListener(root){v,i-> val b=i.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()); v.setPadding(b.left+dp(24),b.top+dp(24),b.right+dp(24),b.bottom+dp(24)); i }
  root.addView(ImageView(this).apply { setImageResource(R.drawable.logo); contentDescription="App logo" },LinearLayout.LayoutParams(dp(88),dp(88)))
  root.addView(text(tr("MR Smart Notes"),26f).apply { gravity=17; setTypeface(workspaceTypeface(),android.graphics.Typeface.BOLD) })
  root.addView(iconView("Private Vault",accent,48))
  root.addView(text(tr("App locked"),22f).apply { gravity=17; setTypeface(workspaceTypeface(),android.graphics.Typeface.BOLD) })
  root.addView(text(tr("Authenticate to access your workspace"),14f).apply { gravity=17 })
  root.addView(button(tr("Unlock")){ if(!appAuthPending){
   val km=getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
   val intent=km.createConfirmDeviceCredentialIntent("Unlock workspace","Confirm your device screen lock")
   if(intent!=null){ appAuthPending=true; try { appAuth.launch(intent) } catch(e:Exception){ appAuthPending=false; Toast.makeText(this,"Unable to open device authentication",Toast.LENGTH_LONG).show() } } else Toast.makeText(this,"Restore a secure device screen lock in Android settings",Toast.LENGTH_LONG).show()
  } },LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(20) })
  root.addView(compact(tr("Fingerprint / biometric unlock")){unlockWithBiometrics()},LinearLayout.LayoutParams(-1,-2))
  if(settingsPrefs.contains("pin_hash")) root.addView(compact(tr("Unlock with PIN")){unlockWithPin()},LinearLayout.LayoutParams(-1,-2))
  root.addView(compact(tr("Exit")){finish()},LinearLayout.LayoutParams(-1,-2))
  screenRoot=root; setContentView(root); ViewCompat.requestApplyInsets(root)
  WindowCompat.getInsetsController(window,window.decorView).isAppearanceLightStatusBars=!uiDark
  WindowCompat.getInsetsController(window,window.decorView).isAppearanceLightNavigationBars=!uiDark
 }
 override fun onResume(){
  if(!appAuthPending && backgroundAt>0 && android.os.SystemClock.elapsedRealtime()-backgroundAt>=settingsPrefs.getLong("lock_delay",0L)) appAuthenticated=false
  backgroundAt=0L
  super.onResume(); privateImportForeground=true; enforceAppLock()
 }
 private fun securityScreen(){
  section(tr("Security"),"Device authentication and privacy")
  content.addView(actionCard(tr("App lock"),if(settingsPrefs.getBoolean("app_lock",false)) "Enabled" else "Disabled","Private Vault",accent){
   val km=getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
   if(!settingsPrefs.getBoolean("app_lock",false) && !km.isDeviceSecure){Toast.makeText(this,"Set a secure Android screen lock first",Toast.LENGTH_LONG).show()} else {val enable=!settingsPrefs.getBoolean("app_lock",false); settingsPrefs.edit().putBoolean("app_lock",enable).apply(); appAuthenticated=false; show("Security"); enforceAppLock()}
  })
  content.addView(actionCard(tr("Custom PIN"),if(settingsPrefs.contains("pin_hash")) "Change PIN" else "Set PIN (optional)","Private Vault",accent){configurePin()})
  if(settingsPrefs.contains("pin_hash")) content.addView(actionCard(tr("Remove PIN"),"Keep device authentication","Private Vault",accent){workspaceDialog(this).setTitle(tr("Remove workspace PIN?")).setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Remove")){_,_->settingsPrefs.edit().remove("pin_hash").remove("pin_salt").remove("pin_failures").remove("pin_until").apply();show("Security")}.show()})
  content.addView(actionCard(tr("Auto lock"),"After leaving the app","Private Vault",accent){ val delays=longArrayOf(0,30000,60000,300000); workspaceDialog(this).setTitle(tr("Auto lock delay")).setSingleChoiceItems(arrayOf("Immediately","30 seconds","1 minute","5 minutes"),delays.indexOf(settingsPrefs.getLong("lock_delay",0L)).coerceAtLeast(0)){d,i->settingsPrefs.edit().putLong("lock_delay",delays[i]).apply();d.dismiss();show("Security")}.setNegativeButton(tr("Cancel"),null).show() })
  content.addView(actionCard(tr("Screenshot protection"),if(settingsPrefs.getBoolean("secure_all",false)) "Entire workspace" else "Private Vault only","Private Vault",accent){settingsPrefs.edit().putBoolean("secure_all",!settingsPrefs.getBoolean("secure_all",false)).apply();show("Security")})
  content.addView(button(tr("Lock now")){ val km=getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager; if(!km.isDeviceSecure){Toast.makeText(this,"Set a secure Android screen lock first",Toast.LENGTH_LONG).show()} else {settingsPrefs.edit().putBoolean("app_lock",true).apply(); vaultUnlocked=false;appAuthenticated=false;enforceAppLock()} })
 }

 private val vaultFile by lazy { File(noBackupFilesDir,"private-notes.enc") }
 private fun vaultKey(): javax.crypto.SecretKey {
  val ks=java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
  (ks.getKey("mr_vault_v1",null) as? javax.crypto.SecretKey)?.let { return it }
  val generator=javax.crypto.KeyGenerator.getInstance("AES","AndroidKeyStore")
  generator.init(android.security.keystore.KeyGenParameterSpec.Builder("mr_vault_v1",android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT).setKeySize(256).setBlockModes("GCM").setEncryptionPaddings("NoPadding").setUserAuthenticationRequired(true).setUserAuthenticationValidityDurationSeconds(30).build())
  return generator.generateKey()
 }
 private val privateFiles by lazy { PrivateFiles(this) }
 private var vaultPending: (() -> Unit)? = null
 private fun authenticateVault(action: (() -> Unit)? = null){
  val km=getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
  val intent=km.createConfirmDeviceCredentialIntent("Private vault","Confirm your device screen lock")
  if(intent==null){Toast.makeText(this,"Set a secure device screen lock first",Toast.LENGTH_LONG).show();return}
  vaultPending=action; vaultAuth.launch(intent)
 }
 private val vaultAuth=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){ result ->
  val pending=vaultPending; vaultPending=null
  if(result.resultCode==RESULT_OK){vaultUnlocked=true; safely { pending?.invoke() }; show("Private Vault")}
 }
 private val vaultCategories=listOf("Images","Videos","Audio","PDF","Documents","Archives","APK","Others")
 private var vaultFolder=""
 private var secureImport=false
 private fun vaultCategory(name:String):String=when(name.substringAfterLast('.',"").lowercase()){
  "jpg","jpeg","png","webp","heic","gif","bmp"->"Images"
  "mp4","mkv","avi","mov","webm","3gp"->"Videos"
  "mp3","wav","m4a","aac","ogg","flac"->"Audio"
  "pdf"->"PDF"
  "doc","docx","xls","xlsx","ppt","pptx","txt","csv","odt"->"Documents"
  "zip","rar","7z","tar","gz"->"Archives"
  "apk","xapk"->"APK"
  else->"Others"
 }
 @Volatile private var privateImportBusy=false
 @Volatile private var privateImportForeground=false
 private var privateImportProgress:android.app.ProgressDialog?=null
 private fun startPrivateImport(){
  if(privateImportBusy){Toast.makeText(this,"Import already running",Toast.LENGTH_SHORT).show();return}
  workspaceDialog(this).setTitle("Import to ${vaultFolder.ifEmpty { "automatic folders" }}").setItems(arrayOf("Normal import · keep originals","Secure import · remove originals")){_,i->
   secureImport=i==1
   if(secureImport) workspaceDialog(this).setTitle(tr("Remove original files?")).setMessage("Only verified encrypted copies will qualify for removal. Android or the file provider may refuse deletion. This is not secure erasure.").setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Select files")){_,_->privateImport.launch(arrayOf("*/*"))}.show()
   else privateImport.launch(arrayOf("*/*"))
  }.show()
 }
 private val privateImport=registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){ uris ->
  val secure=secureImport; val folder=vaultFolder; secureImport=false
  if(uris.isNotEmpty()) authenticateVault {
   if(privateImportBusy) return@authenticateVault
   privateImportBusy=true
   val selected=uris.distinct()
   val progress=android.app.ProgressDialog(this).apply { setTitle("Importing private files"); setProgressStyle(android.app.ProgressDialog.STYLE_HORIZONTAL); max=selected.size; setCancelable(false); show() }
   privateImportProgress=progress
   Thread {
   var saved=0; var removed=0; var failed=0
   selected.forEachIndexed { index,uri ->
    if(!privateImportForeground){failed++;return@forEachIndexed}
    try {
     val name=contentResolver.query(uri,arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),null,null,null)?.use { if(it.moveToFirst()) it.getString(0) else null } ?: "File"
     privateFiles.importFile(uri,folder.ifEmpty { vaultCategory(name) },secure); saved++
     if(secure && privateImportForeground){ try { if(android.provider.DocumentsContract.isDocumentUri(this,uri) && android.provider.DocumentsContract.deleteDocument(contentResolver,uri)) removed++ } catch(_:Exception){} }
    } catch(_:Exception){failed++}
    runOnUiThread { if(!isDestroyed && progress.isShowing) progress.progress=index+1 }
   }
   runOnUiThread { privateImportBusy=false; privateImportProgress=null; if(!isFinishing && !isDestroyed){ progress.dismiss(); if(screen=="Private Vault" && privateImportForeground && !workspaceLocked()) show("Private Vault")
   if(!privateImportForeground || workspaceLocked() || !vaultUnlocked) return@runOnUiThread
   workspaceDialog(this).setTitle(tr("Import report")).setMessage("Saved: $saved\nFailed: $failed"+if(secure) "\nOriginals removed: $removed\nSaved copies with originals retained: ${saved-removed}" else "\nOriginals kept on device").setPositiveButton(tr("OK"),null).show()
   } }
   }.start()
  }
 }
 private var privateExportId: String?=null
 private val privateExport=registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){ uri ->
  val id=privateExportId; privateExportId=null
  if(uri!=null && id!=null) authenticateVault { privateFiles.exportFile(id,uri); Toast.makeText(this,"Exported outside vault",Toast.LENGTH_LONG).show() }
 }
 private fun vaultBackupPassword(uri:android.net.Uri,restore:Boolean){
  val password=field(tr("Backup password")).apply { inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD }
  workspaceDialog(this).setTitle(if(restore) "Restore encrypted files" else "Create encrypted file backup").setMessage(if(restore) "Files are imported as new copies. Existing files remain unchanged." else "Use a strong password. Lost passwords cannot be recovered. Private notes are not included.").setView(password).setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Continue")){_,_->
   val secret=password.text.toString().toCharArray(); password.text.clear()
   if(secret.size<12){secret.fill('\u0000'); Toast.makeText(this,"Use at least 12 characters",Toast.LENGTH_LONG).show()} else authenticateVault {
    try { if(restore) privateFiles.restoreBackup(uri,secret) else privateFiles.backup(uri,secret); Toast.makeText(this,if(restore) "Private files restored" else "Encrypted backup saved",Toast.LENGTH_LONG).show() } finally { secret.fill('\u0000') }
   }
  }.show()
 }
 private val vaultBackupCreate=registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->if(uri!=null) vaultBackupPassword(uri,false)}
 private val vaultBackupOpen=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null) vaultBackupPassword(uri,true)}
 private val noteBackupCreate=registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->if(uri!=null) noteBackupPassword(uri,false)}
 private val noteBackupOpen=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null) noteBackupPassword(uri,true)}
 private fun noteBackupPassword(uri:android.net.Uri,restore:Boolean){
  val password=field(tr("Backup password")).apply { inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD }
  workspaceDialog(this).setTitle(if(restore) "Restore private notes" else "Backup private notes").setMessage(if(restore) "Recovered text will be appended to your existing saved private notes." else "Backs up saved private notes only. Keep the password safe.").setView(password).setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Continue")){_,_->
   val secret=password.text.toString().toCharArray(); password.text.clear()
   if(secret.size<12){secret.fill('\u0000');Toast.makeText(this,"Use at least 12 characters",Toast.LENGTH_LONG).show()} else authenticateVault {
    try {
     if(restore){
      val recovered=PrivateNoteBackup.read(this,uri,secret)
      try { val old=readSavedPrivateNote(); try { val combined=if(old.isEmpty()) recovered.copyOf() else old+"\n\n--- Restored notes ---\n".toByteArray()+recovered; try { savePrivateNoteBytes(combined) } finally { combined.fill(0) } } finally { old.fill(0) } } finally { recovered.fill(0) }
     } else { val data=readSavedPrivateNote(); try { PrivateNoteBackup.write(this,uri,secret,data) } finally { data.fill(0) } }
     Toast.makeText(this,if(restore) "Private notes restored" else "Private notes backup saved",Toast.LENGTH_LONG).show()
    } finally { secret.fill('\u0000') }
   }
  }.show()
 }
 private fun readSavedPrivateNote():ByteArray {
  if(!vaultFile.exists()) return ByteArray(0)
  require(vaultFile.length() in 28L..(PrivateNoteBackup.MAX.toLong()+28)) { "Private notes exceed backup limit" }
  val bytes=vaultFile.readBytes(); val cipher=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
  cipher.init(javax.crypto.Cipher.DECRYPT_MODE,vaultKey(),javax.crypto.spec.GCMParameterSpec(128,bytes.copyOfRange(0,12)))
  return cipher.doFinal(bytes,12,bytes.size-12)
 }
 private fun savePrivateNoteBytes(data:ByteArray){
  require(data.size<=PrivateNoteBackup.MAX){"Combined notes exceed backup limit"}
  val cipher=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");cipher.init(javax.crypto.Cipher.ENCRYPT_MODE,vaultKey())
  val encrypted=cipher.doFinal(data);val atomic=android.util.AtomicFile(vaultFile);val out=atomic.startWrite()
  try {out.write(cipher.iv);out.write(encrypted);atomic.finishWrite(out)} catch(e:Exception){atomic.failWrite(out);throw e}
 }
 private var privatePreviewDialog: android.app.Dialog?=null
 private fun previewPrivateImage(id:String){
  val bitmap=privateFiles.previewImage(id)
  val image=ImageView(this).apply { adjustViewBounds=true;setImageBitmap(bitmap) }
  val dialog=workspaceDialog(this).setTitle(tr("Private image preview")).setView(image).setPositiveButton(tr("Close"),null).create()
  privatePreviewDialog=dialog
  dialog.setOnDismissListener { image.setImageDrawable(null);bitmap.recycle();privatePreviewDialog=null }
  dialog.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
  dialog.show()
  dialog.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
 }
 private fun previewPrivatePdf(id:String){
  val doc=privateFiles.openPreviewPdf(id)
  var bitmap:Bitmap?=null
  try {
   val count=doc.numberOfPages; require(count>0){"Empty PDF"}
   val renderer=com.tom_roush.pdfbox.rendering.PDFRenderer(doc)
   val image=ImageView(this).apply { adjustViewBounds=true }
   val label=text(tr("")); var index=0
   fun render(){
    val page=doc.getPage(index); val box=page.cropBox
    val dimension=maxOf(box.width,box.height); require(dimension.isFinite() && dimension>0f){"Invalid page size"}
    val next=renderer.renderImage(index,minOf(2f,1600f/dimension))
    image.setImageBitmap(next); bitmap?.recycle(); bitmap=next
    label.text="Page ${index+1} / $count"
   }
   val layout=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; addView(label); addView(image); addView(button(tr("Previous page")){ if(index>0) safely { index--;render() } }); addView(button(tr("Next page")){ if(index<count-1) safely { index++;render() } }) }
   render()
   val dialog=workspaceDialog(this).setTitle(tr("Private PDF preview")).setView(layout).setPositiveButton(tr("Close"),null).create()
   privatePreviewDialog=dialog
   dialog.setOnDismissListener { image.setImageDrawable(null);bitmap?.recycle();bitmap=null;doc.close();privatePreviewDialog=null }
   dialog.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
   dialog.show()
   dialog.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
  } catch(e:Exception){ bitmap?.recycle();doc.close();throw e }
 }
 private fun privateFileControls(){
  section(tr("Private files"),"Encrypted copies · any file type · up to 512 MB each")
  val entries=privateFiles.entries()
  val storedPaths=privateFiles.folderPaths()
  val paths=entries.associate { it.id to (storedPaths[it.id] ?: vaultCategory(it.name)) }
  var selectedFolder=vaultFolder
  val folderNames=(listOf("")+vaultCategories+(paths.values+privateFiles.customFolders()).flatMap { path -> val parts=path.split("/"); parts.indices.map { parts.take(it+1).joinToString("/") } }).distinct()
  content.addView(tools(compact(tr("+ Import")){startPrivateImport()},compact(tr("Backup / Restore")){
   workspaceDialog(this).setTitle(tr("Vault backup & restore")).setItems(arrayOf("Backup private notes","Restore private notes","Backup encrypted files","Restore encrypted files")){_,i->when(i){0->noteBackupCreate.launch("MR-PrivateNotes-${System.currentTimeMillis()}.mrnotes");1->noteBackupOpen.launch(arrayOf("*/*"));2->vaultBackupCreate.launch("MR-Vault-${System.currentTimeMillis()}.mrvault");3->vaultBackupOpen.launch(arrayOf("*/*"))}}.show()
  },compact(tr("Lock")){vaultUnlocked=false;vaultFolder="";show("Private Vault")}))
  val folderButton=compact("Folder: ${selectedFolder.ifEmpty { "All files" }}"){}
  content.addView(folderButton)
  if(vaultFolder.isEmpty()) vaultCategories.chunked(3).forEach { group -> content.addView(tools(*group.map { category -> tile(category,"${paths.values.count { it==category || it.startsWith(category+"/") }} files",richColor(category),when(category){"Images"->"Image";"PDF"->"PDF Tools";"Videos"->"Video";"Audio"->"Audio";"Documents"->"Notes";"Archives"->"Archive";"APK"->"APK";else->"Files"},true){vaultFolder=category;show("Private Vault")} }.toTypedArray())) }
  content.addView(tools(compact(tr("All files")){vaultFolder="";show("Private Vault")},compact(tr("Custom folder")){
   val input=field(tr("Folder / Subfolder"),vaultFolder)
   workspaceDialog(this).setTitle(tr("Import into custom folder")).setView(input).setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Open")){_,_->val path=input.text.toString().trim().trim('/'); if(path.isNotEmpty() && path.length<=240 && path.split('/').all { it.isNotBlank() && it!="." && it!=".." && it.none { ch->ch.isISOControl() || ch==92.toChar() } }) {safely { privateFiles.createFolder(path); vaultFolder=path;show("Private Vault") }}}.show()
  }))
  content.addView(text("${entries.size} private files · ${android.text.format.Formatter.formatFileSize(this,entries.sumOf { it.size })} stored",14f))
  val search=field(tr("Search private files"))
  search.inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
  content.addView(search)
  val results=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
  content.addView(results)
  fun render(query:String){
   results.removeAllViews()
   val filtered=entries.filter { item -> val path=paths[item.id].orEmpty(); (vaultTypeFilter=="All types" || vaultCategory(item.name)==vaultTypeFilter) && (selectedFolder.isEmpty() || path==selectedFolder || path.startsWith(selectedFolder+"/")) && (item.name.contains(query.trim(),ignoreCase=true) || path.contains(query.trim(),ignoreCase=true)) }
   val matches=when(vaultSort){1->filtered.sortedBy { it.name.lowercase() };2->filtered.sortedByDescending { it.size };else->filtered}; var gridRow:LinearLayout?=null
   if(matches.isNotEmpty()) results.addView(compact("Select files (${matches.size})"){
    val checked=BooleanArray(matches.size)
    workspaceDialog(this).setTitle(tr("Select private files")).setMultiChoiceItems(matches.map { it.name }.toTypedArray(),checked){_,i,value->checked[i]=value}.setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Continue")){_,_->
     val chosen=matches.filterIndexed { i,_->checked[i] }
     if(chosen.isNotEmpty()) workspaceDialog(this).setTitle("${chosen.size} selected").setItems(arrayOf("Move to folder","Delete files")){_,action->
      if(action==0){val input=field(tr("Folder / Subfolder"),vaultFolder);workspaceDialog(this).setTitle(tr("Move selected files")).setView(input).setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Move")){_,_->authenticateVault { safely { chosen.forEach { privateFiles.moveToFolder(it.id,input.text.toString()) };show("Private Vault") } }}.show()}
      else workspaceDialog(this).setTitle("Delete ${chosen.size} private files?").setMessage("This cannot be undone.").setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Delete")){_,_->authenticateVault { var failed=0;chosen.forEach { try { privateFiles.delete(it.id) } catch(_:Exception){failed++} };show("Private Vault");Toast.makeText(this,"Deleted: ${chosen.size-failed}; failed: $failed",Toast.LENGTH_LONG).show() }}.show()
     }.show()
    }.show()
   })
   if(matches.isEmpty()) results.addView(text(if(entries.isEmpty()) "No private files" else "No matching private files"))
   matches.forEach { item -> val card=actionCard(item.name,"${paths[item.id] ?: "Root"} · Encrypted file · ${android.text.format.Formatter.formatFileSize(this,item.size)}",when(vaultCategory(item.name)){"Images"->"Image";"PDF"->"PDF Tools";"Documents"->"Notes";"Videos"->"Video";"Audio"->"Audio";"Archives"->"Archive";"APK"->"APK";else->"Files"},richColor(vaultCategory(item.name))){
   workspaceDialog(this).setTitle(item.name).setItems(arrayOf("Export decrypted copy","Delete encrypted file","Secure image preview","Secure PDF preview","Move to folder")){_,i->
    if(i==0) workspaceDialog(this).setTitle(tr("Export outside vault?")).setMessage("The exported copy is not encrypted by this app.").setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Export")){_,_->privateExportId=item.id;privateExport.launch(item.name)}.show()
    else if(i==2) authenticateVault { previewPrivateImage(item.id) }
    else if(i==3) authenticateVault { previewPrivatePdf(item.id) }
    else if(i==4) {
     val input=field(tr("Folder / Subfolder")).apply { setText(paths[item.id].orEmpty()) }
     workspaceDialog(this).setTitle(tr("Move to private folder")).setMessage("Use / for subfolders. Leave blank for root. Folder labels are included in new encrypted file backups.").setView(input).setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Move")){_,_-> val path=input.text.toString(); authenticateVault { privateFiles.moveToFolder(item.id,path); show("Private Vault") } }.show()
    }
    else workspaceDialog(this).setTitle(tr("Delete private file?")).setMessage("This cannot be undone.").setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Delete")){_,_->authenticateVault { privateFiles.delete(item.id) }}.show()
   }.show()
   }; if(vaultGrid){ val row=gridRow?.takeIf { it.childCount<2 } ?: LinearLayout(this).also { results.addView(it); gridRow=it }; row.addView(card,LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(dp(2),dp(2),dp(2),dp(2)) }) } else results.addView(card) }
  }
  content.addView(tools(compact(if(vaultGrid) "List view" else "Grid view"){vaultGrid=!vaultGrid;show("Private Vault")},compact(tr("Sort")){workspaceDialog(this).setTitle(tr("Sort private files")).setSingleChoiceItems(arrayOf("Default","Name A-Z","Largest first"),vaultSort){d,i->vaultSort=i;d.dismiss();render(search.text.toString())}.show()}),content.indexOfChild(results))
  content.addView(compact("Type: $vaultTypeFilter"){ val types=listOf("All types")+vaultCategories; workspaceDialog(this).setTitle(tr("Filter private files")).setItems(types.toTypedArray()){_,i->vaultTypeFilter=types[i];show("Private Vault")}.show() },content.indexOfChild(results))
  folderButton.setOnClickListener { workspaceDialog(this).setTitle(tr("Private folders")).setItems(folderNames.map { it.ifEmpty { "All files" } }.toTypedArray()){_,i->selectedFolder=folderNames[i];vaultFolder=selectedFolder;folderButton.text="Folder: ${selectedFolder.ifEmpty { "All files" }}";render(search.text.toString())}.show() }
  render("")
  search.addTextChangedListener(object:android.text.TextWatcher {
   override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
   override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){render(s?.toString().orEmpty())}
   override fun afterTextChanged(s:android.text.Editable?){}
  })
 }

 private fun vaultScreen(){
  section(tr("Private vault"),"Encrypted notes and files · device authentication")
  if(!vaultUnlocked){ content.addView(button(tr("Unlock with device screen lock")){
   val km=getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
   val intent=km.createConfirmDeviceCredentialIntent("Private vault","Confirm your device screen lock")
   if(intent!=null) vaultAuth.launch(intent) else Toast.makeText(this,"Set a secure device screen lock first",Toast.LENGTH_LONG).show()
  }); return }
  if(privateImportBusy){content.addView(text(tr("Private import in progress. Please wait."),14f));return}
  safely {
   privateFileControls()
   val cipher=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
   val key=vaultKey()
   val old=if(vaultFile.exists()){ val bytes=vaultFile.readBytes(); require(bytes.size>=28); cipher.init(javax.crypto.Cipher.DECRYPT_MODE,key,javax.crypto.spec.GCMParameterSpec(128,bytes.copyOfRange(0,12))); String(cipher.doFinal(bytes.copyOfRange(12,bytes.size)),Charsets.UTF_8) } else ""
   val editor=field(tr("Private notes"),old).apply { minLines=8; gravity=48; inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS }
   content.addView(editor)
   content.addView(button(tr("Encrypt and save")){ safely { val enc=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding"); enc.init(javax.crypto.Cipher.ENCRYPT_MODE,vaultKey()); val atomic=android.util.AtomicFile(vaultFile); val out=atomic.startWrite(); try { out.write(enc.iv); out.write(enc.doFinal(editor.text.toString().toByteArray(Charsets.UTF_8))); atomic.finishWrite(out) } catch(e:Exception){atomic.failWrite(out);throw e}; vaultUnlocked=false; show("Private Vault") } })
   content.addView(button(tr("Lock without saving")){vaultUnlocked=false;show("Private Vault")})
  }
 }
 override fun onStop(){ nativeCamera?.dismiss();nativeCamera=null; privateImportForeground=false; privateImportProgress?.dismiss(); privatePreviewDialog?.dismiss(); stopAudio(); cancelVoice(); super.onStop(); if(!appAuthPending){backgroundAt=android.os.SystemClock.elapsedRealtime(); if(settingsPrefs.getBoolean("app_lock",false) && settingsPrefs.getLong("lock_delay",0L)==0L){appAuthenticated=false; enforceAppLock()}}; if(vaultUnlocked){vaultUnlocked=false; if(screen=="Private Vault") show("Private Vault")} }
 private fun perspectiveCrop(index:Int){
  val displayed=pages[index]
  val source=scanOriginals[displayed]?:displayed
  val editor=DocumentCorners(this,source); editor.detect()
  val layout=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; addView(text(tr("Drag the four corners onto the document."))); addView(editor,LinearLayout.LayoutParams(-1,dp((resources.displayMetrics.heightPixels / resources.displayMetrics.density * .49f).toInt().coerceIn(240,540)))); addView(button(tr("Auto detect edges")){if(!editor.detect()) Toast.makeText(this@MainActivity,"Edges unclear; adjust corners manually",Toast.LENGTH_SHORT).show()}); addView(button(tr("Reset corners")){editor.reset()}) }
  workspaceDialog(this).setTitle(tr("Perspective correction")).setView(layout).setPositiveButton(tr("Apply")){_,_-> safely { val result=editor.correct(); cropOriginals[result]=cropOriginals[displayed]?:source; pages[index]=result; show("Scan") } }.setNegativeButton(tr("Cancel"),null).show()
 }
 private fun manualCrop(index:Int){
  val b=pages[index]; val layout=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(16),dp(8),dp(16),dp(8)) }
  val preview=ImageView(this).apply { setImageBitmap(b); scaleType=ImageView.ScaleType.FIT_CENTER }; layout.addView(preview,LinearLayout.LayoutParams(-1,dp(180)))
  val values=IntArray(4); val labels=listOf("Left","Top","Right","Bottom")
  labels.forEachIndexed { i,label -> val caption=text("$label: 0%"); layout.addView(caption); layout.addView(android.widget.SeekBar(this).apply { max=45; setOnSeekBarChangeListener(object:android.widget.SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(bar:android.widget.SeekBar?,progress:Int,fromUser:Boolean){ values[i]=progress; caption.text="$label: $progress%" }; override fun onStartTrackingTouch(bar:android.widget.SeekBar?){}; override fun onStopTrackingTouch(bar:android.widget.SeekBar?){} }) }) }
  workspaceDialog(this).setTitle(tr("Manual crop · trim edges")).setView(android.widget.ScrollView(this).apply { addView(layout) }).setPositiveButton(tr("Apply")){_,_-> safely { val x=b.width*values[0]/100; val y=b.height*values[1]/100; val w=b.width-x-b.width*values[2]/100; val h=b.height-y-b.height*values[3]/100; pages[index]=Bitmap.createBitmap(b,x,y,w,h); show("Scan") } }.setNegativeButton(tr("Cancel"),null).show()
 }
 private fun scanPreferences(){
  val names=arrayOf("Auto","Magic","B&W","Gray","Receipt","Soft")
  val panel=LinearLayout(this).apply {orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(8),dp(16),dp(8))}
  val auto=android.widget.CheckBox(this).apply {text="Auto enhance new pages";isChecked=settingsPrefs.getBoolean("scan_auto",true)}
  val filter=android.widget.Spinner(this).apply {adapter=android.widget.ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,names);setSelection(settingsPrefs.getInt("scan_filter",0).coerceIn(0,5))}
  val crop=android.widget.CheckBox(this).apply {text="Auto crop new pages";isChecked=settingsPrefs.getBoolean("scan_crop",true)}
  panel.addView(crop);panel.addView(auto);panel.addView(text(tr("Default filter")));panel.addView(filter)
  workspaceDialog(this).setTitle(tr("Scanner settings")).setView(panel).setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Save")){_,_->settingsPrefs.edit().putBoolean("scan_crop",crop.isChecked).putBoolean("scan_auto",auto.isChecked).putInt("scan_filter",filter.selectedItemPosition).apply()}.show()
 }
 private fun exportScanImage(index:Int){
  val bitmap=pages.getOrNull(index)?:return
  workspaceDialog(this).setTitle(tr("Export page image")).setItems(arrayOf("JPG · High quality","PNG · Lossless")){_,choice-> safely {
   val png=choice==1;val out=File(filesDir,"Scan-${System.nanoTime()}."+(if(png) "png" else "jpg"))
   try {out.outputStream().use {require(bitmap.compress(if(png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,95,it))};registerFile(out);Toast.makeText(this,"Image saved to Files",Toast.LENGTH_SHORT).show()}catch(e:Exception){out.delete();throw e}
  }}.setNegativeButton(tr("Cancel"),null).show()
 }
 private fun reorderScanPages(){
  val order=pages.toMutableList()
  val panel=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
  val list=androidx.recyclerview.widget.RecyclerView(this).apply { layoutManager=androidx.recyclerview.widget.LinearLayoutManager(this@MainActivity) }
  val adapter=object:androidx.recyclerview.widget.RecyclerView.Adapter<androidx.recyclerview.widget.RecyclerView.ViewHolder>(){
   override fun getItemCount()=order.size
   override fun onCreateViewHolder(parent:android.view.ViewGroup,viewType:Int):androidx.recyclerview.widget.RecyclerView.ViewHolder {
    val row=LinearLayout(parent.context).apply { gravity=android.view.Gravity.CENTER_VERTICAL; layoutParams=androidx.recyclerview.widget.RecyclerView.LayoutParams(-1,dp(88)); addView(ImageView(context).apply {scaleType=ImageView.ScaleType.FIT_CENTER},LinearLayout.LayoutParams(dp(76),dp(80)));addView(TextView(context),LinearLayout.LayoutParams(0,-2,1f));addView(TextView(context).apply{text="☰";textSize=24f},LinearLayout.LayoutParams(dp(44),-2)) }
    return object:androidx.recyclerview.widget.RecyclerView.ViewHolder(row){}
   }
   override fun onBindViewHolder(holder:androidx.recyclerview.widget.RecyclerView.ViewHolder,position:Int){val row=holder.itemView as LinearLayout;(row.getChildAt(0) as ImageView).setImageBitmap(order[position]);(row.getChildAt(1) as TextView).text="Page ${position+1}"}
  }
  list.adapter=adapter
  androidx.recyclerview.widget.ItemTouchHelper(object:androidx.recyclerview.widget.ItemTouchHelper.SimpleCallback(androidx.recyclerview.widget.ItemTouchHelper.UP or androidx.recyclerview.widget.ItemTouchHelper.DOWN,0){
   override fun onMove(rv:androidx.recyclerview.widget.RecyclerView,from:androidx.recyclerview.widget.RecyclerView.ViewHolder,to:androidx.recyclerview.widget.RecyclerView.ViewHolder):Boolean {val a=from.bindingAdapterPosition;val b=to.bindingAdapterPosition;if(a !in order.indices || b !in order.indices)return false;order.add(b,order.removeAt(a));adapter.notifyItemMoved(a,b);return true}
   override fun onSwiped(holder:androidx.recyclerview.widget.RecyclerView.ViewHolder,direction:Int){}
   override fun clearView(rv:androidx.recyclerview.widget.RecyclerView,holder:androidx.recyclerview.widget.RecyclerView.ViewHolder){super.clearView(rv,holder);adapter.notifyDataSetChanged()}
  }).attachToRecyclerView(list)
  panel.addView(text("Hold and drag pages to reorder"));panel.addView(list,LinearLayout.LayoutParams(-1,dp(350)))
  val snapshot=pages.toList()
  workspaceDialog(this).setTitle(tr("Reorder pages")).setView(panel).setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Apply")){_,_->if(pages.toList()==snapshot){val selected=pages.getOrNull(scanIndex);pages.clear();pages.addAll(order);scanIndex=order.indexOfFirst { it === selected }.coerceAtLeast(0);show("Scan")}else Toast.makeText(this,"Pages changed; please retry",Toast.LENGTH_SHORT).show()}.show()
 }
 private fun exportScanOptions(){
  workspaceDialog(this).setTitle(tr("PDF quality")).setItems(arrayOf("Original quality","High · JPEG 95%","Balanced · JPEG 80%","Small file · JPEG 55%")){_,i -> if(i==0) savePdf() else saveCompressedScan(when(i){1->95;2->80;else->55}) }.setNegativeButton(tr("Cancel"),null).show()
 }
 private fun saveCompressedScan(quality:Int){ safely {
  val out=File(filesDir,"Scan-${System.nanoTime()}.pdf")
  try { com.tom_roush.pdfbox.pdmodel.PDDocument().use { doc -> pages.forEach { b ->
   val page=com.tom_roush.pdfbox.pdmodel.PDPage(com.tom_roush.pdfbox.pdmodel.common.PDRectangle.A4); doc.addPage(page)
   val bytes=java.io.ByteArrayOutputStream(); require(b.compress(Bitmap.CompressFormat.JPEG,quality,bytes)); val img=com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory.createFromStream(doc,java.io.ByteArrayInputStream(bytes.toByteArray())); val scale=minOf(575f/b.width,822f/b.height); val w=b.width*scale; val h=b.height*scale
   com.tom_roush.pdfbox.pdmodel.PDPageContentStream(doc,page).use { it.drawImage(img,(595f-w)/2,(842f-h)/2,w,h) }
  }; doc.save(out) }; registerFile(out); pages.clear(); show("Files") } catch(e:Exception){out.delete();throw e}
 } }
 private val scanWorker=java.util.concurrent.Executors.newSingleThreadExecutor()
 private val scanOriginals=java.util.WeakHashMap<Bitmap,Bitmap>()
 private val cropOriginals=java.util.WeakHashMap<Bitmap,Bitmap>()
 private fun addScanPage(original:Bitmap, forceCrop:Boolean=false){
  pages.add(original); show("Scan")
  val crop=forceCrop || settingsPrefs.getBoolean("scan_crop",true); val enhance=settingsPrefs.getBoolean("scan_auto",true)
  if(!crop && !enhance)return
  val filter=settingsPrefs.getInt("scan_filter",0).coerceIn(0,5)
  scanWorker.execute { try { val corners=if(crop)SmartCrop.detect(original) else null; val base=if(corners!=null)SmartCrop.crop(original,corners) else original; val result=if(enhance)ScanEnhancement.apply(base,filter) else base; runOnUiThread {
   val i=pages.indexOf(original); if(i>=0 && !isDestroyed && !workspaceLocked() && screen=="Scan"){if(result!==base)scanOriginals[result]=base;if(base!==original || result!==original)cropOriginals[result]=original;pages[i]=result;show("Scan");if(crop && corners==null)Toast.makeText(this,"Edges unclear; use Smart crop",Toast.LENGTH_SHORT).show()} else {if(result!==original)result.recycle();if(base!==original && base!==result)base.recycle()}
  } } catch(e:Exception){runOnUiThread { if(!isDestroyed) Toast.makeText(this,"Auto processing failed; original retained",Toast.LENGTH_SHORT).show() }} }
 }
 private fun scanEdit(index:Int){
  val current=pages[index]; val original=scanOriginals[current]?:current
  val names=arrayOf("Original","Auto","Magic","B&W","Gray","Receipt","Soft")
  val dialog=android.app.Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen)
  val panel=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(dp(12),dp(36),dp(12),dp(24));setBackgroundColor(canvasColor) }
  val preview=ScanZoomView(this).apply {setImageBitmap(current)}
  val status=text("Scan editor · Page ${index+1}",16f);panel.addView(status)
  panel.addView(preview,LinearLayout.LayoutParams(-1,0,1f))
  var mode=1;var strength=100;val generation=java.util.concurrent.atomic.AtomicInteger();var busy=false;var before=false
  val ratio=minOf(1f,900f/maxOf(original.width,original.height));val small=Bitmap.createScaledBitmap(original,maxOf(1,(original.width*ratio).toInt()),maxOf(1,(original.height*ratio).toInt()),true)
  val slider=SeekBar(this).apply {max=100;progress=100}
  fun refresh(){val token=generation.incrementAndGet();val m=mode;val amount=strength;before=false;scanWorker.execute {try {if(token!=generation.get()) return@execute;val result=if(m==0) small else ScanEnhancement.apply(small,m-1,amount);runOnUiThread {if(dialog.isShowing && token==generation.get() && !workspaceLocked()){preview.setImageBitmap(result);status.text=names[m]+" · $amount%"} else if(result!==small) result.recycle()}}catch(e:Exception){}}}
  panel.addView(tools(compact(tr("Before / After")){before=!before;if(before){generation.incrementAndGet();preview.setImageBitmap(small)}else refresh()},compact(tr("Reset")){mode=0;refresh()},compact(tr("Legacy")){dialog.dismiss();legacyScanEdit(index)}))
  val strip=LinearLayout(this);panel.addView(HorizontalScrollView(this).apply {isHorizontalScrollBarEnabled=false;addView(strip)})
  names.forEachIndexed { i,name -> val tile=LinearLayout(this).apply {orientation=LinearLayout.VERTICAL;gravity=17;setPadding(dp(4),dp(4),dp(4),dp(4))};val thumb=ImageView(this).apply {scaleType=ImageView.ScaleType.FIT_CENTER};tile.addView(thumb,LinearLayout.LayoutParams(dp(76),dp(64)));tile.addView(text(name,12f));strip.addView(tile);tile.setOnClickListener {if(!busy){mode=i;refresh()}};scanWorker.execute {try {val tiny=Bitmap.createScaledBitmap(small,maxOf(1,120*small.width/maxOf(small.width,small.height)),maxOf(1,120*small.height/maxOf(small.width,small.height)),true);val image=if(i==0) tiny else ScanEnhancement.apply(tiny,i-1);runOnUiThread {if(dialog.isShowing)thumb.setImageBitmap(image) else if(image!==small) image.recycle()}}catch(e:Exception){}} }
  panel.addView(slider);slider.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onProgressChanged(b:SeekBar?,p:Int,u:Boolean){strength=p;status.text="Intensity: $p%"};override fun onStartTrackingTouch(b:SeekBar?){};override fun onStopTrackingTouch(b:SeekBar?){refresh()}})
  fun apply(all:Boolean){if(busy)return;busy=true;val m=mode;val amount=strength;val snapshot=if(all)pages.toList() else listOf(current);val inputs=snapshot.map {scanOriginals[it]?:it};status.text="Processing full resolution…";scanWorker.execute {try {val results=inputs.map {if(m==0)it else ScanEnhancement.apply(it,m-1,amount)};runOnUiThread {if(dialog.isShowing && !workspaceLocked() && screen=="Scan" && snapshot.all {pages.contains(it)}){snapshot.forEachIndexed {j,old->val pos=pages.indexOf(old);val result=results[j];if(result!==inputs[j])scanOriginals[result]=inputs[j];cropOriginals[old]?.let { cropOriginals[result]=it };pages[pos]=result};dialog.dismiss();show("Scan")}else {results.forEachIndexed { j,result -> if(result!==inputs[j]) result.recycle() };dialog.dismiss()}}}catch(e:Exception){runOnUiThread {busy=false;status.text="Enhancement failed; original retained"}}}}
  panel.addView(tools(compact(tr("Cancel")){dialog.dismiss()},compact(tr("Apply all")){apply(true)},button(tr("Apply")){apply(false)}));dialog.setContentView(panel);dialog.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);dialog.show();dialog.window?.setLayout(-1,-1);refresh()
 }
 private fun legacyScanEdit(index:Int){
  val original=pages[index]
  workspaceDialog(this).setTitle(tr("Document enhancement")).setItems(arrayOf("Grayscale","Black and white","Increase contrast","Brighten","Trim margins (5%)")){_,choice -> safely {
   if(choice==4){ val x=original.width/20; val y=original.height/20; pages[index]=Bitmap.createBitmap(original,x,y,original.width-2*x,original.height-2*y) }
   else { val output=Bitmap.createBitmap(original.width,original.height,Bitmap.Config.ARGB_8888); val canvas=android.graphics.Canvas(output); val matrix=android.graphics.ColorMatrix(); if(choice<=1) matrix.setSaturation(0f); if(choice==1 || choice==2 || choice==3){ val scale=if(choice==1) 8f else if(choice==2) 1.4f else 1f; val offset=if(choice==1) -896f else if(choice==2) -51f else 35f; matrix.postConcat(android.graphics.ColorMatrix(floatArrayOf(scale,0f,0f,0f,offset,0f,scale,0f,0f,offset,0f,0f,scale,0f,offset,0f,0f,0f,1f,0f))) }; val paint=android.graphics.Paint().apply { colorFilter=android.graphics.ColorMatrixColorFilter(matrix) }; canvas.drawBitmap(original,0f,0f,paint); pages[index]=output }; show("Scan")
  } }.setNegativeButton(tr("Cancel"),null).show()
 }
 private fun savePdf() { try { val file=File(filesDir,"Scan-${System.currentTimeMillis()}.pdf"); val pdf=PdfDocument(); try { pages.forEachIndexed { index,b -> val page=pdf.startPage(PdfDocument.PageInfo.Builder(595,842,index+1).create()); val scale=minOf(575f/b.width,822f/b.height); val w=b.width*scale; val h=b.height*scale; page.canvas.drawBitmap(b,null,android.graphics.RectF((595-w)/2,(842-h)/2,(595+w)/2,(842+h)/2),null); pdf.finishPage(page) }; file.outputStream().use { pdf.writeTo(it) } } finally { pdf.close() }; store.writableDatabase.insertOrThrow("documents",null,ContentValues().apply { put("name",file.name); put("path",file.absolutePath); put("created",System.currentTimeMillis()) }); pages.clear(); show("Files") } catch(e:Exception){ Toast.makeText(this,e.message,Toast.LENGTH_LONG).show() } }
 private fun bulkNotes(trash:Boolean, query:String){
  val ids=mutableListOf<Long>(); val names=mutableListOf<String>()
  store.readableDatabase.rawQuery("SELECT id,title FROM notes WHERE deleted=? AND (title LIKE ? OR body LIKE ? OR category LIKE ?) ORDER BY updated DESC",arrayOf(if(trash) "1" else "0","%$query%","%$query%","%$query%")).use { c->while(c.moveToNext()){ids.add(c.getLong(0));names.add(c.getString(1).ifBlank { "Untitled" })} }
  if(ids.isEmpty()){Toast.makeText(this,tr("No notes found"),Toast.LENGTH_SHORT).show();return}
  val selected=BooleanArray(ids.size)
  val dialog=workspaceDialog(this).setTitle(tr("Select notes")).setMultiChoiceItems(names.toTypedArray(),selected){_,i,checked->selected[i]=checked}.setNeutralButton(tr("Select all"),null).setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Actions")){_,_->val chosen=ids.filterIndexed { i,_->selected[i] };if(chosen.isNotEmpty()) bulkNoteActions(chosen,trash)}.create()
  dialog.setOnShowListener {dialog.getButton(android.content.DialogInterface.BUTTON_NEUTRAL).setOnClickListener { val all=!selected.all {it};selected.fill(all);selected.indices.forEach {dialog.listView.setItemChecked(it,all)} }};dialog.show()
 }
 private fun bulkNoteActions(ids:List<Long>,trash:Boolean){
  val options=if(trash) arrayOf(tr("Restore"),tr("Delete permanently")) else arrayOf(tr("Delete"),tr("Change category"))
  workspaceDialog(this).setTitle("${ids.size} "+tr("Notes")).setItems(options){_,i->
   if(!trash && i==1){val e=field(tr("Category"));workspaceDialog(this).setTitle(tr("Change category")).setView(e).setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Save")){_,_->val category=e.text.toString().trim();if(category.isNotEmpty()) updateBulkNotes(ids,false,2,category)}.show()}
   else if(trash && i==0) updateBulkNotes(ids,true,0)
   else workspaceDialog(this).setTitle(tr(if(trash) "Delete permanently?" else "Move note to recycle bin?")).setMessage("${ids.size} "+tr("Notes")).setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Delete")){_,_->updateBulkNotes(ids,trash,1)}.show()
  }.show()
 }
 private fun updateBulkNotes(ids:List<Long>,trash:Boolean,operation:Int,category:String=""){
  safely {val db=store.writableDatabase;db.beginTransaction();try {ids.forEach {id->val args=arrayOf(id.toString(),if(trash) "1" else "0");when(operation){0->db.execSQL("UPDATE notes SET deleted=0 WHERE id=? AND deleted=?",args);1->if(trash) db.delete("notes","id=? AND deleted=?",args) else db.execSQL("UPDATE notes SET deleted=1 WHERE id=? AND deleted=?",args);2->db.execSQL("UPDATE notes SET category=? WHERE id=? AND deleted=?",arrayOf(category,args[0],args[1]))}};db.setTransactionSuccessful()}finally{db.endTransaction()};if(operation==1) ids.forEach {NoteReminder.cancel(this,it)};show(if(trash) "Trash" else "Notes")}
 }
 private fun allTrash(restore:Boolean){val ids=mutableListOf<Long>();store.readableDatabase.rawQuery("SELECT id FROM notes WHERE deleted=1",null).use {c->while(c.moveToNext()) ids.add(c.getLong(0))};if(ids.isEmpty())return;workspaceDialog(this).setTitle(tr(if(restore) "Restore all" else "Empty recycle bin?")).setMessage("${ids.size} "+tr("Notes")).setNegativeButton(tr("Cancel"),null).setPositiveButton(tr(if(restore) "Restore" else "Delete")){_,_->updateBulkNotes(ids,true,if(restore) 0 else 1)}.show()}
 private fun noteDelete(id:Long,title:String,permanent:Boolean=false){ workspaceDialog(this).setTitle(tr(if(permanent) "Delete permanently?" else "Move note to recycle bin?")).setMessage(title).setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Delete")){_,_-> NoteReminder.cancel(this,id); if(permanent) store.writableDatabase.delete("notes","id=? AND deleted=1",arrayOf(id.toString())) else store.writableDatabase.execSQL("UPDATE notes SET deleted=1 WHERE id=?",arrayOf(id)); show(if(permanent) "Trash" else "Notes") }.show() }
 private fun noteActions(id:Long,title:String,body:String,trash:Boolean){ if(trash){workspaceDialog(this).setTitle(title).setItems(arrayOf(tr("Restore"),tr("Delete permanently"))){_,i->if(i==0){store.writableDatabase.execSQL("UPDATE notes SET deleted=0 WHERE id=?",arrayOf(id));show("Trash")}else noteDelete(id,title,true)}.show()}else{workspaceDialog(this).setTitle(title).setItems(arrayOf(tr("Edit"),tr("Share"),tr("Rename"),tr("Delete"))){_,i->when(i){0->edit(id,title,body);1->startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,title+"\n"+body)},tr("Share")));2->{val e=field(tr("Title"));e.setText(title);workspaceDialog(this).setTitle(tr("Rename")).setView(e).setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Save")){_,_->store.writableDatabase.execSQL("UPDATE notes SET title=? WHERE id=?",arrayOf(e.text.toString(),id));show("Notes")}.show()};3->noteDelete(id,title)}}.show()} }
 private fun notesList(query:String, trash:Boolean, target:LinearLayout) { target.removeAllViews(); var gridRow:LinearLayout?=null; store.readableDatabase.query("notes",null,"deleted=? AND (title LIKE ? OR body LIKE ? OR category LIKE ?)",arrayOf(if(trash) "1" else "0","%$query%","%$query%","%$query%"),null,null,"pinned DESC, updated DESC").use { c -> while(c.moveToNext()) { val id=c.getLong(0); val title=c.getString(1); val body=c.getString(2); val category=c.getString(4); val pinned=c.getInt(5); val favorite=c.getInt(7); val label=(if(pinned==1) "★ " else "")+(if(favorite==1) "♥ " else "")+title.ifBlank { "Untitled" }+" · "+category; val open:()->Unit={ if(trash) noteActions(id,title,body,true) else edit(id,title,body) }; val card=if(noteGrid && !trash) tile(label,body.take(80).ifBlank { "Tap to open" },0xff3268ce.toInt(),"Notes",action=open) else actionCard(label,body.take(100).ifBlank { "Tap to open" },"Notes",0xff3268ce.toInt(),open); card.setOnLongClickListener { noteActions(id,title,body,trash); true }; card.addView(compact("⋮"){noteActions(id,title,body,trash)}.apply { contentDescription=tr("Note actions") },LinearLayout.LayoutParams(if(noteGrid && !trash) -1 else dp(48),-2)); if(noteGrid && !trash){ if(gridRow==null || gridRow!!.childCount==2){ gridRow=LinearLayout(this); target.addView(gridRow) }; gridRow!!.addView(card,LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(dp(3),dp(3),dp(3),dp(3)) }) } else target.addView(card) } }; if(target.childCount==0) target.addView(emptyState(tr("No notes found"),if(trash) "Deleted notes appear here." else "Create a note or try another search.","Notes")) }

 private fun dp(n:Int) = (n * resources.displayMetrics.density).toInt()
 override fun onCreate(savedInstanceState:Bundle?) { installSplashScreen(); delegate.localNightMode=nightMode(); super.onCreate(savedInstanceState); store=Store(this); File(cacheDir,"shared").listFiles()?.filter { System.currentTimeMillis()-it.lastModified()>86400000L }?.forEach { it.deleteRecursively() }; com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(this); WindowCompat.setDecorFitsSystemWindows(window,false); WindowCompat.getInsetsController(window,window.decorView).isAppearanceLightStatusBars=!uiDark; show("Home") }
 private val navy get()=if(uiDark) 0xffdce8ff.toInt() else 0xff142b50.toInt()
 private val surface get()=if(uiDark) 0xff202d40.toInt() else Color.WHITE
 private val uiDark get()=dark || layoutStyle==2 || layoutStyle==4
 private val canvasColor get()=when(layoutStyle){2->0xff101522.toInt();4->0xff1b2140.toInt();else->if(dark) 0xff101b2c.toInt() else when(layoutStyle){1->0xfff5f0fa.toInt();3->0xfff8f7fc.toInt();5->0xffedf1f6.toInt();else->0xfff0f4fa.toInt()}}
 private fun panelBg(color:Int=accent,r:Int=16)=android.graphics.drawable.GradientDrawable().apply { val tint=androidx.core.graphics.ColorUtils.blendARGB(surface,color,if(layoutStyle==4) 0.23f else if(layoutStyle==5) 0.02f else 0.09f); orientation=android.graphics.drawable.GradientDrawable.Orientation.TL_BR; colors=intArrayOf(surface,tint); cornerRadius=dp(if(layoutStyle==3) 24 else r).toFloat(); setStroke(dp(1),androidx.core.graphics.ColorUtils.blendARGB(surface,color,if(layoutStyle==2) 0.65f else 0.25f)) }
 private val navNames get()=arrayOf("Match App Layout","Gradient Cards","Solid Color Cards","Floating Cards","Neon Cards","Glass Cards","Classic Navigation")
 private val navChoice get()=settingsPrefs.getInt("nav_style",0).coerceIn(0,6)
 private fun navigation(page:String):LinearLayout=LinearLayout(this).apply {
  setPadding(dp(4),dp(5),dp(4),dp(5)); background=panelBg(accent,16)
  val style=when(navChoice){1->0;2->3;3->5;4->2;5->4;6->5;else->layoutStyle}
  val colors=intArrayOf(0xff2455ad.toInt(),0xff673ab7.toInt(),0xff00796b.toInt(),0xff9b570b.toInt(),0xffa32350.toInt())
  listOf("Home","Notes","Scan","Files","More").forEachIndexed { index,name ->
   val selected=page==name || (name=="More" && page !in listOf("Home","Notes","Scan","Files")); val color=colors[index]; val classic=navChoice==6
   val ink=if(classic) navy else if(style==5) navy else Color.WHITE
   val item=LinearLayout(this@MainActivity).apply { orientation=LinearLayout.VERTICAL; gravity=17; minimumHeight=dp(58); setPadding(dp(1),dp(5),dp(1),dp(3)); if(!classic){background=richBg(color,12,style).apply { if(selected) setStroke(dp(2),if(style==5) color else Color.WHITE) }; elevation=dp(if(navChoice==3) 5 else 1).toFloat()}; addView(iconView(name,if(style==2 && !classic) androidx.core.graphics.ColorUtils.blendARGB(color,Color.WHITE,0.55f) else if(classic || style==5) androidx.core.graphics.ColorUtils.blendARGB(color,if(uiDark) Color.WHITE else color,0.35f) else Color.WHITE,23)); addView(text(name,10f).apply { setTextColor(ink); gravity=17; setSingleLine(true); setPadding(0,dp(2),0,0) }); addView(View(this@MainActivity).apply { background=bg(if(selected) ink else Color.TRANSPARENT,3) },LinearLayout.LayoutParams(dp(16),dp(3))); contentDescription=name; isSelected=selected; foreground=ripple(); setOnClickListener { show(name) } }
   addView(item,LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(dp(2),0,dp(2),0) })
  }
 }
 private val dark get()=resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
 private fun bg(color:Int,r:Int=16)=android.graphics.drawable.GradientDrawable().apply { setColor(color); cornerRadius=dp(r).toFloat() }
 private fun richColor(name:String, fallback:Int=0xff3155a0.toInt()):Int=when(name){"Notes","Documents"->0xff2455ad.toInt();"Scan","Scanner"->0xff00796b.toInt();"Files","File Manager"->0xff9b570b.toInt();"Private Vault","Vault"->0xff673ab7.toInt();"PDF","PDF Tools"->0xffb72d46.toInt();"OCR"->0xff08768d.toInt();"Backup","Backup & Restore"->0xff287443.toInt();"Images","Image"->0xff2864ad.toInt();"Videos","Video"->0xffa32d63.toInt();"Audio"->0xff7544a6.toInt();"Archives","Archive"->0xff92581a.toInt();"APK"->0xff26734d.toInt();"Others","About"->0xff475569.toInt();else->fallback}
 private val layoutNames get()=arrayOf("Royal Gradient","Bento Grid","Neon Dark","Material Colorful","Luxury Glass","Colorful Minimal")
 private val layoutStyle get()=settingsPrefs.getInt("layout_style",0).coerceIn(0,5)
 private fun cardInk(color:Int,style:Int=layoutStyle)=if(style==5) navy else Color.WHITE
 private fun statisticsBg():android.graphics.drawable.GradientDrawable {
  val blend=androidx.core.graphics.ColorUtils::blendARGB
  val end=when(layoutStyle){0->0xff5630a0.toInt();1->0xff00796b.toInt();2->0xff17223e.toInt();3->0xff9c275c.toInt();4->0xff34205d.toInt();else->0xff28576c.toInt()}
  val start=blend(accent,Color.BLACK,if(layoutStyle==2) 0.65f else 0.38f)
  return android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,intArrayOf(start,end)).apply { cornerRadius=dp(if(layoutStyle==3) 24 else 18).toFloat(); if(layoutStyle==2 || layoutStyle==4) setStroke(dp(1),accent) }
 }
 private fun richBg(color:Int,r:Int=16,style:Int=layoutStyle):android.graphics.drawable.GradientDrawable {
  val blend=androidx.core.graphics.ColorUtils::blendARGB
  val colors=when(style){
   0->intArrayOf(blend(color,Color.BLACK,0.28f),blend(color,Color.WHITE,0.08f))
   1->intArrayOf(color,blend(color,Color.BLACK,0.12f))
   2->intArrayOf(0xff141b2b.toInt(),0xff25334b.toInt())
   3->intArrayOf(color,color)
   4->intArrayOf(blend(color,Color.WHITE,0.12f),blend(color,0xff17132e.toInt(),0.65f))
   else->intArrayOf(surface,surface)
  }
  return android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,colors).apply { cornerRadius=dp(if(style==3) 24 else r).toFloat(); if(style==2 || style==5) setStroke(dp(1),color); if(style==4) setStroke(dp(1),0x66ffffff) }
 }
 private fun richAction(label:String,icon:String,color:Int,action:()->Unit):View=styledAction(label,icon,color,layoutStyle,action)
 private fun styledAction(label:String,icon:String,color:Int,style:Int,action:()->Unit):View=LinearLayout(this).apply {
  orientation=if(style==0 || style==4) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL; gravity=17; minimumHeight=dp(if(style==1) 88 else 72); contentDescription=label; setPadding(dp(6),dp(8),dp(6),dp(8)); background=richBg(color,16,style); elevation=dp(if(style==4) 4 else 2).toFloat(); foreground=ripple(); addView(iconView(icon,if(style==2 || style==5) androidx.core.graphics.ColorUtils.blendARGB(color,if(style==2) Color.WHITE else color,0.30f) else Color.WHITE,26)); addView(text(tr(label),12f).apply { setTextColor(cardInk(color,style)); gravity=17; setPadding(dp(4),dp(4),dp(4),0) }); setOnClickListener { action() }
 }
 private fun customizeUI(){
  val panel=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(12),dp(8),dp(12),dp(8)) }
  val scroll=ScrollView(this).apply { addView(panel) }
  val dialog=workspaceDialog(this).setTitle(tr("Customize UI · Entire app")).setView(scroll).setNegativeButton(tr("Cancel"),null).setNeutralButton(tr("Reset")){_,_->settingsPrefs.edit().remove("layout_style").remove("nav_style").apply();show("Settings")}.create()
  layoutNames.forEachIndexed { index,name ->
   panel.addView(text((if(index==layoutStyle) "✓ " else "")+name,16f))
   val row=LinearLayout(this)
   listOf("Notes","Scan","Files").forEach { label -> row.addView(styledAction(label,label,richColor(label),index){settingsPrefs.edit().putInt("layout_style",index).apply();dialog.dismiss();show("Home")},LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(dp(3),dp(3),dp(3),dp(8)) }) }
   panel.addView(row)
  }
  dialog.show()
 }
 private fun text(s:String,size:Float=16f)=TextView(this).apply { text=s; textSize=size*fontScale(); typeface=workspaceTypeface(); setTextColor(navy); setPadding(0,dp(5),0,dp(5)) }
 private fun button(s:String, action:()->Unit)=MaterialButton(this).apply { text=tr(s); typeface=workspaceTypeface(); isAllCaps=false; textSize=15f; cornerRadius=dp(if(layoutStyle==3) 24 else if(layoutStyle==1) 10 else 16); minHeight=dp(48); minimumHeight=dp(48); setTextColor(if(androidx.core.graphics.ColorUtils.calculateLuminance(accent)>0.45) Color.BLACK else Color.WHITE); backgroundTintList=android.content.res.ColorStateList.valueOf(accent); setOnClickListener { action() } }
 private fun colorCompact(label:String,color:Int,action:()->Unit)=compact(label,action).apply { backgroundTintList=android.content.res.ColorStateList.valueOf(color);setTextColor(Color.WHITE) }
 private fun menuCard(label:String,icon:String,color:Int,action:()->Unit):View=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=17; minimumHeight=dp(52); contentDescription=label; setPadding(dp(3),dp(5),dp(3),dp(5)); background=richBg(color,12); foreground=ripple(); addView(iconView(icon,if(layoutStyle==2) Color.WHITE else if(layoutStyle==5) color else Color.WHITE,22)); addView(text(tr(label),11f).apply { gravity=17; setTextColor(cardInk(color)); setPadding(0,dp(2),0,0) }); setOnClickListener { action() } }
 private fun compact(label:String, action:()->Unit)=MaterialButton(this).apply { text=tr(label); typeface=workspaceTypeface(); isAllCaps=false; textSize=12f*fontScale(); minHeight=dp(48); minimumHeight=dp(48); minimumWidth=0; insetTop=0; insetBottom=0; cornerRadius=dp(if(layoutStyle==3) 24 else if(layoutStyle==1) 8 else 12); setPadding(dp(4),0,dp(4),0); setTextColor(navy); backgroundTintList=android.content.res.ColorStateList.valueOf(androidx.core.graphics.ColorUtils.blendARGB(surface,accent,if(layoutStyle==2 || layoutStyle==4) 0.18f else 0.08f)); setOnClickListener { action() } }
 private fun actionMenu(label:String,vararg actions:View):View = compact(label){
  val names=actions.map { it.contentDescription?.toString() ?: (it as? TextView)?.text?.toString() ?: "Action" }.toTypedArray()
  workspaceDialog(this).setTitle(label).setItems(names){_,i->actions[i].performClick()}.show()
 }
 private fun iconAction(label:String,icon:String,action:()->Unit):View=LinearLayout(this).apply {
  orientation=LinearLayout.VERTICAL; gravity=17; minimumHeight=dp(48); contentDescription=label; setPadding(dp(2),dp(4),dp(2),dp(4)); background=panelBg(richColor(icon,accent),10); foreground=ripple(); addView(iconView(icon,if(uiDark) androidx.core.graphics.ColorUtils.blendARGB(richColor(icon,accent),Color.WHITE,0.45f) else richColor(icon,accent),24)); addView(text(tr(label),10f).apply { gravity=17; setPadding(0,0,0,0) }); setOnClickListener { action() }
 }
 private fun tools(vararg views:View):LinearLayout=LinearLayout(this).apply { gravity=17; views.forEach { addView(it,LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(dp(2),dp(1),dp(2),dp(1)) }) } }
 private fun iconFor(name:String)=when(name){"Reminder"->"info";"Draw"->"notes";"Voice"->"audio";"Home"->"home";"Notes"->"notes";"Scan"->"scan";"Files"->"folder";"PDF Tools"->"pdf";"OCR"->"ocr";"Private Vault"->"lock";"Backup & Restore"->"backup";"About","Info"->"info";"Call"->"phone";"WhatsApp"->"chat";"Email"->"mail";"Update"->"backup";"Settings"->"more";"Appearance"->"appearance";"Palette"->"palette";"Typography"->"type";"Merge"->"merge";"Extract"->"extract";"Rotate"->"rotate";"Search"->"search";"Image"->"image";"Video"->"video";"Audio"->"audio";"Archive"->"archive";"APK"->"apk";else->"more"}
 private fun iconView(name:String,color:Int,size:Int=26)=ImageView(this).apply { setImageResource(resources.getIdentifier("ic_"+iconFor(name),"drawable",packageName)); setColorFilter(color); layoutParams=LinearLayout.LayoutParams(dp(size),dp(size)) }
 private fun tile(name:String,subtitle:String,color:Int, icon:String=name, colorful:Boolean=false, action:()->Unit={show(name)}):LinearLayout=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(8),dp(6),dp(8),dp(6)); background=if(colorful) richBg(color,20) else panelBg(color,20); elevation=dp(1).toFloat(); minimumHeight=dp(70); val badge=android.widget.FrameLayout(this@MainActivity).apply { background=bg(if(colorful && layoutStyle!=5 && layoutStyle!=2) 0x33ffffff else color,13); addView(iconView(icon,Color.WHITE),android.widget.FrameLayout.LayoutParams(dp(26),dp(26),17)) }; addView(badge,LinearLayout.LayoutParams(dp(34),dp(34))); addView(text(name,12f).apply { setTypeface(workspaceTypeface(),android.graphics.Typeface.BOLD); if(colorful) setTextColor(cardInk(color)) }); if(subtitle.isNotEmpty()) addView(text(subtitle,11f).apply { setPadding(0,0,0,0); if(colorful) setTextColor(cardInk(color)) }); setOnClickListener { action() }; foreground=ripple() }
 private fun ripple()=android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x223268ce),null,bg(Color.WHITE,18))
 private fun section(title:String, subtitle:String){ content.addView(text(title,22f).apply { setTypeface(workspaceTypeface(),android.graphics.Typeface.BOLD) }); content.addView(text(subtitle,13f)) }
 private fun field(h:String, value:String=""):EditText=EditText(this).apply { hint=tr(h); typeface=workspaceTypeface(); setText(value); setTextColor(navy); setHintTextColor(if(uiDark) 0xffaabbd1.toInt() else 0xff64748b.toInt()); background=panelBg(accent,16); setPadding(dp(16),dp(14),dp(16),dp(14)); minimumHeight=dp(52); layoutParams=LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=dp(10) } }
 private fun searchField(h:String)=field(h).apply { setSingleLine(true); val d=androidx.appcompat.content.res.AppCompatResources.getDrawable(this@MainActivity,R.drawable.ic_search)?.mutate(); d?.setTint(navy); d?.setBounds(0,0,dp(22),dp(22)); setCompoundDrawablesRelative(d,null,null,null); compoundDrawablePadding=dp(12) }
 private fun actionCard(title:String, subtitle:String, icon:String, color:Int, action:()->Unit):LinearLayout=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=17; background=panelBg(color,20); elevation=dp(if(layoutStyle==4) 4 else 1).toFloat(); setPadding(dp(8),dp(6),dp(8),dp(6)); layoutParams=LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=dp(4) }; val badge=FrameLayout(this@MainActivity).apply { background=bg(color,14); addView(iconView(icon,Color.WHITE),FrameLayout.LayoutParams(dp(26),dp(26),17)) }; addView(badge,LinearLayout.LayoutParams(dp(40),dp(40))); val labels=LinearLayout(this@MainActivity).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(14),0,dp(8),0); addView(text(title,16f).apply { setTypeface(workspaceTypeface(),android.graphics.Typeface.BOLD); setPadding(0,0,0,0) }); addView(text(subtitle,12f).apply { setPadding(0,dp(4),0,0) }) }; addView(labels,LinearLayout.LayoutParams(0,-2,1f)); addView(text(tr("›"),24f)); setOnClickListener { action() }; foreground=ripple() }
 private fun emptyState(title:String, subtitle:String, icon:String):LinearLayout=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=17; background=panelBg(accent,22); setPadding(dp(20),dp(30),dp(20),dp(30)); layoutParams=LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(12) }; addView(iconView(icon,navy,48)); addView(text(title,19f).apply { gravity=17; setTypeface(workspaceTypeface(),android.graphics.Typeface.BOLD) }); addView(text(subtitle,13f).apply { gravity=17 }) }
 private fun workspaceResults(target:LinearLayout, query:String, recent:Boolean){
 val limit=if(recent) "3" else "50"; val q="%$query%"
 target.addView(text(if(recent) "Recent notes" else "Notes",19f))
 store.readableDatabase.query("notes",null,"deleted=0 AND (title LIKE ? OR body LIKE ? OR category LIKE ?)",arrayOf(q,q,q),null,null,"updated DESC",limit).use { c -> if(c.count==0) target.addView(if(recent) actionCard(tr("No notes yet"),"Create your first note","Notes",richColor("Notes")){edit(null,"","")} else text(tr("No matching notes"),13f)); while(c.moveToNext()){val id=c.getLong(0); val title=c.getString(1); val body=c.getString(2); target.addView(actionCard(title.ifBlank { "Untitled" },body.take(80),"Notes",0xff3268ce.toInt()){edit(id,title,body)})} }
 target.addView(text(if(recent) "Recent documents" else "Documents",19f))
 store.readableDatabase.query("documents",null,"name LIKE ?",arrayOf(q),null,null,"created DESC",limit).use { c -> if(c.count==0) target.addView(if(recent) actionCard(tr("No documents yet"),"Scan your first document","Scan",richColor("Scan")){show("Scan")} else text(tr("No matching documents"),13f)); while(c.moveToNext()){val name=c.getString(1); val f=File(c.getString(2)); val card=actionCard(name,"Tap to preview","Files",0xffc17b18.toInt()){safely { startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(fileUri(f),mime(name)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }}; if(mime(name).startsWith("image/")){ val opts=BitmapFactory.Options().apply { inJustDecodeBounds=true }; BitmapFactory.decodeFile(f.path,opts); var sample=1; while(maxOf(opts.outWidth,opts.outHeight)/sample>256) sample*=2; opts.inJustDecodeBounds=false; opts.inSampleSize=sample; BitmapFactory.decodeFile(f.path,opts)?.let { bitmap -> (card.getChildAt(0) as FrameLayout).apply { removeAllViews(); addView(ImageView(this@MainActivity).apply { setImageBitmap(bitmap); scaleType=ImageView.ScaleType.CENTER_CROP },FrameLayout.LayoutParams(-1,-1)) } } }; target.addView(card) } }
 }
 private fun launchSupport(intent:Intent) {
 try { startActivity(intent) } catch(e:Exception) { Toast.makeText(this,"No compatible app available",Toast.LENGTH_SHORT).show() }
 }
 private fun showAbout() {
 val version=packageManager.getPackageInfo(packageName,0).versionName ?: "Unknown"
 fun panel()=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=17; background=bg(surface,24); setPadding(dp(20),dp(14),dp(20),dp(14)); layoutParams=LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=dp(12) } }
 fun heading(value:String)=text(value,22f).apply { gravity=17; setTypeface(workspaceTypeface(),android.graphics.Typeface.BOLD) }
 content.addView(panel().apply {
 addView(ImageView(this@MainActivity).apply { setImageResource(R.drawable.logo); contentDescription="App logo" },LinearLayout.LayoutParams(dp(76),dp(76)))
 addView(heading("MR Smart Notes & Scanner")); addView(text(tr("Smart. Secure. Productive."),14f).apply { gravity=17 }); addView(text("Version $version",14f).apply { gravity=17 })
 })
 content.addView(panel().apply {
 addView(text(tr("DEVELOPED BY"),12f))
 addView(ImageView(this@MainActivity).apply { setImageResource(R.drawable.developer_photo); scaleType=ImageView.ScaleType.CENTER_CROP; background=bg(surface,60); clipToOutline=true; contentDescription="Developer profile photo" },LinearLayout.LayoutParams(dp(96),dp(96)))
 addView(heading("Rashidur Rahman")); addView(text(tr("Software Developer"),14f).apply { gravity=17 })
 addView(ImageView(this@MainActivity).apply { setImageResource(R.drawable.developer_brand); scaleType=ImageView.ScaleType.FIT_CENTER; contentDescription="MR VisionTech logo" },LinearLayout.LayoutParams(dp(76),dp(76)))
 addView(heading("MR VisionTech"))
 })
 section(tr("Contact & support"),"Connect with the developer")
 content.addView(actionCard(tr("Call"),"+91 9153330300","Call",0xff3268ce.toInt()){ launchSupport(Intent(Intent.ACTION_DIAL,android.net.Uri.parse("tel:+919153330300"))) })
 content.addView(actionCard(tr("WhatsApp"),"Chat with support","WhatsApp",0xff008b79.toInt()){ launchSupport(Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://wa.me/919153330300"))) })
 content.addView(actionCard(tr("Email & feedback"),"me@rashidur.com","Email",0xff7953c8.toInt()){ launchSupport(Intent(Intent.ACTION_SENDTO,android.net.Uri.parse("mailto:me@rashidur.com?subject=MR%20Smart%20Notes%20Support"))) })
 content.addView(actionCard(tr("What's new"),"Rich gradient cards and MR branding","Update",0xff3268ce.toInt()){ workspaceDialog(this).setTitle("What's new — $version").setMessage("Deep gradient dashboard and vault category cards, colorful file icons and new MR app branding.").setPositiveButton(tr("Close"),null).show() })
 content.addView(emptyState(tr("Offline workspace"),"Notes and documents are stored locally. Contact links open external apps.","Info"))
 content.addView(text("Made in India • © 2026 MR VisionTech\nAll Rights Reserved.",13f).apply { gravity=17 })
 }
 private fun show(page:String) {
 if(workspaceLocked()){enforceAppLock();return}
 lockVisible=false
 if(page!="Private Vault") vaultUnlocked=false
 screen=page
 updateSecureFlag()
 val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(canvasColor) }
 ViewCompat.setOnApplyWindowInsetsListener(root) { v,i -> val b=i.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()); val ime=i.getInsets(WindowInsetsCompat.Type.ime()); v.setPadding(b.left,b.top,b.right,maxOf(b.bottom,ime.bottom)); i }
 screenRoot=root; setContentView(root); ViewCompat.requestApplyInsets(root)
 WindowCompat.getInsetsController(window,window.decorView).isAppearanceLightStatusBars=!uiDark
 WindowCompat.getInsetsController(window,window.decorView).isAppearanceLightNavigationBars=!uiDark
 val header=LinearLayout(this).apply { gravity=android.view.Gravity.CENTER_VERTICAL; setPadding(dp(16),dp(6),dp(16),dp(6)); background=panelBg(accent,12) }
 header.addView(ImageView(this).apply { setImageResource(R.drawable.logo) },LinearLayout.LayoutParams(dp(38),dp(38)))
 val titles=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(12),0,0,0); addView(text(if(page=="Home") "MR Smart Notes" else tr(page),20f).apply { setTypeface(workspaceTypeface(),android.graphics.Typeface.BOLD); setPadding(0,0,0,0) }); addView(text(if(page=="Home") "YOUR DIGITAL WORKSPACE" else "MR SMART NOTES",10f).apply { letterSpacing=0.10f; setPadding(0,dp(3),0,0) }) }
 header.addView(titles,LinearLayout.LayoutParams(0,-2,1f)); header.addView(iconView("More",navy).apply { contentDescription="More options"; setOnClickListener { show("More") } }); root.addView(header)
 val sidePadding=dp(maxOf(16,(resources.configuration.screenWidthDp-760)/2)); val scroll=ScrollView(this).apply { isFillViewport=true; clipToPadding=false; setPadding(sidePadding,dp(12),sidePadding,dp(16)) }; content=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }; scroll.addView(content); val frame=FrameLayout(this); frame.addView(scroll,FrameLayout.LayoutParams(-1,-1)); root.addView(frame,LinearLayout.LayoutParams(-1,0,1f)); if(page=="Notes" || page=="Files"){ scroll.setPadding(sidePadding,dp(12),sidePadding,dp(88)); val fab=com.google.android.material.floatingactionbutton.FloatingActionButton(this).apply { setImageResource(R.drawable.ic_add); imageTintList=android.content.res.ColorStateList.valueOf(Color.WHITE); backgroundTintList=android.content.res.ColorStateList.valueOf(accent); contentDescription=if(page=="Files") "Add file or folder" else "Create note"; setOnClickListener { if(page=="Files") workspaceDialog(this@MainActivity).setTitle(tr("Add to files")).setItems(arrayOf("Import file","New folder")){_,i->if(i==0) filePicker.launch("*/*") else newFolder()}.show() else edit(null,"","") } }; frame.addView(fab,FrameLayout.LayoutParams(-2,-2,android.view.Gravity.BOTTOM or android.view.Gravity.END).apply { setMargins(dp(16),dp(16),dp(16),dp(16)) }) }; if(android.provider.Settings.Global.getFloat(contentResolver,android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,1f)>0f){content.alpha=0.85f; content.animate().alpha(1f).setDuration(150).start()}
 if(page!="Editor") root.addView(navigation(page))
 when(page) {
 "Home" -> { val count=store.readableDatabase.rawQuery("SELECT COUNT(*) FROM notes WHERE deleted=0",null).use { it.moveToFirst(); it.getInt(0) }; val docs=store.readableDatabase.rawQuery("SELECT COUNT(*) FROM documents",null).use { it.moveToFirst(); it.getInt(0) }; val hero=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=17; background=statisticsBg(); setPadding(dp(12),dp(14),dp(12),dp(14)); listOf("$count" to "Notes", "$docs" to "Documents").forEachIndexed { i,(value,label) -> if(i==1) addView(View(this@MainActivity).apply { setBackgroundColor(0x55ffffff) },LinearLayout.LayoutParams(dp(1),dp(68))); val stat=LinearLayout(this@MainActivity).apply { orientation=LinearLayout.VERTICAL; gravity=17; addView(iconView(if(i==0) "Notes" else "PDF Tools",Color.WHITE,24)); addView(text(value,30f).apply { setTextColor(Color.WHITE); gravity=17; setTypeface(workspaceTypeface(),android.graphics.Typeface.BOLD) }); addView(text(tr(label),14f).apply { setTextColor(Color.WHITE); gravity=17 }) }; addView(stat,LinearLayout.LayoutParams(0,-2,1f)) } }; content.addView(hero); content.addView(text(tr("Create & find"),18f).apply { setTypeface(workspaceTypeface(),android.graphics.Typeface.BOLD) }); val primary=LinearLayout(this); primary.addView(richAction(tr("New note"),"Notes",richColor("Notes")){edit(null,"","")},LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(dp(3),dp(6),dp(3),dp(6)) }); primary.addView(richAction(tr("Scan document"),"Scan",richColor("Scan")){show("Scan")},LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(dp(3),dp(6),dp(3),dp(6)) }); content.addView(primary); content.addView(actionCard(tr("Search workspace"),"Find notes and documents","Search",accent){show("Search")}); content.addView(text(tr("Workspace tools"),18f).apply { setTypeface(workspaceTypeface(),android.graphics.Typeface.BOLD) }); val names=listOf("PDF Tools","OCR","Private Vault","Backup & Restore"); val labels=listOf("PDF tools","Image to text","Private vault","Backup"); names.indices.chunked(2).forEach { pair -> val row=LinearLayout(this); pair.forEach { i -> row.addView(richAction(labels[i],names[i],richColor(names[i])){show(names[i])},LinearLayout.LayoutParams(0,-2,1f).apply { setMargins(dp(3),dp(4),dp(3),dp(4)) }) }; content.addView(row) }; workspaceResults(content,"",true) }

 "Search" -> { section(tr("Search workspace"),"Find notes and documents"); val input=searchField(tr("Search everything")); content.addView(input); val results=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }; content.addView(results); workspaceResults(results,"",true); input.addTextChangedListener(object:TextWatcher { override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}; override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){results.removeAllViews(); workspaceResults(results,s.toString(),false)}; override fun afterTextChanged(s:Editable?){} }) }
 "Notes", "Trash" -> { val trash=page=="Trash"; section(if(trash) "Recycle bin" else "Your notes",if(trash) "Restore or permanently remove notes" else "Capture ideas and organize your thoughts"); if(trash) content.addView(compact(tr("Back to notes")){show("Notes")}); val search=searchField(tr("Search notes or category")).apply { setSingleLine(true) }; content.addView(search); val list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }; if(!trash) content.addView(tools(compact(if(noteGrid) "List view" else "Grid view"){noteGrid=!noteGrid; show("Notes")},compact(tr("Recycle bin")){show("Trash")})); content.addView(tools(menuCard(tr("Select notes"),"Notes",richColor("Notes")){bulkNotes(trash,search.text.toString())})); if(trash) content.addView(tools(menuCard(tr("Restore all"),"Backup & Restore",richColor("Backup")){allTrash(true)},menuCard(tr("Empty recycle bin"),"Notes",richColor("PDF")){allTrash(false)})); content.addView(list); notesList("",trash,list); search.addTextChangedListener(object:TextWatcher { override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}; override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){notesList(s.toString(),trash,list)}; override fun afterTextChanged(s:Editable?){} }) }
 "Scan" -> { content.addView(tools(iconAction(tr("Settings"),"Settings"){scanPreferences()},iconAction(tr("Camera"),"Scan"){openNativeCamera()},iconAction(tr("Gallery"),"Image"){picker.launch("image/*")})); if(pages.isEmpty()) content.addView(emptyState(tr("Ready to scan"),"Captured pages will appear here.","Scan")) else {
 scanIndex=scanIndex.coerceIn(0,pages.lastIndex); val index=scanIndex; val bitmap=pages[index]
 content.addView(tools(compact("‹"){if(scanIndex>0){scanIndex--;show("Scan")}},text("Page ${index+1} of ${pages.size}",14f),compact("›"){if(scanIndex<pages.lastIndex){scanIndex++;show("Scan")}}))
 val pager=androidx.viewpager2.widget.ViewPager2(this)
 pager.adapter=object:androidx.recyclerview.widget.RecyclerView.Adapter<androidx.recyclerview.widget.RecyclerView.ViewHolder>(){
 override fun getItemCount()=pages.size
 override fun onCreateViewHolder(parent:android.view.ViewGroup,viewType:Int):androidx.recyclerview.widget.RecyclerView.ViewHolder {val frame=FrameLayout(parent.context);frame.layoutParams=android.view.ViewGroup.LayoutParams(-1,-1);return object:androidx.recyclerview.widget.RecyclerView.ViewHolder(frame){}}
 override fun onBindViewHolder(holder:androidx.recyclerview.widget.RecyclerView.ViewHolder,position:Int){val frame=holder.itemView as FrameLayout;frame.removeAllViews();val preview=ScanZoomView(this@MainActivity).apply{setImageBitmap(pages[position])};frame.addView(preview,FrameLayout.LayoutParams(-1,-1));frame.addView(android.widget.Button(this@MainActivity).apply{text="×";contentDescription="Remove page ${position+1}";setOnClickListener{val i=holder.bindingAdapterPosition;if(i>=0)workspaceDialog(this@MainActivity).setTitle(tr("Remove this page?")).setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Remove")){_,_->pages.removeAt(i);show("Scan")}.show()}},FrameLayout.LayoutParams(dp(52),dp(52),android.view.Gravity.TOP or android.view.Gravity.END))}
 };pager.setCurrentItem(index,false);pager.registerOnPageChangeCallback(object:androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback(){override fun onPageScrollStateChanged(state:Int){if(state==androidx.viewpager2.widget.ViewPager2.SCROLL_STATE_IDLE && pager.currentItem!=index){scanIndex=pager.currentItem;show("Scan")}}});content.addView(pager,LinearLayout.LayoutParams(-1,dp((resources.configuration.screenHeightDp*0.48f).toInt().coerceIn(220,520))))
 val strip=HorizontalScrollView(this);val thumbnails=LinearLayout(this);pages.forEachIndexed {i,b-> thumbnails.addView(ImageView(this).apply {setImageBitmap(b);scaleType=ImageView.ScaleType.CENTER_CROP;alpha=if(i==index)1f else .65f;contentDescription="Page ${i+1}";setOnClickListener {scanIndex=i;show("Scan")}},LinearLayout.LayoutParams(dp(64),dp(80)).apply {setMargins(dp(3),0,dp(3),0)})};strip.addView(thumbnails);content.addView(strip);strip.post {strip.scrollTo(dp(70)*index,0)}
 content.addView(tools(iconAction(tr("Rotate"),"Rotate"){pages[index]=Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,android.graphics.Matrix().apply { postRotate(90f) },true); show("Scan")},iconAction(tr("Enhance"),"Appearance"){scanEdit(index)},iconAction(tr("Crop"),"Scan"){manualCrop(index)},iconAction(tr("Smart crop"),"Scan"){perspectiveCrop(index)})); content.addView(actionMenu("Page options",compact(tr("Export image")){exportScanImage(index)},compact(tr("Reset crop")){val original=cropOriginals[bitmap];if(original!=null){pages[index]=original;show("Scan")}else Toast.makeText(this,"No saved crop original",Toast.LENGTH_SHORT).show()},compact(tr("Reorder pages")){reorderScanPages()},compact(tr("Move left")){if(index>0){java.util.Collections.swap(pages,index,index-1);show("Scan")}},compact(tr("Move right")){if(index<pages.lastIndex){java.util.Collections.swap(pages,index,index+1);show("Scan")}}));  content.addView(button("Save ${pages.size} ${if(pages.size==1) "page" else "pages"} as PDF"){exportScanOptions()}) } }

 "Files" -> filesScreen()
 "PDF Tools" -> pdfTools()
 "OCR" -> { section(tr("Text recognition"),"Extract text from images offline"); content.addView(actionCard(tr("English"),"Latin script recognition","OCR",0xff3268ce.toInt()){pickOcr("eng")}); content.addView(actionCard(tr("Hindi · हिन्दी"),"Devanagari script recognition","OCR",0xff7953c8.toInt()){pickOcr("hin")}); content.addView(actionCard(tr("Bengali · বাংলা"),"Offline Bengali recognition","OCR",0xff008b79.toInt()){pickOcr("ben")}) }
 "Private Vault" -> vaultScreen()
 "More" -> { section(tr("Document tools"),"Work with your files"); content.addView(actionCard(tr("PDF Tools"),"Merge, extract and protect PDFs","PDF Tools",0xffc74959.toInt()){show("PDF Tools")}); content.addView(actionCard(tr("OCR"),"Extract text from images","OCR",0xff7953c8.toInt()){show("OCR")}); section(tr("Privacy & data"),"Manage your workspace"); content.addView(actionCard(tr("Private Vault"),"Encrypted private notes and files","Private Vault",0xff187e99.toInt()){show("Private Vault")}); content.addView(actionCard(tr("Backup & Restore"),"Export and import workspace","Backup & Restore",0xff5264a7.toInt()){show("Backup & Restore")}); section(tr("Preferences"),"Customize and learn more"); content.addView(actionCard(tr("Settings"),"Appearance and text size","Settings",accent){show("Settings")}); content.addView(actionCard(tr("About"),"Version and developer information","About",0xff64748b.toInt()){show("About")}) }
 "Backup & Restore" -> backupScreen()
 "Settings" -> settingsScreen()
 "Security" -> securityScreen()
 "About" -> showAbout()
 else -> content.addView(emptyState(tr("Coming soon"),"This module is planned for a future update.",page))
 }
 }
 private var attachmentNote:Long?=null
 private val noteAttachmentPicker=registerForActivityResult(ActivityResultContracts.GetContent()){ uri ->
 val id=attachmentNote; attachmentNote=null
 if(uri!=null && id!=null) safely {
 val name=contentResolver.query(uri,null,null,null,null)?.use { c -> if(c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME)) else null } ?: "Attachment"
 val dir=File(filesDir,"note-attachments/$id").apply { mkdirs() }
 val dest=File(dir,"${System.nanoTime()}-${File(name).name}")
 try { contentResolver.openInputStream(uri)?.use { input -> dest.outputStream().use { output -> input.copyTo(output) } } ?: error("Cannot open attachment") } catch(e:Exception){dest.delete(); throw e}
 store.readableDatabase.query("notes",null,"id=?",arrayOf(id.toString()),null,null,null).use { c -> if(c.moveToFirst() && screen=="Editor") edit(id,c.getString(1),c.getString(2)) }
 Toast.makeText(this,"Attachment saved",Toast.LENGTH_SHORT).show()
 }
 }
 private var voiceRecorder:android.media.MediaRecorder?=null
 private var voiceTemp:File?=null
 private var voiceDialog:androidx.appcompat.app.AlertDialog?=null
 private var voicePermissionNote:Long?=null
 private val voicePermission=registerForActivityResult(ActivityResultContracts.RequestPermission()){ granted ->
 val key=voicePermissionNote; voicePermissionNote=null
 if(granted && key!=null && !workspaceLocked() && screen=="Editor") recordVoice(key)
 else if(!granted) Toast.makeText(this,"Microphone permission denied",Toast.LENGTH_SHORT).show()
 }
 private fun cancelVoice(){
 val recorder=voiceRecorder; voiceRecorder=null
 try { recorder?.release() } catch(_:Exception){}
 voiceTemp?.delete(); voiceTemp=null
 val dialog=voiceDialog; voiceDialog=null; dialog?.dismiss()
 }
 private fun recordVoice(key:Long){
 if(workspaceLocked() || voiceRecorder!=null) return
 if(androidx.core.content.ContextCompat.checkSelfPermission(this,android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){voicePermissionNote=key;voicePermission.launch(android.Manifest.permission.RECORD_AUDIO);return}
 safely {
 val dir=File(filesDir,"note-attachments/$key"); require(dir.isDirectory || dir.mkdirs())
 val temp=File.createTempFile("voice-",".tmp",cacheDir); voiceTemp=temp
 try {
 val recorder=android.media.MediaRecorder(); voiceRecorder=recorder
 recorder.setAudioSource(android.media.MediaRecorder.AudioSource.MIC)
 recorder.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4)
 recorder.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC)
 recorder.setOutputFile(temp.absolutePath); recorder.setMaxDuration(600000); recorder.prepare(); recorder.start()
 fun finishRecording(){
 if(voiceRecorder!==recorder) return
 try { recorder.stop(); recorder.release(); voiceRecorder=null
 require(temp.length()>0){"Recording is empty"}
 val out=File(dir,"${System.nanoTime()}-Voice-${System.currentTimeMillis()}.m4a")
 try { temp.copyTo(out,false) } catch(e:Exception){out.delete();throw e}
 cancelVoice()
 if(!workspaceLocked()) { store.readableDatabase.rawQuery("SELECT title,body FROM notes WHERE id=?",arrayOf(key.toString())).use { c->if(c.moveToFirst()) edit(key,c.getString(0),c.getString(1)) } }
 Toast.makeText(this,"Voice attachment saved",Toast.LENGTH_SHORT).show()
 } catch(e:Exception){cancelVoice();Toast.makeText(this,"Recording could not be saved: ${e.message}",Toast.LENGTH_LONG).show()}
 }
 val dialog=workspaceDialog(this).setTitle(tr("Recording voice note")).setMessage("Microphone active • maximum 10 minutes. Stop and save before leaving this screen.").setPositiveButton(tr("Stop & save")){_,_->finishRecording()}.setNegativeButton(tr("Discard")){_,_->cancelVoice()}.setCancelable(false).create()
 voiceDialog=dialog; dialog.show()
 val started=android.os.SystemClock.elapsedRealtime()
 val timer=android.os.Handler(android.os.Looper.getMainLooper())
 timer.post(object:Runnable { override fun run(){ if(voiceRecorder!==recorder || !dialog.isShowing) return; val seconds=(android.os.SystemClock.elapsedRealtime()-started)/1000; dialog.setMessage(String.format(java.util.Locale.US,"Recording %02d:%02d • maximum 10 minutes",seconds/60,seconds%60)); timer.postDelayed(this,500) } })
 recorder.setOnInfoListener { _,what,_-> if(what==android.media.MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) finishRecording() }
 } catch(e:Exception){cancelVoice();throw e}
 }
 }
 private var audioPlayer:android.media.MediaPlayer?=null
 private var audioDialog:androidx.appcompat.app.AlertDialog?=null
 private fun stopAudio(){ val player=audioPlayer; audioPlayer=null; try { player?.release() } catch(_:Exception){}; val dialog=audioDialog; audioDialog=null; dialog?.dismiss() }
 private fun playAttachment(file:File){
 if(workspaceLocked()) return
 stopAudio()
 safely {
 val player=android.media.MediaPlayer(); audioPlayer=player
 try {
 player.setDataSource(file.absolutePath); player.prepare()
 val panel=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(20),dp(12),dp(20),dp(12)) }
 val status=text(tr("00:00"),16f); panel.addView(status)
 val seek=SeekBar(this).apply { max=player.duration.coerceAtLeast(1) }; panel.addView(seek)
 val toggle=button(tr("Play")){ if(audioPlayer===player){ if(player.isPlaying) player.pause() else player.start() } }; panel.addView(toggle)
 seek.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(b:SeekBar?,p:Int,u:Boolean){if(u && audioPlayer===player) player.seekTo(p)}; override fun onStartTrackingTouch(b:SeekBar?){}; override fun onStopTrackingTouch(b:SeekBar?){} })
 val dialog=workspaceDialog(this).setTitle(file.name.substringAfter('-')).setView(panel).setPositiveButton(tr("Close"),null).create(); audioDialog=dialog
 dialog.setOnDismissListener { if(audioPlayer===player) stopAudio() }; dialog.show()
 val handler=android.os.Handler(android.os.Looper.getMainLooper())
 handler.post(object:Runnable { override fun run(){ if(audioPlayer!==player || !dialog.isShowing) return; try { val ms=player.currentPosition; seek.progress=ms; status.text=String.format(java.util.Locale.US,"%02d:%02d / %02d:%02d",ms/60000,ms/1000%60,player.duration/60000,player.duration/1000%60); toggle.text=if(player.isPlaying) "Pause" else "Play"; handler.postDelayed(this,300) } catch(_:Exception){stopAudio()} } })
 } catch(e:Exception){stopAudio();throw e}
 }
 }
 private fun edit(id:Long?,title:String,body:String) {
 if(workspaceLocked()){enforceAppLock();return}
 show("Editor")
 content.removeAllViews()
 var noteId=id
 var category="General"; var pinned=false; var favorite=false
 if(id!=null) store.readableDatabase.query("notes",null,"id=?",arrayOf(id.toString()),null,null,null).use { if(it.moveToFirst()){category=it.getString(4); pinned=it.getInt(5)==1; favorite=it.getInt(7)==1} }
 val t=field(tr("Title"),title).apply { textSize=24f; setTypeface(workspaceTypeface(),android.graphics.Typeface.BOLD) }; val cat=field(tr("Category"),category); val pin=CheckBox(this).apply { text="Pin note"; isChecked=pinned }; val fav=CheckBox(this).apply { text="Favorite"; isChecked=favorite }; val b=field(tr("Write your note"),body).apply { minLines=10; textSize=17f; setPadding(dp(16),dp(16),dp(16),dp(16)); background=bg(surface); gravity=48; inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE }
 fun save(){ if(noteId==null && t.text.isBlank() && b.text.isBlank()) return; val values=ContentValues().apply { put("title",t.text.toString()); put("body",b.text.toString()); put("category",cat.text.toString()); put("pinned",if(pin.isChecked) 1 else 0); put("favorite",if(fav.isChecked) 1 else 0); put("updated",System.currentTimeMillis()) }; if(noteId==null) noteId=store.writableDatabase.insertOrThrow("notes",null,values) else store.writableDatabase.update("notes",values,"id=?",arrayOf(noteId.toString())) }
 val notePrefs=getSharedPreferences("note_appearance",MODE_PRIVATE)
 fun applyNoteColor(color:Int){ b.background=bg(color); b.setTextColor(if(android.graphics.Color.luminance(color)>0.45f) Color.BLACK else Color.WHITE) }
 id?.let { existing ->
 val html=notePrefs.getString("html_$existing",null)
 if(html!=null && notePrefs.getString("plain_$existing",null)==body){ val styled=android.text.Html.fromHtml(html,android.text.Html.FROM_HTML_MODE_LEGACY); if(styled.toString().trimEnd('\n')==body.trimEnd('\n')) { b.setText(styled); if(b.text.length>body.length) b.text.delete(body.length,b.text.length) } }
 if(notePrefs.contains("color_$existing")) applyNoteColor(notePrefs.getInt("color_$existing",surface))
 }
 fun saveStyle(){ save(); noteId?.let { key -> notePrefs.edit().putString("html_$key",android.text.Html.toHtml(b.text,android.text.Html.TO_HTML_PARAGRAPH_LINES_INDIVIDUAL)).putString("plain_$key",b.text.toString()).apply() } }
 fun format(kind:Int){ val start=minOf(b.selectionStart,b.selectionEnd); val end=maxOf(b.selectionStart,b.selectionEnd); if(start<0 || start==end){ Toast.makeText(this,"Select text first",Toast.LENGTH_SHORT).show(); return }; val span:Any=when(kind){0->android.text.style.StyleSpan(android.graphics.Typeface.BOLD);1->android.text.style.StyleSpan(android.graphics.Typeface.ITALIC);else->android.text.style.UnderlineSpan()}; b.text.setSpan(span,start,end,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); saveStyle() }
 val formatting=LinearLayout(this)
 listOf("B","I","U").forEachIndexed { index,label -> formatting.addView(colorCompact(label,richColor(listOf("Notes","Vault","OCR")[index])){format(index)}.apply { contentDescription=listOf("Bold","Italic","Underline")[index] },LinearLayout.LayoutParams(0,-2,1f)) }
 val toolbar=LinearLayout(this).apply { gravity=android.view.Gravity.CENTER_VERTICAL; background=panelBg(accent); setPadding(dp(8),dp(4),dp(8),dp(4)) }
 toolbar.addView(colorCompact("Back",richColor("Others")){saveStyle();show("Notes")},LinearLayout.LayoutParams(0,-2,1f)); toolbar.addView(colorCompact("Save",richColor("Backup")){saveStyle();show("Notes")},LinearLayout.LayoutParams(0,-2,1f).apply { leftMargin=dp(8) }); content.addView(toolbar); content.addView(t); content.addView(cat)
 val flags=LinearLayout(this).apply { gravity=android.view.Gravity.CENTER_VERTICAL }; pin.setTextColor(navy); fav.setTextColor(navy); flags.addView(pin,LinearLayout.LayoutParams(0,-2,1f)); flags.addView(fav,LinearLayout.LayoutParams(0,-2,1f)); content.addView(flags); content.addView(b); val fixedTools=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; background=panelBg(accent); setPadding(dp(8),0,dp(8),dp(4)) }; screenRoot.addView(fixedTools,LinearLayout.LayoutParams(-1,-2)); fixedTools.addView(formatting); val formatMenu=actionMenu("Formatting & share",compact(tr("Clear style")){ val a=minOf(b.selectionStart,b.selectionEnd); val z=maxOf(b.selectionStart,b.selectionEnd); if(a>=0 && z>a){ b.text.getSpans(a,z,android.text.style.CharacterStyle::class.java).forEach { span -> b.text.removeSpan(span) }; saveStyle() } },compact(tr("Color")){ val names=arrayOf("Default","Cream","Mint","Sky","Rose","Lavender"); val colors=intArrayOf(surface,0xfffff4ce.toInt(),0xffd9f5e5.toInt(),0xffdceeff.toInt(),0xffffe0e8.toInt(),0xffeee1ff.toInt()); workspaceDialog(this).setTitle(tr("Note color")).setItems(names){_,which-> save(); noteId?.let { key -> if(which==0) notePrefs.edit().remove("color_$key").apply() else notePrefs.edit().putInt("color_$key",colors[which]).apply() }; applyNoteColor(colors[which]) }.show() },compact(tr("Share")){ saveStyle(); startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type="text/plain"; putExtra(Intent.EXTRA_TEXT,t.text.toString()+"\n\n"+b.text.toString()) },"Share note")) }); val checkMenu=actionMenu("Checklist",compact(tr("Add checklist")){ val at=b.selectionStart.coerceAtLeast(0); b.text.insert(at,"\n☐ ") },compact(tr("Toggle check")){ val at=b.selectionStart.coerceAtLeast(0); val start=b.text.toString().lastIndexOf('\n',at-1)+1; if(start<b.length()){ val ch=b.text[start]; if(ch=='☐'||ch=='☑') b.text.replace(start,start+1,if(ch=='☐') "☑" else "☐") } }); content.addView(tools(menuCard(tr("Format & share"),"Typography",richColor("Vault")){formatMenu.performClick()},menuCard(tr("Checklist"),"Notes",richColor("Backup")){checkMenu.performClick()}));
 fun attach(mime:String){ saveStyle(); val key=noteId; if(key==null){Toast.makeText(this,"Enter a title or note first",Toast.LENGTH_SHORT).show(); return}; attachmentNote=key; noteAttachmentPicker.launch(mime) }
 val attachAction=actionMenu("Attach",compact(tr("Image")){attach("image/*")},compact(tr("File")){attach("*/*")},compact(tr("Audio file")){attach("audio/*")})
 val reminderAction=button(tr("Reminder")){
 saveStyle(); val key=noteId
 if(key==null){Toast.makeText(this,"Enter a note first",Toast.LENGTH_SHORT).show()} else {
 val current=NoteReminder.time(this,key)
 workspaceDialog(this).setTitle(tr("Note reminder")).setMessage(if(current>0) java.text.DateFormat.getDateTimeInstance().format(java.util.Date(current)) else "No reminder set").setPositiveButton(tr("Set / edit")){_,_->
 if(android.os.Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),908);Toast.makeText(this,"Allow notifications, then set reminder again",Toast.LENGTH_LONG).show()} else {
 val cal=java.util.Calendar.getInstance(); if(current>System.currentTimeMillis())cal.timeInMillis=current
 android.app.DatePickerDialog(this,{_,y,m,d->
 android.app.TimePickerDialog(this,{_,h,min-> safely { cal.set(y,m,d,h,min,0);cal.set(java.util.Calendar.MILLISECOND,0);NoteReminder.schedule(this,key,cal.timeInMillis);Toast.makeText(this,"Reminder scheduled (approximate time)",Toast.LENGTH_LONG).show() }},cal.get(java.util.Calendar.HOUR_OF_DAY),cal.get(java.util.Calendar.MINUTE),true).show()
 },cal.get(java.util.Calendar.YEAR),cal.get(java.util.Calendar.MONTH),cal.get(java.util.Calendar.DAY_OF_MONTH)).show()
 }
 }.setNeutralButton(tr("Cancel reminder")){_,_->NoteReminder.cancel(this,key)}.setNegativeButton(tr("Close"),null).show()
 }
 }
 val drawingAction=button(tr("Handwriting / drawing")){
 if(t.text.isBlank() && b.text.isBlank() && noteId==null) t.setText("Handwritten note")
 saveStyle(); noteId?.let { key -> DrawingPad.open(this) { bitmap -> safely {
 val dir=File(filesDir,"note-attachments/$key"); require(dir.isDirectory || dir.mkdirs())
 val out=File(dir,"${System.nanoTime()}-Drawing.png")
 try { out.outputStream().use { require(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) } } catch(e:Exception){out.delete();throw e}
 edit(key,t.text.toString(),b.text.toString())
 } } }
 }
 val voiceAction=button(tr("Record voice note")){ if(t.text.isBlank() && b.text.isBlank() && noteId==null) t.setText("Voice note"); saveStyle(); noteId?.let { recordVoice(it) } }
 fixedTools.addView(tools(menuCard(tr("Attach"),"Files",richColor("Notes")){attachAction.performClick()},menuCard(tr("Reminder"),"Reminder",richColor("Files")){reminderAction.performClick()},menuCard(tr("Draw"),"Draw",richColor("Vault")){drawingAction.performClick()},menuCard(tr("Voice"),"Voice",richColor("PDF")){voiceAction.performClick()}))
 noteId?.let { key -> File(filesDir,"note-attachments/$key").listFiles()?.sortedBy { it.name }?.forEach { file ->
 content.addView(actionCard(file.name.substringAfter('-'),"Attachment · ${file.length()/1024} KB","Files",accent){
 workspaceDialog(this).setTitle(file.name.substringAfter('-')).setItems(arrayOf("Open","Remove","Rename")){_,choice ->
 if(choice==0 && mime(file.name).startsWith("audio/")) playAttachment(file)
 else if(choice==0) safely { val uri=fileUri(file); val mime=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"; startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW).setDataAndType(uri,mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),"Open attachment")) }
 else if(choice==2){ val e=field(tr("Attachment name"));e.setText(file.name.substringAfter('-'));workspaceDialog(this).setTitle(tr("Rename attachment")).setView(e).setPositiveButton(tr("Save")){_,_->safely { val name=e.text.toString().trim();require(name.isNotEmpty() && name==File(name).name && name!="." && name!=".." && !name.contains('\\')) { "Invalid name" };val dest=File(file.parentFile,file.name.substringBefore('-')+"-"+name);if(dest!=file){require(!dest.exists() && file.renameTo(dest)){"Rename failed"}};saveStyle();edit(key,t.text.toString(),b.text.toString()) }}.setNegativeButton(tr("Cancel"),null).show() }
 else workspaceDialog(this).setTitle(tr("Remove attachment?")).setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Remove")){_,_-> saveStyle(); if(file.delete()) edit(key,t.text.toString(),b.text.toString()) }.show()
 }.show()
 })
 } }
 val watcher=object:TextWatcher { override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}; override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){saveStyle()}; override fun afterTextChanged(s:Editable?){} }; listOf(t,cat,b).forEach { it.addTextChangedListener(watcher) }; pin.setOnCheckedChangeListener { _,_ -> save() }; fav.setOnCheckedChangeListener { _,_ -> save() }
 content.addView(actionMenu("More note actions",button(tr("Move to recycle bin")){ workspaceDialog(this).setTitle(tr("Move note to recycle bin?")).setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("Move")){_,_-> noteId?.let { NoteReminder.cancel(this,it); store.writableDatabase.execSQL("UPDATE notes SET deleted=1 WHERE id=?",arrayOf(it)) }; show("Notes") }.show() }.apply { backgroundTintList=android.content.res.ColorStateList.valueOf(0xffa83245.toInt()) }))
 }
 override fun onBackPressed(){ if(workspaceLocked()){finish();return}; if(screen!="Home") show(if(screen=="Editor") "Notes" else "Home") else super.onBackPressed() }
 override fun onDestroy(){ privateImportForeground=false; privateImportProgress?.dismiss(); scanWorker.shutdownNow(); stopAudio(); cancelVoice(); store.close(); super.onDestroy() }
}
