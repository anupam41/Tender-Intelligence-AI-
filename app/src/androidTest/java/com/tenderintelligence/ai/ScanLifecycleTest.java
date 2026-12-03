package com.tenderintelligence.ai;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ListView;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.io.InputStream;
import java.util.Collections;
import java.util.Scanner;
import java.util.function.BooleanSupplier;
import java.util.zip.ZipFile;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ScanLifecycleTest {
 private final Context app=ApplicationProvider.getApplicationContext();
 private final ScanStore store=ScanStore.get(app);
 private static final String ID="GEM/2026/B/1717";

 @Test public void pageAndPositionCommitTogetherIncludingOnReplay() throws Exception {
  String session="page-regression";
  store.start(session,"Heater");
  JSONObject bid=new JSONObject().put("bidId",ID).put("title","GeM bid").put("deadlineText","20-12-2027 3:00 PM");
  store.commitPage(session,new JSONArray().put(bid),"Heater",1,0,"Page one");
  ScanStore.Snapshot first=store.snapshot("",0);
  assertEquals(1,first.state.page);
  assertEquals(1,first.changes.size());
  bid.put("deadlineText","20-12-2027");
  store.commitPage(session,new JSONArray().put(bid),"Heater",1,0,"Replay");
  assertTrue(store.snapshot(session,first.revision).changes.isEmpty());
  bid.put("title","HP heater").put("deadlineText","21-12-2027").put("documentLinks",new JSONArray().put("https://bidplus.gem.gov.in/showbidDocument/700"));
  store.commitPage(session,new JSONArray().put(bid),"Tank",0,0,"Next term");
  ScanStore.Snapshot changed=store.snapshot(session,first.revision);
  assertEquals("Tank",changed.state.term);
  assertEquals("HP heater",changed.changes.get(0).getString("title"));
  assertNull(BidFields.closing(changed.changes.get(0).getString("deadlineText")));
  assertEquals(java.time.Instant.parse("2027-12-20T09:30:00Z"),BidFields.closing("20-12-2027 3:00 PM").toInstant());
  assertEquals(BidFields.closing("20-12-2027 3:00 PM"),BidFields.closing("20-12-2027 3:00PM"));
  JSONObject invalid=TenderDetails.enrich(new JSONObject().put("deadline","2030-02-30").put("snippet","End date: 15-05-2030"));
  assertEquals("UNKNOWN",invalid.getString("deadlineStatus"));
  try {
   store.commitPage(session,new JSONArray().put(new JSONObject().put("bidId","rollback")).put(new JSONObject()),"",0,0,"");
   fail("Invalid page should roll back");
  } catch(org.json.JSONException expected) {
   assertEquals("Tank",store.state().term);
   assertTrue(store.snapshot(session,changed.revision).changes.isEmpty());
  }
 }

 @Test public void duplicatePagePreservesVisiblePositionWith500MatchingBids() throws Exception {
  String session="scroll-regression";
  store.start(session,"Heater");
  JSONArray page=new JSONArray();
  for(int i=0;i<500;i++)page.put(new JSONObject().put("bidId","GEM/2027/B/"+(10000+i))
    .put("title","HP heater "+i).put("deadlineText","20-12-2099 3:00 PM"));
  store.commitPage(session,page,"",0,0,"Complete");
  try(ActivityScenario<GemBrowserActivity> screen=ActivityScenario.launch(GemBrowserActivity.class)){
   await("dashboard populated",()->{
    boolean[] ready={false};
    screen.onActivity(a->{ListView list=tenderList(a.getWindow().getDecorView());ready[0]=list!=null && list.getCount()==501;});
    return ready[0];
   });
   screen.onActivity(a->tenderList(a.getWindow().getDecorView()).setSelectionFromTop(251,0));
   await("scrolled to middle",()->{
    boolean[] ready={false};
    screen.onActivity(a->ready[0]=tenderList(a.getWindow().getDecorView()).getFirstVisiblePosition()==251);
    return ready[0];
   });
   long revision=store.snapshot("",0).revision;
   store.commitPage(session,page,"",0,0,"Replay");
   assertTrue(store.snapshot(session,revision).changes.isEmpty());
   androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().waitForIdleSync();
   screen.onActivity(a->{
    ListView list=tenderList(a.getWindow().getDecorView());
    assertEquals(251,list.getFirstVisiblePosition());
    assertTrue("only visible cards are attached",list.getChildCount()>0 && list.getChildCount()<30);
    assertTrue(list.getAdapter().hasStableIds());
   });
  }
 }
 private static ListView tenderList(View view){
  if(view instanceof ListView)return (ListView)view;
  if(view instanceof ViewGroup){
   ViewGroup group=(ViewGroup)view;
   for(int i=0;i<group.getChildCount();i++){
    ListView list=tenderList(group.getChildAt(i));if(list!=null)return list;
   }
  }
  return null;
 }

 @Test public void reportContainsActualDocumentStageAndEvidence() throws Exception {
  String link="https://bidplus.gem.gov.in/showbidDocument/700";
  JSONObject bid=new JSONObject().put("bidId",ID).put("title","Cooler & coil").put("trackingStage","Quoted")
    .put("documentLinks",new JSONArray().put(link));
  JSONObject review=new JSONObject().put("source","User-imported PDF").put("report","Tube bundle");
  File report=File.createTempFile("shortlist-", ".docx",app.getCacheDir());
  try {
   TenderWordExport.writeAll(report,Collections.singletonList(bid),Collections.singletonMap(ID,review));
   try(ZipFile zip=new ZipFile(report); InputStream in=zip.getInputStream(zip.getEntry("word/document.xml"));
       Scanner scanner=new Scanner(in,"UTF-8")){
    String xml=scanner.useDelimiter("\\A").next();
    for(String expected:new String[]{link,"Quoted","User-imported PDF","Tube bundle","Cooler &amp; coil"})assertTrue(expected,xml.contains(expected));
   }
  } finally {report.delete();}
 }

 private static final String PAGE="<!doctype html><html><head><meta name='viewport' content='width=device-width'></head><body>"
   +"<form onsubmit='counter=0;advance();return false'><input id='searchBid'><button type='submit'>Search</button></form>"
   +"<div id='card' hidden><strong id='bid'></strong><div>Item: fixture pump</div><div>End Date: 20-12-2027 3:00 PM</div></div>"
   +"<button aria-label='Next page' onclick='advance()'>Next</button>"
   +"<script>let counter=0;function advance(){document.getElementById('card').hidden=false;"
   +"document.getElementById('bid').textContent='GEM/2026/B/'+(8000+(++counter));}</script></body></html>";

 @Test public void sameSessionAdvancesInBackgroundAndStopSurvivesRelaunch() throws Exception {
  store.start("lifecycle",EquipmentKeywords.queries()[0]);
  SharedPreferences prefs=app.getSharedPreferences("GemBrowserActivity",0);
  String saved=new JSONArray().put(new JSONObject().put("bidId",ID).put("title","HP heater").put("trackingStage","Quoted")).toString();
  assertTrue(prefs.edit().putString("shortlisted_tenders",saved).commit());
  installListing(PAGE);
  Intent service=new Intent(app,GemScanService.class);
  try(ActivityScenario<GemBrowserActivity> screen=ActivityScenario.launch(GemBrowserActivity.class)){
   screen.onActivity(activity->activity.startForegroundService(new Intent(service).setAction(GemScanService.START)));
   await("first page",()->store.state().page>=1);
   screen.moveToState(Lifecycle.State.CREATED);
   int before=store.state().page;
   await("background page",()->store.state().page>before);
   screen.moveToState(Lifecycle.State.RESUMED);
   screen.recreate();
   assertEquals("lifecycle",store.state().session);
   screen.onActivity(activity->activity.startService(new Intent(service).setAction(GemScanService.STOP)));
   await("persisted stop",()->"stopped".equals(store.state().status)&&!GemScanService.inProcess);
  } finally {
   app.stopService(service);
   GemScanService.webViewFactory=WebView::new;
  }
  try(ActivityScenario<GemBrowserActivity> reopened=ActivityScenario.launch(GemBrowserActivity.class)){
   assertEquals("stopped",store.state().status);
   assertEquals(saved,prefs.getString("shortlisted_tenders",""));
  }
 }

 private static void installListing(String page){
  GemScanService.webViewFactory=context->new WebView(context){
   @Override public void setWebViewClient(WebViewClient scanner){
    super.setWebViewClient(new WebViewClient(){
     @Override public WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest request){
      byte[] data=request.isForMainFrame()?page.getBytes(StandardCharsets.UTF_8):new byte[0];
      return new WebResourceResponse("text/html","UTF-8",new ByteArrayInputStream(data));
     }
     @Override public void onPageFinished(WebView view,String url){scanner.onPageFinished(view,url);}
    });
   }
  };
 }

 @Test public void lastCategoryReportsTruncatedCoverageAndStoresExactly25Pages() throws Exception {
  String[] queries=EquipmentKeywords.queries();
  store.start("capped",queries[queries.length-1]);
  installListing(PAGE);
  Intent service=new Intent(app,GemScanService.class);
  try(ActivityScenario<GemBrowserActivity> screen=ActivityScenario.launch(GemBrowserActivity.class)){
   screen.onActivity(activity->activity.startForegroundService(new Intent(service).setAction(GemScanService.START)));
   await("last category complete",()->"complete".equals(store.state().status)&&!GemScanService.inProcess,90000);
   ScanStore.Snapshot snapshot=store.snapshot("",0);
   assertEquals(25,snapshot.changes.size());
   assertEquals(1,snapshot.state.capped);
   assertTrue(snapshot.state.message.contains("25-page limit"));
  } finally {
   app.stopService(service);
   GemScanService.webViewFactory=WebView::new;
  }
 }

 private void await(String event,BooleanSupplier condition){
  await(event,condition,30000);
 }
 private void await(String event,BooleanSupplier condition,long timeout){
  long end=SystemClock.elapsedRealtime()+timeout;
  while(!condition.getAsBoolean() && SystemClock.elapsedRealtime()<end){
   ScanStore.State progress=store.state();
   if("paused".equals(progress.status))fail(event+" interrupted: "+progress.message);
   SystemClock.sleep(100);
  }
  ScanStore.State progress=store.state();
  assertTrue(event+" ["+progress.status+", page "+progress.page+", "+progress.message+"]",condition.getAsBoolean());
 }
}
