package local.storagelite;

import android.database.Cursor;
import android.database.sqlite.*;
import java.io.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/** App-private path index. A cancelled walk never advances the comparison. */
final class FileIndex implements Closeable {
 final SQLiteDatabase db;
 long scanned,previous;
 int skipped,added;
 static final long DAY=86400000L;
 FileIndex(File file){
  db=SQLiteDatabase.openOrCreateDatabase(file,null);
  db.execSQL("CREATE TABLE IF NOT EXISTS files(path TEXT PRIMARY KEY,n INTEGER,t INTEGER,seen INTEGER,fresh INTEGER)");
  db.execSQL("CREATE TABLE IF NOT EXISTS meta(id INTEGER PRIMARY KEY,stamp INTEGER,prior INTEGER,skipped INTEGER)");
  try(Cursor c=db.rawQuery("SELECT stamp,prior,skipped FROM meta WHERE id=1",null)){
   if(c.moveToFirst()){scanned=c.getLong(0);previous=c.getLong(1);skipped=c.getInt(2);}
  }
  // v1.2 stored a one-scan flag. Negative timestamps indicate an estimated date.
  if(db.getVersion()==0){
   db.beginTransaction();
   try{
    long now=System.currentTimeMillis();
    db.execSQL("UPDATE files SET fresh=CASE WHEN fresh=1 THEN seen WHEN t BETWEEN ? AND ? THEN -t ELSE 0 END",new Object[]{now-DAY,now});
    db.setVersion(1);
    db.setTransactionSuccessful();
   }finally{db.endTransaction();}
  }
 }
 void update(Recent job,BooleanSupplier allowed) throws IOException {
  long stamp=Math.max(scanned+1,System.currentTimeMillis());
  db.beginTransaction();
  try(SQLiteStatement write=db.compileStatement("INSERT OR REPLACE INTO files(path,n,t,seen,fresh) VALUES(?,?,?,?,COALESCE((SELECT fresh FROM files WHERE path=?),?))")){
   job.sink=(path,n,t)->{
    write.bindString(1,path);write.bindLong(2,n);write.bindLong(3,t);
    write.bindLong(4,stamp);write.bindString(5,path);write.bindLong(6,scanned==0?0:stamp);
    write.execute();
   };
   try{job.scan();}finally{job.sink=null;}
   if(job.cancel.getAsBoolean()||!allowed.getAsBoolean()||job.rootFailed)throw new IOException("Scan interrupted");
   // Retain unseen paths under unreadable folders so recovery won't count them as new.
   for(String path:job.failed){
    db.execSQL("UPDATE files SET seen=0 WHERE seen<>? AND (path=? OR instr(path,?)=1)",new Object[]{stamp,path,path+"/"});
   }
   db.execSQL("DELETE FROM files WHERE seen<>? AND seen<>0",new Object[]{stamp});
   db.execSQL("INSERT OR REPLACE INTO meta VALUES(1,?,?,?)",new Object[]{stamp,scanned,job.skipped});
   if(job.cancel.getAsBoolean())throw new IOException("Cancelled");
   db.setTransactionSuccessful();
  }finally{db.endTransaction();}
  previous=scanned;scanned=stamp;skipped=job.skipped;
 }
 List<Recent.Entry> read(Recent job,boolean onlyNew,long since){
  job.skipped=skipped;added=0;
  try(Cursor c=db.rawQuery("SELECT path,n,t,fresh FROM files WHERE seen=?",new String[]{Long.toString(scanned)})){
   while(!job.cancel.getAsBoolean()&&c.moveToNext()){
    long found=c.getLong(3);
    boolean fresh=found!=0&&Math.abs(found)>=since;
    if(fresh)added++;
    if(!onlyNew||fresh)job.accept(c.getString(0),c.getLong(1),onlyNew?Math.abs(found):c.getLong(2),fresh,found<0);
   }
  }
  return job.results();
 }
 public void close(){db.close();}
}
