package in.laksh.jarvis;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.*;
import java.util.*;

/** Native SQLite with independently authenticated encrypted key/value columns. User-entered preferences only. */
public final class MemoryStore extends SQLiteOpenHelper {
    public static final class Entry {
        public final long id,updated;public final String key,value;
        Entry(long id,String key,String value,long updated){this.id=id;this.key=key;this.value=value;this.updated=updated;}
    }
    public MemoryStore(Context c){super(c.getApplicationContext(),"jarvis_preferences_v3.db",null,1);}
    public void onCreate(SQLiteDatabase db){db.execSQL("CREATE TABLE preferences (_id INTEGER PRIMARY KEY AUTOINCREMENT, key_cipher TEXT NOT NULL, value_cipher TEXT NOT NULL, updated INTEGER NOT NULL)");}
    public void onUpgrade(SQLiteDatabase db,int a,int b){throw new SQLiteException("Unsupported schema migration");}
    public boolean put(String key,String value){
        if(key==null||value==null||key.trim().isEmpty()||value.trim().isEmpty()||key.length()>80||value.length()>500||SensitiveData.hasCredential(key)||SensitiveData.hasCredential(value))return false;
        try{
            ContentValues v=new ContentValues();v.put("key_cipher",LocalCrypto.encrypt(key.trim()));v.put("value_cipher",LocalCrypto.encrypt(value.trim()));v.put("updated",System.currentTimeMillis());
            SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
            try{
                long existing=-1;try(Cursor c=db.query("preferences",new String[]{"_id","key_cipher"},null,null,null,null,null)){
                    while(c.moveToNext())if(LocalCrypto.decrypt(c.getString(1)).equalsIgnoreCase(key.trim())){existing=c.getLong(0);break;}
                }
                boolean ok=existing>=0?db.update("preferences",v,"_id=?",new String[]{Long.toString(existing)})==1:db.insert("preferences",null,v)>=0;
                if(ok)db.setTransactionSuccessful();return ok;
            }finally{db.endTransaction();}
        }catch(Exception e){return false;} // fail closed if Android Keystore is unavailable
    }
    public List<Entry> all(){
        ArrayList<Entry> result=new ArrayList<>();
        try(Cursor c=getReadableDatabase().query("preferences",new String[]{"_id","key_cipher","value_cipher","updated"},null,null,null,null,"updated DESC")){
            while(c.moveToNext()){
                try{result.add(new Entry(c.getLong(0),LocalCrypto.decrypt(c.getString(1)),LocalCrypto.decrypt(c.getString(2)),c.getLong(3)));}
                catch(Exception e){result.add(new Entry(c.getLong(0),"Encrypted item unavailable","Key unavailable; you can delete this item.",c.getLong(3)));}
            }
        }return result;
    }
    public List<Entry> find(String query){
        ArrayList<Entry> result=new ArrayList<>();String q=query.toLowerCase(Locale.ROOT).trim();
        for(Entry e:all())if(e.key.toLowerCase(Locale.ROOT).contains(q)||e.value.toLowerCase(Locale.ROOT).contains(q))result.add(e);
        return result; // local substring retrieval only, no embedding/cloud model
    }
    public boolean delete(long id){return getWritableDatabase().delete("preferences","_id=?",new String[]{Long.toString(id)})==1;}
    public int count(){try(Cursor c=getReadableDatabase().rawQuery("SELECT COUNT(*) FROM preferences",null)){return c.moveToFirst()?c.getInt(0):0;}}
}
