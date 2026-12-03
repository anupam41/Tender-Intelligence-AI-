package com.tenderintelligence.ai;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.net.Uri;
import android.os.*;
import android.view.View;
import android.webkit.*;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** Owns one user-started scan. The screen can detach without stopping the job. */
public final class GemScanService extends Service {
 static final String START="scan.start", STOP="scan.stop";
 private static final String URL="https://bidplus.gem.gov.in/all-bids", CHANNEL="gem_search";
 private static final int NOTE=731, PAGE_LIMIT=25;
 private final Handler ui=new Handler(Looper.getMainLooper());
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private volatile boolean stopped,destroyed;
 private volatile String stopReason;
 static volatile boolean inProcess;
 private boolean active;
 // The device test supplies a real WebView backed by a local GeM listing fixture.
 static java.util.function.Function<Context,WebView> webViewFactory=WebView::new;
 private WebView web;
 private String scannerScript;

 @Override public void onCreate(){
  super.onCreate();
  getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"Tender scans",NotificationManager.IMPORTANCE_LOW));
 }
 private Notification notification(String message){
  Intent open=new Intent(this,GemBrowserActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
  PendingIntent tap=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  PendingIntent cancel=PendingIntent.getService(this,1,new Intent(this,GemScanService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE);
  return new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.stat_notify_sync)
    .setContentTitle("Tender Radar").setContentText(message).setContentIntent(tap).setOnlyAlertOnce(true)
    .addAction(new Notification.Action.Builder(null,"Stop",cancel).build()).setOngoing(true).build();
 }
 @Override public int onStartCommand(Intent intent,int flags,int startId){
  if(intent!=null && STOP.equals(intent.getAction())){
   stopped=true;stopReason="Stopped by user";
   if(!active){worker.execute(()->{ScanStore.get(this).status("stopped","Stopped by user");ui.post(()->stopSelfResult(startId));});}
   return START_NOT_STICKY;
  }
  if(active)return START_STICKY;
  Notification note=notification("Opening GeM");
  if(Build.VERSION.SDK_INT>=29)startForeground(NOTE,note,ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);else startForeground(NOTE,note);
  active=true;inProcess=true;stopped=false;stopReason=null;
  worker.execute(()->runScan(intent==null));
  return START_STICKY;
 }
 @Override public void onTimeout(int startId,int type){stopReason="Android background time limit reached";stopped=true;stopSelf();}
 private void check() throws InterruptedException{if(stopped||destroyed||Thread.currentThread().isInterrupted())throw new InterruptedException();}
 private void runScan(boolean systemRestart){
  ScanStore store=ScanStore.get(this);
  try{
   ScanStore.State s=store.state();
   if(systemRestart && !"running".equals(s.status))return;
   String[] terms=EquipmentKeywords.queries();
   boolean resume=("running".equals(s.status)||"paused".equals(s.status)||"stopped".equals(s.status)) && !s.term.isEmpty();
   if(!resume){store.start(UUID.randomUUID().toString(),terms[0]);s=store.state();}
   int index=Arrays.asList(terms).indexOf(s.term);
   if(index<0)throw new IOException("Scan keyword changed. Start a new scan.");
   String session=s.session;int capped=s.capped;
   store.status("running",s.page>0?"Recovering "+s.term+" from page one with duplicate checking":"Opening GeM");
   try(InputStream in=getAssets().open("gem-scan.js");ByteArrayOutputStream data=new ByteArrayOutputStream()){
    byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)data.write(b,0,n);scannerScript=data.toString("UTF-8");
   }
   openPortal();
   for(;index<terms.length;index++){
    check();String term=terms[index];
    String label=(index+1)+"/"+terms.length+" • "+term;
    store.status("running","Searching "+label);
    getSystemService(NotificationManager.class).notify(NOTE,notification(label));
    boolean submitted=false;
    for(int attempt=0;attempt<12 && !submitted;attempt++){
     check();submitted=evaluate("window.tenderRadar.search("+JSONObject.quote(term)+")").equals("\"ok\"");
     if(!submitted)Thread.sleep(1000);
    }
    if(!submitted)throw new IOException("Search controls unavailable for "+term);
    Set<String> seen=new HashSet<>();
    for(int page=1;;page++){
     JSONObject result=awaitPage();String outcome=result.getString("state");
     JSONArray items=result.optJSONArray("items");if(items==null)items=new JSONArray();
     if(outcome.equals("ready") && !seen.add(result.getString("signature")))throw new IOException("Repeated GeM page for "+term);
     boolean more=result.optBoolean("hasNext");
     boolean limited=more && page>=PAGE_LIMIT;
     boolean end=!more||limited;
     if(limited)capped++;
     String nextTerm=end?(index+1<terms.length?terms[index+1]:""):term;
     check();
     store.commitPage(session,items,nextTerm,end?0:page,capped,label+" • page "+page+(limited?" • limit reached":""));
     if(end)break;
     if(!"true".equals(evaluate("window.tenderRadar.next()")))throw new IOException("Next page unavailable for "+term);
    }
   }
   store.status("complete",capped==0?"Scan complete":"Scan complete • "+capped+" categories reached the 25-page limit");
  }catch(Exception e){
   if(stopped)store.status("Stopped by user".equals(stopReason)?"stopped":"paused",stopReason==null?"Scan interrupted":stopReason);
   else if(!destroyed){
    android.util.Log.w("TenderRadar","GeM scan paused",e);
    store.status("paused","Scan paused • "+(e.getMessage()==null?"GeM did not respond":e.getMessage()));
   }
  }finally{
   ui.post(()->{active=false;stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();});
  }
 }
 private JSONObject awaitPage() throws Exception{
  for(int i=0;i<35;i++){
   check();Thread.sleep(1000);
   String raw=evaluate("JSON.stringify(window.tenderRadar.read())");
   JSONObject result=new JSONObject(new JSONArray("["+raw+"]").getString(0));
   switch(result.getString("state")){
    case "ready":case "empty":return result;
    case "failed":throw new IOException(result.optString("reason","GeM listing failed"));
   }
  }
  throw new IOException("GeM did not confirm the requested results. Tap Resume to retry.");
 }
 private void openPortal() throws Exception{
  CompletableFuture<Boolean> ready=new CompletableFuture<>();
  ui.post(()->{
   if(destroyed){ready.cancel(false);return;}
   try{
    web=webViewFactory.apply(this);
    web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);
    int w=getResources().getDisplayMetrics().widthPixels,h=getResources().getDisplayMetrics().heightPixels;
    web.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
    web.layout(0,0,w,h);
    web.setWebViewClient(new WebViewClient(){
     @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest req){return !official(req.getUrl());}
     @Override public void onPageFinished(WebView view,String url){
      if(!official(Uri.parse(url))){ready.completeExceptionally(new IOException("Unexpected portal address"));return;}
      view.evaluateJavascript(scannerScript+"\n;typeof window.tenderRadar === 'object'",v->ready.complete("true".equals(v)));
     }
     @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){
      if(r.isForMainFrame())ready.completeExceptionally(new IOException("Could not load GeM"));
     }
     @Override public boolean onRenderProcessGone(WebView view,RenderProcessGoneDetail detail){
      if(web==view)web=null;view.destroy();ready.completeExceptionally(new IOException("GeM browser closed"));return true;
     }
    });
    web.loadUrl(URL);
   }catch(RuntimeException e){ready.completeExceptionally(e);}
  });
  if(!waitFor(ready,45))throw new IOException("Could not prepare GeM search");
 }
 private static boolean official(Uri url){return "https".equalsIgnoreCase(url.getScheme()) && "bidplus.gem.gov.in".equalsIgnoreCase(url.getHost());}
 private String evaluate(String js) throws Exception{
  check();CompletableFuture<String> reply=new CompletableFuture<>();
  ui.post(()->{
   if(web==null||destroyed||!official(Uri.parse(String.valueOf(web.getUrl())))){reply.completeExceptionally(new IOException("GeM browser unavailable"));return;}
   try{web.evaluateJavascript(js,reply::complete);}catch(RuntimeException e){reply.completeExceptionally(e);}
  });
  return waitFor(reply,10);
 }
 private <T>T waitFor(CompletableFuture<T> future,int seconds)throws Exception{
  for(int i=0;i<seconds;i++){check();try{return future.get(1,TimeUnit.SECONDS);}catch(TimeoutException pending){}}
  throw new IOException("GeM response timed out");
 }
 @Override public void onDestroy(){
  inProcess=false;destroyed=true;worker.shutdownNow();
  if(web!=null){web.stopLoading();web.destroy();web=null;}
  super.onDestroy();
 }
 @Override public android.os.IBinder onBind(Intent intent){return null;}
}
