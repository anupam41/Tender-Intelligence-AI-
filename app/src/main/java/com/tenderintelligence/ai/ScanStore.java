package com.tenderintelligence.ai;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.CopyOnWriteArraySet;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** A page and its recovery position become visible in the same SQLite transaction. */
final class ScanStore extends SQLiteOpenHelper {
 static final CopyOnWriteArraySet<Runnable> observers=new CopyOnWriteArraySet<>();
 private final Handler main=new Handler(Looper.getMainLooper());
 static final java.util.concurrent.ExecutorService READS=java.util.concurrent.Executors.newSingleThreadExecutor();
 private static ScanStore instance;
 private final Context app;
 static synchronized ScanStore get(Context context) {
  if(instance==null) instance=new ScanStore(context.getApplicationContext());
  return instance;
 }
 private ScanStore(Context context){super(context,"gem_scan.db",null,1);app=context;}
 @Override public void onCreate(SQLiteDatabase db){
  db.execSQL("CREATE TABLE scan (id INTEGER PRIMARY KEY, session TEXT, status TEXT, term TEXT, page INTEGER, capped INTEGER, message TEXT)");
  db.execSQL("INSERT INTO scan VALUES(1,'legacy','idle','',0,0,'Ready to scan')");
  db.execSQL("CREATE TABLE bids (revision INTEGER PRIMARY KEY AUTOINCREMENT, session TEXT NOT NULL, bid TEXT NOT NULL UNIQUE, body TEXT NOT NULL)");
  db.execSQL("CREATE INDEX bids_session ON bids(session,revision)");
  String raw=app.getSharedPreferences("GemBrowserActivity",0).getString("gem_collected","[]");
  try{JSONArray old=new JSONArray(raw);for(int i=0;i<old.length();i++){
   JSONObject bid=old.optJSONObject(i);if(bid!=null && !bid.optString("bidId").isEmpty()) put(db,"legacy",bid);
  }}catch(JSONException e){android.util.Log.w("TenderRadar","Could not read previous scan",e);}
 }
 @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion){throw new IllegalStateException("Missing scan database migration");}
 static final class State {
  final String session,status,term,message; final int page,capped;
  State(Cursor c){session=c.getString(0);status=c.getString(1);term=c.getString(2);page=c.getInt(3);capped=c.getInt(4);message=c.getString(5);}
 }
 private State state(SQLiteDatabase db){
  try(Cursor c=db.rawQuery("SELECT session,status,term,page,capped,message FROM scan WHERE id=1",null)){c.moveToFirst();return new State(c);}
 }
 State state(){return state(getReadableDatabase());}
 private static void put(SQLiteDatabase db,String session,JSONObject item){
  ContentValues values=new ContentValues();values.put("session",session);values.put("bid",item.optString("bidId"));values.put("body",item.toString());
  if(db.insertWithOnConflict("bids",null,values,SQLiteDatabase.CONFLICT_REPLACE)<0) throw new android.database.SQLException("Could not save bid");
 }
 private void notifyUi(){for(Runnable observer:observers)main.post(observer);}
 void start(String session,String term){
  SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
  try{db.delete("bids",null,null);db.execSQL("UPDATE scan SET session=?,status='running',term=?,page=0,capped=0,message='Opening GeM' WHERE id=1",new Object[]{session,term});db.setTransactionSuccessful();}
  finally{db.endTransaction();} notifyUi();
 }
 void status(String status,String message){
  getWritableDatabase().execSQL("UPDATE scan SET status=?,message=? WHERE id=1",new Object[]{status,message});notifyUi();
 }
 void commitPage(String session,JSONArray items,String nextTerm,int page,int capped,String message) throws JSONException{
  SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
  try{
   for(int i=0;i<items.length();i++){
    JSONObject bid=items.getJSONObject(i);String id=bid.getString("bidId");
    try(Cursor c=db.rawQuery("SELECT body FROM bids WHERE bid=?",new String[]{id})){
     if(c.moveToFirst()){JSONObject old=new JSONObject(c.getString(0));if(!BidFields.merge(old,bid))continue;bid=old;}
    }
    put(db,session,bid);
   }
   String status=nextTerm.isEmpty()?"complete":"running";
   String detail=nextTerm.isEmpty()?(capped==0?"Scan complete":"Scan complete • "+capped+" categories reached the 25-page limit"):message;
   db.execSQL("UPDATE scan SET term=?,page=?,capped=?,message=?,status=? WHERE session=?",new Object[]{nextTerm,page,capped,detail,status,session});
   db.setTransactionSuccessful();
  }finally{db.endTransaction();}notifyUi();
 }
 static final class Snapshot {
  State state;long revision;final List<JSONObject> changes=new ArrayList<>();
 }
 Snapshot snapshot(String previous,long after) throws JSONException{
  SQLiteDatabase db=getReadableDatabase();db.beginTransactionNonExclusive();
  try{
   Snapshot snap=new Snapshot();snap.state=state(db);snap.revision=snap.state.session.equals(previous)?after:0;
   try(Cursor c=db.rawQuery("SELECT revision,body FROM bids WHERE session=? AND revision>? ORDER BY revision",new String[]{snap.state.session,Long.toString(snap.revision)})){
    while(c.moveToNext()){snap.changes.add(new JSONObject(c.getString(1)));snap.revision=c.getLong(0);}
   }db.setTransactionSuccessful();return snap;
  }finally{db.endTransaction();}
 }
}
