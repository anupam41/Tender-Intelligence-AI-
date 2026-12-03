package com.tenderintelligence.ai;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import java.text.*;
import java.util.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** User-driven browser for public GeM bid listings. Does not scrape or bypass access controls. */
public class GemBrowserActivity extends Activity {
 private WebView browser;
 private ListView dashboard;
 private final BidAdapter bidAdapter=new BidAdapter();
 private final LinkedHashMap<String,JSONObject> matchesById=new LinkedHashMap<>();
 private final HashMap<String,Date> deadlines=new HashMap<>();
 private final Map<String,Long> stableIds=new HashMap<>();
 private long nextRowId;
 private boolean renderPending;
 private final Runnable refreshAtDeadline=this::renderDashboard;
 private LinearLayout dashboardList;
 private boolean showingDashboard=false;
 private int tenderSortMode=0; // 0 relevance, 1 closing soon, 2 highest AI score
 private final android.os.Handler autoHandler=new android.os.Handler(android.os.Looper.getMainLooper());
 private boolean batchRunning, screenVisible, readingScan, scanDirty;
 private String scanSession="";
 private long scanRevision;
 private String[] batchTerms=EquipmentKeywords.queries();
 private final Runnable scanObserver=this::refreshScan;
 private Button batchButton;
 private ProgressBar scanProgress;
 private ScanRing scanRing;
 private TextView bidTotalValue,matchTotalValue;
 private LinearLayout heroContent;
 private boolean darkMode(){return (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;}
 private int themeColor(int light,int dark){return darkMode()?dark:light;}
 // Android 12+ wallpaper-derived Material You palette, with safe fallback.
 private int systemTone(String tone,int fallback){
  if(android.os.Build.VERSION.SDK_INT<31)return fallback;
  int id=getResources().getIdentifier("system_"+tone,"color","android");
  if(id==0)return fallback;
  try{return getColor(id);}catch(Exception ignored){return fallback;}
 }
 private int dynamicPrimary(){return systemTone(darkMode()?"accent1_200":"accent1_600",themeColor(0xff007f73,0xff70e0d0));}
 private int dynamicOnPrimary(){return systemTone(darkMode()?"accent1_900":"accent1_0",darkMode()?0xff18242b:Color.WHITE);}
 private int dynamicSurface(){return darkMode()?0xff0b0b0d:0xfff1f1f3;}
 private int dynamicCard(){return darkMode()?0xff202022:0xffffffff;}
 private int dynamicTonal(){return systemTone(darkMode()?"accent1_800":"accent1_100",themeColor(0xffe9e1f5,0xff42384e));}
 private int dynamicText(){return systemTone(darkMode()?"neutral1_50":"neutral1_900",themeColor(0xff1c1b1f,0xffe6e1e5));}
 private int dynamicMuted(){return systemTone(darkMode()?"neutral2_300":"neutral2_600",themeColor(0xff66636b,0xffc7c3cc));}
 private TextView scanProgressLabel;
 private Button managementHeaderButton;
 private boolean scanMode=true;
 private EditText term;
 private TextView state;
 private final LinkedHashMap<String,JSONObject> collected=new LinkedHashMap<>();
 private TextView collectedCount;
 private static final String OMNI_URL="http://127.0.0.1:20128/v1/chat/completions";
 private JSONObject pendingPdfBid;
 private final LinkedHashMap<String,JSONObject> aiReviews=new LinkedHashMap<>();
 private static final int PICK_TENDER_PDF=4207, SAVE_SHORTLIST_DOCX=4208;
 private final LinkedHashMap<String,JSONObject> shortlisted=new LinkedHashMap<>();
 private JSONObject pendingWordBid;
 private static final String GEM="https://bidplus.gem.gov.in/all-bids";
 private boolean safe(Uri uri){
  return uri!=null&&"https".equalsIgnoreCase(uri.getScheme())&&"bidplus.gem.gov.in".equalsIgnoreCase(uri.getHost());
 }
 @Override public void onCreate(Bundle bundle){
  super.onCreate(bundle);
  if(bundle!=null){
   sessionReportId=bundle.getString("report_session_id");selectedHistoryReportId=bundle.getString("pending_history");
   try{
    if(bundle.containsKey("pending_pdf"))pendingPdfBid=new JSONObject(bundle.getString("pending_pdf"));
    if(bundle.containsKey("pending_word"))pendingWordBid=new JSONObject(bundle.getString("pending_word"));
   }catch(JSONException e){android.util.Log.w("TenderRadar","Could not restore document selection",e);}
  }
  if(sessionReportId==null)sessionReportId=newSessionReportId();
  getWindow().setStatusBarColor(themeColor(0xfff4faf7,0xff0a121a));getWindow().setNavigationBarColor(themeColor(0xfff4faf7,0xff0a121a));getWindow().getDecorView().setSystemUiVisibility(darkMode()?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
  LinearLayout page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setBackgroundColor(dynamicSurface());setContentView(page);page.setOnApplyWindowInsetsListener((v,insets)->{int top=android.os.Build.VERSION.SDK_INT>=30?insets.getInsets(android.view.WindowInsets.Type.statusBars()).top:insets.getSystemWindowInsetTop();v.setPadding(0,top,0,0);return insets;});
  LinearLayout header=new LinearLayout(this);header.setOrientation(LinearLayout.HORIZONTAL);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(20),dp(16),dp(20),dp(14));header.setBackground(flatShape(dynamicCard(),24));LinearLayout.LayoutParams headerLp=new LinearLayout.LayoutParams(-1,-2);headerLp.setMargins(dp(12),dp(8),dp(12),0);page.addView(header,headerLp);
  LinearLayout brand=new LinearLayout(this);brand.setOrientation(LinearLayout.VERTICAL);header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
  TextView heading=new TextView(this);heading.setText("Tender Radar");heading.setTextSize(27);heading.setTypeface(null,Typeface.BOLD);heading.setTextColor(dynamicText());brand.addView(heading);
  TextView note=new TextView(this);note.setText("Your industrial tender workspace");note.setTextSize(13);note.setTextColor(dynamicMuted());brand.addView(note);
  managementHeaderButton=button("▣ "+shortlisted.size());managementHeaderButton.setContentDescription("Tender management, "+shortlisted.size()+" saved");managementHeaderButton.setTextSize(14);managementHeaderButton.setTextColor(dynamicPrimary());managementHeaderButton.setBackground(flatShape(dynamicTonal(),14));LinearLayout.LayoutParams manageHeaderLp=new LinearLayout.LayoutParams(dp(72),dp(48));manageHeaderLp.setMargins(dp(8),0,0,0);header.addView(managementHeaderButton,manageHeaderLp);managementHeaderButton.setOnClickListener(v->showShortlist());
  Button aiSettingsButton=button("⚙");aiSettingsButton.setContentDescription("AI settings");aiSettingsButton.setTextSize(23);aiSettingsButton.setTextColor(dynamicPrimary());aiSettingsButton.setBackground(flatShape(dynamicTonal(),14));LinearLayout.LayoutParams settingsLp=new LinearLayout.LayoutParams(dp(52),dp(52));settingsLp.setMargins(dp(10),0,0,0);header.addView(aiSettingsButton,settingsLp);aiSettingsButton.setOnClickListener(v->showAiSettings());
  View headerSpace=new View(this);page.addView(headerSpace,new LinearLayout.LayoutParams(1,dp(8)));
  LinearLayout controls=new LinearLayout(this);controls.setOrientation(LinearLayout.HORIZONTAL);controls.setVisibility(View.GONE);page.addView(controls);
  Button back=button("Back");controls.addView(back,new LinearLayout.LayoutParams(0,40,1));back.setOnClickListener(v->{if(browser.canGoBack())browser.goBack();else finish();});
  Button home=button("GeM home");controls.addView(home,new LinearLayout.LayoutParams(0,40,1));home.setOnClickListener(v->browser.loadUrl(GEM));
  Button reload=button("Reload");controls.addView(reload,new LinearLayout.LayoutParams(0,52,1));reload.setOnClickListener(v->browser.reload());
  Spinner picker=new Spinner(this);
  String[] options={"Choose equipment keyword","Heat exchanger","Condenser","Sample cooler","Oil cooler","SWAS cooler","Air cooler","Water cooler","Tube bundle","U tube bundle","Cooling coil","Chiller","Radiator","Dryer","Heater","Economizer","Ejector","Evaporator","Tank","Pressure vessel","Vent condenser","Surface condenser","Gland steam condenser","Turbine oil cooler","Generator air cooler","Stator water cooler","Seal oil cooler","BFP lub oil cooler","Air fin fan cooler","Inter cooler","After cooler","Vacuum pump water cooler","LP heater","HP heater","Air preheater","Fin tube","Plate heat exchanger","Retubing","Hydrojet cleaning","Reboiler","Air receiver","Storage tank","Expansion bellows","FRP cooling tower","Vaporizer","Blender","Reactor"};
  java.util.LinkedHashSet<String> choices = new java.util.LinkedHashSet<>(Arrays.asList(options));
  choices.addAll(Arrays.asList(batchTerms));
  final String[] pickerOptions=choices.toArray(new String[0]);
  ArrayAdapter<String> pickerAdapter=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,pickerOptions){
   @Override public View getView(int position,View convertView,android.view.ViewGroup parent){View v=super.getView(position,convertView,parent);if(v instanceof TextView)((TextView)v).setTextColor(Color.WHITE);return v;}
   @Override public View getDropDownView(int position,View convertView,android.view.ViewGroup parent){View v=super.getDropDownView(position,convertView,parent);if(v instanceof TextView){((TextView)v).setTextColor(Color.BLACK);v.setBackgroundColor(Color.WHITE);}return v;}
  };pickerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);picker.setAdapter(pickerAdapter);picker.setVisibility(View.GONE);page.addView(picker);
  picker.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> parent){}public void onItemSelected(AdapterView<?> parent,View view,int position,long id){if(position>0)term.setText(pickerOptions[position]);}});
  LinearLayout findRow=new LinearLayout(this);findRow.setOrientation(LinearLayout.HORIZONTAL);findRow.setVisibility(View.GONE);page.addView(findRow);
  term=new EditText(this);term.setSingleLine(true);term.setTextColor(themeColor(0xff1b2d31,0xffeff9f8));term.setHintTextColor(themeColor(0xff65787d,0xff9bb2b6));term.setHint("Or type equipment keyword");term.setTextSize(14);findRow.addView(term,new LinearLayout.LayoutParams(0,44,1));
  Button find=button("Search");findRow.addView(find);find.setOnClickListener(v->{
   String q=term.getText().toString().trim();
   state.setText("Submitting GeM bid search…");
   ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(term.getWindowToken(),0);
   term.clearFocus();
   String js="(function(){try{"+
    "var inputs=Array.from(document.querySelectorAll('input')).filter(e=>{var r=e.getBoundingClientRect();return r.width>100&&r.height>0&&!e.disabled});"+
    "var el=inputs.find(e=>/searchBid|search_bid|bid_search/i.test((e.id||'')+' '+(e.name||'')))||inputs.find(e=>/heat exchanger|head exchanger|oil cooler/i.test(e.value||''))||inputs.find(e=>{var p=e.parentElement;return p&&/contains/i.test((p.parentElement&&p.parentElement.innerText||'').slice(0,90))})||inputs.filter(e=>/text|search/i.test(e.type||'text')).slice(-1)[0];"+
    "if(!el)return 'NO_BID_INPUT';"+
    "var keyword="+org.json.JSONObject.quote(q)+";if(!keyword.trim())keyword=(el.value||'').trim();if(!keyword)return 'NO_KEYWORD';"+
    "var setter=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set;setter.call(el,keyword);"+
    "el.dispatchEvent(new Event('input',{bubbles:true}));el.dispatchEvent(new Event('change',{bubbles:true}));"+
    "var r=el.getBoundingClientRect();"+
    "var bidSection=Array.from(document.querySelectorAll('h1,h2,h3,h4,div,span')).find(e=>e.children.length===0&&/^(Bid Listing)$/i.test((e.textContent||'').trim()));"+
    "var candidates=Array.from(document.querySelectorAll('button,input[type=submit],a,[role=button]')).filter(e=>{var b=e.getBoundingClientRect();return b.width>18&&b.height>18&&b.left>=r.right-12&&b.left<r.right+145&&Math.abs(b.top-r.top)<38&&!e.disabled});"+
    "candidates.sort((a,b)=>Math.abs(a.getBoundingClientRect().left-r.right)-Math.abs(b.getBoundingClientRect().left-r.right));"+
    "var btn=candidates[0];if(!btn)return 'BID_INPUT_SET_BUT_BUTTON_NOT_FOUND';"+
    "el.blur();btn.click();return 'SEARCH_CLICKED';"+
    "}catch(e){return 'ERROR:'+e.message}})()";
   browser.evaluateJavascript(js,result->{
    if(result.contains("SEARCH_CLICKED"))state.setText("GeM search submitted. Check results below.");
    else if(result.contains("NO_KEYWORD"))state.setText("Type a keyword in GeM Bid Listing or choose one above.");
    else if(result.contains("NO_BID_INPUT"))state.setText("GeM bid search field not found. Use the search box inside the webpage.");
    else state.setText("Keyword entered, but GeM's search button was not detected. Tap the blue magnifying glass beside GeM's bid search field.");
   });
  });
  scanRing=new ScanRing();LinearLayout.LayoutParams ringLp=new LinearLayout.LayoutParams(dp(208),dp(208));ringLp.gravity=Gravity.CENTER_HORIZONTAL;ringLp.setMargins(0,dp(2),0,dp(12));page.addView(scanRing,ringLp);
  LinearLayout statsStrip=new LinearLayout(this);statsStrip.setOrientation(LinearLayout.HORIZONTAL);statsStrip.setPadding(dp(20),0,dp(20),dp(12));page.addView(statsStrip);bidTotalValue=addGlassStat(statsStrip,"Bids");matchTotalValue=addGlassStat(statsStrip,"Matches");
  batchButton=button("Find tenders");batchButton.setTextSize(17);batchButton.setTypeface(null,Typeface.BOLD);batchButton.setTextColor(dynamicOnPrimary());batchButton.setBackground(rounded(dynamicPrimary(),16,dynamicPrimary()));batchButton.setElevation(0);LinearLayout.LayoutParams heroLp=new LinearLayout.LayoutParams(-1,dp(60));heroLp.setMargins(dp(20),0,dp(20),dp(12));page.addView(batchButton,heroLp);
  batchButton.setOnClickListener(v->{
   Intent command=new Intent(this,GemScanService.class);
   if(batchRunning){startService(command.setAction(GemScanService.STOP));}
   else {
    startForegroundService(command.setAction(GemScanService.START));
    if(android.os.Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED && !getPreferences(0).getBoolean("notification_prompted",false)){
     getPreferences(0).edit().putBoolean("notification_prompted",true).apply();
     requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},4206);
    }
   }
  });
  scanProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);scanProgress.setMax(batchTerms.length);scanProgress.setProgress(0);scanProgress.setIndeterminate(false);scanProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(dynamicPrimary()));scanProgress.setVisibility(View.GONE);LinearLayout.LayoutParams progressLp=new LinearLayout.LayoutParams(-1,dp(5));progressLp.setMargins(dp(24),0,dp(24),0);page.addView(scanProgress,progressLp);
  scanProgressLabel=new TextView(this);scanProgressLabel.setTextColor(dynamicMuted());scanProgressLabel.setPadding(dp(24),dp(10),dp(24),dp(5));scanProgressLabel.setTextSize(13);scanProgressLabel.setText("Ready to scan • Results will appear below");page.addView(scanProgressLabel);
  collectedCount=new TextView(this);collectedCount.setTextColor(dynamicPrimary());collectedCount.setPadding(dp(24),dp(4),dp(24),dp(4));collectedCount.setTextSize(13);page.addView(collectedCount);
  restoreAiReviews();restoreShortlist();if(bundle==null)migratePreviousReports();getPreferences(0).edit().remove("openrouter_key_iv").remove("openrouter_key_cipher").remove("gemini_iv").remove("gemini_encrypted").remove("groq_iv").remove("groq_encrypted").remove("remember_openrouter_key").remove("remember_provider_keys").apply();updateCollectedCount();
  Button next=button("Next");findRow.addView(next);next.setOnClickListener(v->{
   state.setText("Looking for GeM next results page…");
   String js="(function(){"+
    "var links=Array.from(document.querySelectorAll('a,button'));"+
    "var visible=e=>{var r=e.getBoundingClientRect();return r.width>0&&r.height>0&&!e.disabled&&e.getAttribute('aria-disabled')!=='true'&&!e.classList.contains('disabled')};"+
    "var el=links.find(e=>visible(e)&&(/^(next|next page|›|»|>)$/i.test((e.innerText||'').trim())||/next/i.test(e.getAttribute('aria-label')||'')||/next/i.test(e.getAttribute('rel')||'')));"+
    "if(!el)return 'NEXT_NOT_FOUND';el.click();return 'NEXT_CLICKED';"+
    "})()";
   browser.evaluateJavascript(js,result->{
    if(result.contains("NEXT_CLICKED"))state.setText("Next page requested. Waiting for GeM…");
    else state.setText("Next-page control not found. Use GeM pagination inside the webpage.");
   });
  });
  state=new TextView(this);state.setTextColor(Color.rgb(102,119,121));state.setText("Opening GeM…");state.setPadding(dp(24),dp(4),dp(24),dp(10));state.setTextSize(12);page.addView(state);
  FrameLayout contentLayer=new FrameLayout(this);page.addView(contentLayer,new LinearLayout.LayoutParams(-1,0,1));
  browser=new WebView(this);contentLayer.addView(browser,new FrameLayout.LayoutParams(-1,-1));
  dashboard=new ListView(this);dashboard.setDivider(null);dashboard.setItemsCanFocus(true);dashboard.setPadding(dp(20),0,dp(20),dp(8));dashboard.setVisibility(View.VISIBLE);showingDashboard=true;dashboard.setBackgroundColor(dynamicSurface());contentLayer.addView(dashboard,new FrameLayout.LayoutParams(-1,-1));
  dashboardList=new LinearLayout(this);dashboardList.setOrientation(LinearLayout.VERTICAL);dashboardList.setPadding(0,dp(8),0,dp(8));dashboardList.setBackgroundColor(dynamicSurface());dashboard.addHeaderView(dashboardList,null,false);dashboard.setAdapter(bidAdapter);
  heroContent=new LinearLayout(this);heroContent.setOrientation(LinearLayout.VERTICAL);dashboardList.addView(heroContent);
  // Keep title, subtitle and compact settings gear together in the top header.
  // Previously these were detached and stacked as three giant dashboard rows.
  // Single cohesive scanning card matching the approved dashboard concept.
  LinearLayout scanCard=new LinearLayout(this);scanCard.setOrientation(LinearLayout.VERTICAL);scanCard.setPadding(dp(16),dp(14),dp(16),dp(14));
  scanCard.setBackground(glass(dynamicCard(),16));
  LinearLayout.LayoutParams scanCardLp=new LinearLayout.LayoutParams(-1,-2);scanCardLp.setMargins(0,dp(4),0,dp(12));heroContent.addView(scanCard,scanCardLp);
  LinearLayout scanOverview=new LinearLayout(this);scanOverview.setOrientation(LinearLayout.HORIZONTAL);scanOverview.setGravity(Gravity.CENTER_VERTICAL);scanCard.addView(scanOverview);
  ((android.view.ViewGroup)scanRing.getParent()).removeView(scanRing);
  LinearLayout.LayoutParams ringParams=new LinearLayout.LayoutParams(dp(104),dp(104));ringParams.setMargins(0,0,dp(14),0);scanOverview.addView(scanRing,ringParams);
  LinearLayout scanSummary=new LinearLayout(this);scanSummary.setOrientation(LinearLayout.VERTICAL);scanSummary.setGravity(Gravity.CENTER_VERTICAL);
  scanOverview.addView(scanSummary,new LinearLayout.LayoutParams(0,-2,1));
  TextView scanHeading=dashText("Scanning tenders",18,dynamicText());scanHeading.setTypeface(null,Typeface.BOLD);scanSummary.addView(scanHeading);
  for(View item:new View[]{scanProgressLabel,collectedCount}){
   ((android.view.ViewGroup)item.getParent()).removeView(item);scanSummary.addView(item);
   item.setPadding(0,dp(3),0,0);
  }
  scanProgressLabel.setTextSize(12);collectedCount.setTextSize(12);
  ((android.view.ViewGroup)batchButton.getParent()).removeView(batchButton);
  LinearLayout.LayoutParams scanLp=new LinearLayout.LayoutParams(-1,dp(50));scanLp.setMargins(0,dp(12),0,0);scanCard.addView(batchButton,scanLp);
  ((android.view.ViewGroup)scanProgress.getParent()).removeView(scanProgress);scanCard.addView(scanProgress,new LinearLayout.LayoutParams(-1,dp(4)));
  ((android.view.ViewGroup)state.getParent()).removeView(state);state.setTextSize(12);state.setTextColor(dynamicMuted());state.setPadding(dp(3),dp(8),dp(3),0);state.setMinLines(2);state.setMaxLines(2);state.setEllipsize(android.text.TextUtils.TruncateAt.END);scanCard.addView(state);
  // Hidden counters still receive scan updates, while the summary displays live totals.
  statsStrip.setVisibility(View.GONE);
  heading.setPadding(0,0,0,dp(2));note.setPadding(0,0,0,0);
  heading.setTextColor(dynamicText());note.setTextColor(dynamicMuted());
  header.setBackground(glass(dynamicCard(),16));
  aiSettingsButton.setText("⚙");aiSettingsButton.setContentDescription("AI settings");
  aiSettingsButton.setTextColor(dynamicText());aiSettingsButton.setBackground(glass(dynamicSurface(),16));
  LinearLayout.LayoutParams compactSettings=new LinearLayout.LayoutParams(dp(44),dp(44));compactSettings.setMargins(dp(8),0,0,0);aiSettingsButton.setLayoutParams(compactSettings);
  // Align the header with the dashboard cards and use a real vector bookmark.
  headerLp.setMargins(dp(20),dp(8),dp(20),0);header.setLayoutParams(headerLp);
  header.setPadding(dp(16),dp(16),dp(16),dp(14));
  heading.setTextSize(24);heading.setMaxLines(1);heading.setEllipsize(android.text.TextUtils.TruncateAt.END);
  heading.setAutoSizeTextTypeUniformWithConfiguration(18,24,1,android.util.TypedValue.COMPLEX_UNIT_SP);
  note.setMaxLines(2);note.setEllipsize(android.text.TextUtils.TruncateAt.END);
  android.graphics.drawable.Drawable savedIcon=getDrawable(R.drawable.ic_saved_tenders).mutate();
  savedIcon.setTint(dynamicPrimary());savedIcon.setBounds(0,0,dp(20),dp(20));
  managementHeaderButton.setCompoundDrawablesRelative(savedIcon,null,null,null);managementHeaderButton.setCompoundDrawablePadding(dp(6));
  managementHeaderButton.setText(String.valueOf(shortlisted.size()));managementHeaderButton.setMinWidth(dp(64));managementHeaderButton.setMinimumWidth(dp(64));managementHeaderButton.setSingleLine(true);managementHeaderButton.setMaxWidth(dp(96));managementHeaderButton.setEllipsize(android.text.TextUtils.TruncateAt.END);
  managementHeaderButton.setPadding(dp(10),0,dp(10),0);
  LinearLayout.LayoutParams savedLp=new LinearLayout.LayoutParams(-2,dp(48));savedLp.setMargins(dp(8),0,0,0);managementHeaderButton.setLayoutParams(savedLp);
  compactSettings.width=dp(48);compactSettings.height=dp(48);aiSettingsButton.setLayoutParams(compactSettings);
  scanProgressLabel.setMinLines(2);scanProgressLabel.setMaxLines(2);scanProgressLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);
  collectedCount.setMinLines(2);collectedCount.setMaxLines(2);collectedCount.setEllipsize(android.text.TextUtils.TruncateAt.END);
  WebSettings settings=browser.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setSupportZoom(true);settings.setBuiltInZoomControls(true);settings.setDisplayZoomControls(false);
  browser.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){
    Uri url=request.getUrl();if(safe(url))return false;
    if("https".equalsIgnoreCase(url.getScheme())){startActivity(new Intent(Intent.ACTION_VIEW,url));return true;}
    return true;
   }
   @Override public void onPageFinished(WebView view,String url){if(!batchRunning)state.setText("GeM loaded. Tap Find tenders to scan.");}
   @Override public void onReceivedError(WebView view,WebResourceRequest req,WebResourceError error){if(req.isForMainFrame())state.setText("Unable to load GeM in WebView. Try opening in your browser.");}
  });
  browser.setDownloadListener((url,userAgent,disposition,mime,length)->{Uri uri=Uri.parse(url);if(safe(uri))startActivity(new Intent(Intent.ACTION_VIEW,uri));else state.setText("Download blocked: external URL");});
  renderDashboard();scheduleAutoReview();
 }
 private void updateCollectedCount(){
  int count=0;Date now=new Date();
  for(String id:matchesById.keySet()){
   Date due=deadlines.get(id);
   if(!shortlisted.containsKey(id)&&due!=null&&due.after(now))count++;
  }
  if(bidTotalValue!=null)bidTotalValue.setText(String.valueOf(collected.size()));
  if(matchTotalValue!=null)matchTotalValue.setText(String.valueOf(count));
  if(collectedCount!=null)collectedCount.setText(count+" open matching tenders • "+collected.size()+" bids collected");
 }
 private void refreshScan(){
  if(!screenVisible)return;
  if(readingScan){scanDirty=true;return;}
  readingScan=true;scanDirty=false;
  String session=scanSession;long revision=scanRevision;
  ScanStore.READS.execute(()->{
   try{
    ScanStore.Snapshot snap=ScanStore.get(this).snapshot(session,revision);
    runOnUiThread(()->{
     readingScan=false;if(!screenVisible||isDestroyed())return;
     ScanStore.State progress=snap.state;
     boolean fresh=!progress.session.equals(scanSession);
     if(fresh){collected.clear();matchesById.clear();deadlines.clear();stableIds.clear();failedAutoReviews.clear();apiFailedReviews.clear();}
     boolean shortlistChanged=false;
     for(JSONObject bid:snap.changes){
      String id=bid.optString("bidId");collected.put(id,bid);
      if(relevantTitle(bid.optString("title"))){
       matchesById.put(id,bid);deadlines.put(id,parsedDeadline(bid.optString("deadlineText")));
       if(!stableIds.containsKey(id))stableIds.put(id,++nextRowId);
      }else{matchesById.remove(id);deadlines.remove(id);}
      JSONObject saved=shortlisted.get(id);
      try{if(saved!=null)shortlistChanged|=BidFields.merge(saved,bid);}catch(JSONException e){android.util.Log.w("TenderRadar","Could not update saved bid",e);}
     }
     if(shortlistChanged)persistShortlist();
     scanSession=progress.session;scanRevision=snap.revision;
     batchRunning="running".equals(progress.status) && GemScanService.inProcess;
     boolean resume=(!batchRunning && "running".equals(progress.status)) || "paused".equals(progress.status)||"stopped".equals(progress.status);
     int index=Arrays.asList(batchTerms).indexOf(progress.term);
     int count="complete".equals(progress.status)?batchTerms.length:Math.max(0,index);
     scanProgress.setProgress(count);scanRing.setValue(count);
     scanProgressLabel.setText(progress.message);batchButton.setText(batchRunning?"Stop scanning":resume?"Resume scanning":"Find tenders");
     state.setText(progress.message);
     if(fresh || !snap.changes.isEmpty()){updateCollectedCount();renderDashboard();scheduleAutoReview();}
     if(scanDirty)refreshScan();
    });
   }catch(Exception e){runOnUiThread(()->{readingScan=false;if(screenVisible)state.setText("Could not restore scan progress. "+e.getMessage());});}
  });
 }
 @Override protected void onStart(){
  super.onStart();screenVisible=true;
  ScanStore.observers.add(scanObserver);refreshScan();renderDashboard();scheduleAutoReview();
 }
 @Override protected void onStop(){screenVisible=false;ScanStore.observers.remove(scanObserver);super.onStop();}
 @Override protected void onDestroy(){autoHandler.removeCallbacksAndMessages(null);if(browser!=null){if(browser.getParent() instanceof ViewGroup)((ViewGroup)browser.getParent()).removeView(browser);browser.destroy();browser=null;}super.onDestroy();}
 private Date parsedDeadline(String value){
  return BidFields.closing(value);
 }
 private boolean relevantTitle(String value){return EquipmentKeywords.matches(value);}

 private String workCategory(String title){
  String t=title.toLowerCase(Locale.ROOT);
  if(t.matches(".*(retub|re-tub|refurbish|overhaul|hydrojet|cleaning of heat exchanger|repair of heat exchanger|maintenance of heat exchanger).*"))return "Refurbishment / service";
  if(t.matches(".*(tube bundle|u tube bundle|u-tube bundle|tubesheet|tube sheet).*"))return "Tube bundle / components";
  if(t.matches(".*(heat exchanger|condenser|industrial cooler|oil cooler|sample cooler|sampling cooler|swas cooler|pressure vessel|reboiler|economi[sz]er|evaporator|air preheater|air pre heater|lp heater|hp heater|fin tube|finned tube|stator water cooler|generator air cooler|seal oil cooler|intercooler|inter cooler|aftercooler|after cooler|air fin fan|vaporizer|expansion bellow|frp cooling tower|air receiver|storage tank|process tank|industrial blender|industrial reactor|flue gas cooler|heat recovery).*"))return "Equipment manufacturing";
  return "Other equipment / manual review";
 }
 private final android.util.LruCache<String,Integer> titleScores=new android.util.LruCache<>(2048);
 private int qualificationScore(JSONObject bid){
  String title=bid.optString("title").toLowerCase(Locale.ROOT);
  Integer base=titleScores.get(title);
  if(base==null){
   String category=workCategory(title);
   base=category.equals("Refurbishment / service")?75:category.equals("Tube bundle / components")?70:category.equals("Equipment manufacturing")?65:35;
   if(title.matches(".*(supply of spare|spare part|consumable|gasket only|seal only|repair kit).*"))base-=25;
   titleScores.put(title,base);
  }
  int points=base;
  JSONObject ai=aiReviews.get(bid.optString("bidId"));
  if(ai!=null){
   String verdict=ai.optString("verdict");
   if("Not relevant".equals(verdict))points=5;
   else if("Relevant".equals(verdict))points=Math.min(90,points+10);
  }
  return Math.max(0,points);
 }
 private String qualificationLabel(JSONObject bid){
  int score=qualificationScore(bid);
  return score>=70?"High-priority review":score>=50?"Review scope":"Low-priority review";
 }
 private void toggleDashboard(){
  showingDashboard=!showingDashboard;
  dashboard.setVisibility(showingDashboard?View.VISIBLE:View.GONE);
  browser.setVisibility(View.VISIBLE);
  if(showingDashboard){renderDashboard();scheduleAutoReview();}
  state.setText(showingDashboard?"Dashboard: open tenders with title matches. Technical eligibility requires document review.":"GeM browser ready.");
 }
 private TextView dashText(String value,int size,int color){
  TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setPadding(dp(10),dp(8),dp(10),dp(8));return t;
 }

 private final java.util.HashSet<String> analyzingBids=new java.util.HashSet<>();
 private final java.util.HashSet<String> failedAutoReviews=new java.util.HashSet<>();
 private final java.util.HashSet<String> apiFailedReviews=new java.util.HashSet<>();
 private boolean aiConnectionPaused=false;
 private boolean autoReviewActive=false;
 private String currentReviewId="";
 private final Runnable autoReviewTask=()->{
  if(!screenVisible||autoReviewActive||aiConnectionPaused||!showingDashboard)return;
  for(JSONObject bid:matchesById.values()){
   String id=bid.optString("bidId");
   if(shortlisted.containsKey(id)||aiReviews.containsKey(id)||analyzingBids.contains(id)||failedAutoReviews.contains(id)||apiFailedReviews.contains(id))continue;
   Date due=deadlines.get(id);
   if(due==null||!due.after(new Date()))continue;
   autoReviewActive=true;currentReviewId=id;analyzeInline(bid);return;
  }
 };
 private void scheduleAutoReview(){autoHandler.removeCallbacks(autoReviewTask);autoHandler.postDelayed(autoReviewTask,900);}
 private void finishAutoReview(){autoReviewActive=false;currentReviewId="";scheduleAutoReview();}
 private static final String REVIEW_INSTRUCTIONS="You review Indian industrial fabrication tenders for ADITYA UDYOG HEATXCHANGER PVT. LTD. Its user-supplied catalogue describes manufacturing, refurbishment and services for shell-and-tube, fin-tube and plate heat exchangers, condensers, turbine/generator/stator/oil/air coolers, LP/HP heaters, air preheaters, U-tube and copper/brass tube bundles, radiators, vaporizers, pressure vessels, storage tanks, reactors, blenders, expansion bellows, FRP cooling towers, and customized retubing, hydrojet cleaning and rubber/FRP lining. The facility catalogue lists plate rolling, tube flaring, MIG/TIG/ARC welding, machining, hydraulic press, NDT and third-party inspection arrangements. Treat these as claimed general capabilities, NOT proof of qualification for a specific tender. Prioritize manufacturing, refurbishment, retubing, tube bundles, heat transfer equipment and plant service work; reject unrelated household appliances, generic spare parts and standalone material supply unless document evidence establishes fabrication scope. Return these clearly labeled concise sections in order: Verdict (Relevant/Unclear/Not relevant); Buyer; Equipment; Quantity; Closing date; Scope; Fabrication fit (Suitable/Possible/Unclear/Not suitable, with reason); Missing specifications (drawings, material grades, dimensions, design pressure, tests and inspection only where not provided); Risks; Recommendation (Quote candidate/Manual review/Reject). Distinguish supply of spare tubes from fabrication of a complete exchanger, tube bundle or retubing. Only use supplied document evidence; mark unknown fields Not provided. Never invent specifications or claim the tender is verified. Distinguish industrial equipment from household appliances.";
 private void analyzeInline(JSONObject bid){reviewDocument(bid,null);}
 private void reviewDocument(JSONObject bid,Uri imported){
  String id=bid.optString("bidId");
  if(!analyzingBids.add(id))return;
  String model=omniModel();String title=bid.optString("title"),closing=bid.optString("deadlineText");
  List<String> links=new ArrayList<>();JSONArray listed=bid.optJSONArray("documentLinks");
  if(listed!=null)for(int i=0;i<listed.length();i++){String url=listed.optString(i);if(safeGemDocument(Uri.parse(url))&&!links.contains(url))links.add(url);}
  String listing=bid.optString("url");renderDashboard();
  new Thread(()->{
   boolean contactingAI=false;
   try{
    PdfTenderReader.Result pdf;
    if(imported==null)pdf=readListingDocument(id,listing,links);
    else{
     pdf=PdfTenderReader.read(this,imported);
     DocumentIdentity.check(id,pdf.text,true);
     pdf.source="User-selected PDF";
    }
    if(pdf.text.length()<80)throw new IOException("Insufficient readable technical scope");
    String excerpt=pdf.text.substring(0,Math.min(18000,pdf.text.length()));
    String source=pdf.source+" • "+pdf.pages+" pages • first "+excerpt.length()+" characters";
    contactingAI=true;
    String response=requestProviderReview(model,REVIEW_INSTRUCTIONS,
      "Bid: "+id+"\nTitle: "+title+"\nListing deadline: "+closing+"\nEvidence: "+source+"\nDocument excerpt:\n"+excerpt);
    runOnUiThread(()->{
     if(isDestroyed())return;
     saveAiReview(bid,response,model,source,pdf.sha256,excerpt);
     failedAutoReviews.remove(id);apiFailedReviews.remove(id);
     state.setText("PDF review saved for "+id);
    });
   }catch(Exception e){
    final boolean providerFailed=contactingAI;
    runOnUiThread(()->{
     if(isDestroyed())return;
     if(providerFailed){apiFailedReviews.add(id);aiConnectionPaused=true;}
     else failedAutoReviews.add(id);
     state.setText(id+" • "+(e.getMessage()==null?"Review unavailable":e.getMessage()));
    });
   }finally{
    runOnUiThread(()->{
     if(isDestroyed())return;
     analyzingBids.remove(id);renderDashboard();
     if(id.equals(currentReviewId))finishAutoReview();else scheduleAutoReview();
    });
   }
  },"tender-pdf-review").start();
 }
 private void addMetric(LinearLayout row,String value,String label,int color){
  LinearLayout tile=new LinearLayout(this);tile.setOrientation(LinearLayout.VERTICAL);tile.setGravity(Gravity.CENTER);
  tile.setPadding(dp(14),dp(8),dp(14),dp(8));
  tile.setBackground(flatShape(dynamicCard(),24));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(78),1);
  boolean firstTile=row.getChildCount()==0;lp.setMargins(firstTile?0:dp(4),0,firstTile?dp(4):0,0);row.addView(tile,lp);
  View symbolView=new View(this){
   private final android.graphics.Paint ink=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
   @Override protected void onDraw(android.graphics.Canvas canvas){
    super.onDraw(canvas);
    float cx=getWidth()/2f,cy=getHeight()/2f,unit=dp(1);
    ink.setColor(dynamicPrimary());ink.setStyle(android.graphics.Paint.Style.STROKE);
    ink.setStrokeWidth(dp(2));ink.setStrokeCap(android.graphics.Paint.Cap.ROUND);
    ink.setStrokeJoin(android.graphics.Paint.Join.ROUND);
    if("Matches".equals(label)){
     canvas.drawCircle(cx-unit*2,cy-unit*2,unit*5.5f,ink);
     canvas.drawLine(cx+unit*2,cy+unit*2,cx+unit*8,cy+unit*8,ink);
    }else if("Reviewed".equals(label)){
     canvas.drawCircle(cx,cy,unit*8,ink);
     android.graphics.Path check=new android.graphics.Path();
     check.moveTo(cx-unit*4,cy);check.lineTo(cx-unit,cy+unit*3);check.lineTo(cx+unit*5,cy-unit*4);
     canvas.drawPath(check,ink);
    }else if("Analyzing".equals(label)){
     canvas.drawArc(cx-unit*8,cy-unit*8,cx+unit*8,cy+unit*8,-90,265,false,ink);
     ink.setStyle(android.graphics.Paint.Style.FILL);
     canvas.drawCircle(cx+unit*7.7f,cy-unit*.8f,unit*1.5f,ink);
    }else{
     canvas.drawCircle(cx,cy,unit*8,ink);
     canvas.drawLine(cx,cy,cx,cy-unit*4.5f,ink);
     canvas.drawLine(cx,cy,cx+unit*3.5f,cy+unit*2,ink);
    }
   }
  };
  symbolView.setContentDescription(label+" status icon");
  LinearLayout topLine=new LinearLayout(this);topLine.setOrientation(LinearLayout.HORIZONTAL);topLine.setGravity(Gravity.CENTER_VERTICAL);tile.addView(topLine,new LinearLayout.LayoutParams(-1,0,1));
  topLine.addView(symbolView,new LinearLayout.LayoutParams(dp(26),dp(26)));
  if("Analyzing".equals(label)&&!"0".equals(value)){
   android.view.animation.RotateAnimation spin=new android.view.animation.RotateAnimation(0,360,android.view.animation.Animation.RELATIVE_TO_SELF,.5f,android.view.animation.Animation.RELATIVE_TO_SELF,.5f);
   spin.setDuration(1300);spin.setRepeatCount(android.view.animation.Animation.INFINITE);
   spin.setInterpolator(new android.view.animation.LinearInterpolator());symbolView.startAnimation(spin);
  }
  topLine.addView(new View(this),new LinearLayout.LayoutParams(0,dp(1),1));
  TextView count=new TextView(this);count.setText(value);count.setTextSize(23);count.setTypeface(null,Typeface.BOLD);count.setTextColor(dynamicPrimary());count.setGravity(Gravity.RIGHT);topLine.addView(count,new LinearLayout.LayoutParams(-2,-2));
  TextView caption=new TextView(this);caption.setText(label);caption.setTextSize(12);caption.setTextColor(dynamicMuted());caption.setGravity(Gravity.LEFT);tile.addView(caption,new LinearLayout.LayoutParams(-1,-2));
 }
 private void restoreShortlist(){
  try{JSONArray a=new JSONArray(getPreferences(0).getString("shortlisted_tenders","[]"));for(int i=0;i<a.length();i++){JSONObject j=a.optJSONObject(i);if(j!=null&&!j.optString("bidId").isEmpty())shortlisted.put(j.optString("bidId"),j);}}catch(Exception ignored){}
 }
 private String sessionReportId;
 private String selectedHistoryReportId;
 private String newSessionReportId(){return new java.text.SimpleDateFormat("yyyyMMdd_HHmmss",java.util.Locale.US).format(new java.util.Date());}
 private java.io.File reportsFolder(){
  java.io.File base=getExternalFilesDir(android.os.Environment.DIRECTORY_DOCUMENTS);
  java.io.File folder=new java.io.File(base==null?getFilesDir():base,"TenderRadar");
  if(!folder.exists()&&!folder.mkdirs())android.util.Log.w("TenderRadar","Report folder unavailable");
  return folder;
 }
 private java.io.File historyFile(String session){return new java.io.File(reportsFolder(),"Tender_Radar_"+session+".docx");}
 private void openHistoryReport(String session){queueReport(session,true,null);}
 private void openReportFile(File file){
  try{
   android.net.Uri uri=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".fileprovider",file);
   Intent view=new Intent(Intent.ACTION_VIEW);
   view.setDataAndType(uri,"application/vnd.openxmlformats-officedocument.wordprocessingml.document");
   view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
   startActivity(Intent.createChooser(view,"Open Word report"));
  }catch(Exception e){android.widget.Toast.makeText(this,"Install a Word-compatible viewer or use Export",android.widget.Toast.LENGTH_LONG).show();}
 }
 private void migratePreviousReports(){
  JSONArray records=historyRecords();
  java.util.HashSet<String> ids=new java.util.HashSet<>();
  for(int i=0;i<records.length();i++){JSONObject rec=records.optJSONObject(i);if(rec!=null){JSONObject bid=rec.optJSONObject("bid");if(bid!=null)ids.add(bid.optString("bidId"));}}
  boolean changed=false;
  for(JSONObject bid:shortlisted.values()){
   String id=bid.optString("bidId");if(id.isEmpty()||ids.contains(id))continue;
   JSONObject rec=new JSONObject();
   try{rec.put("session","previous_saved");rec.put("savedAt",System.currentTimeMillis());rec.put("bid",new JSONObject(bid.toString()));records.put(rec);changed=true;}catch(Exception ignored){}
  }
  if(changed)getPreferences(0).edit().putString("shortlist_history_v1",records.toString()).apply();
  if(changed)queueReport("previous_saved",false,null);
 }
 private JSONArray historyRecords(){
  try{return new JSONArray(getPreferences(0).getString("shortlist_history_v1","[]"));}
  catch(Exception e){return new JSONArray();}
 }
 private void saveHistoryRecord(JSONObject bid){
  JSONArray records=historyRecords();
  JSONObject record=new JSONObject();
  try{
   record.put("session",sessionReportId);
   record.put("savedAt",System.currentTimeMillis());
   record.put("bid",new JSONObject(bid.toString()));
   int index=records.length();
   for(int i=0;i<records.length();i++){
    JSONObject existing=records.optJSONObject(i);
    if(existing==null||!sessionReportId.equals(existing.optString("session")))continue;
    JSONObject saved=existing.optJSONObject("bid");
    if(saved!=null&&bid.optString("bidId").equals(saved.optString("bidId"))){index=i;break;}
   }
   records.put(index,record);
   getPreferences(0).edit().putString("shortlist_history_v1",records.toString()).apply();
  }catch(Exception e){android.util.Log.e("TenderRadar","Could not store session history",e);}
  queueReport(sessionReportId,false,null);
 }
 private static final java.util.concurrent.ExecutorService REPORTS=java.util.concurrent.Executors.newSingleThreadExecutor();
 private void queueReport(String session,boolean open,Uri destination){
  android.content.SharedPreferences preferences=getPreferences(0);
  REPORTS.execute(()->{
   try{
    ArrayList<JSONObject> bids=new ArrayList<>();
    JSONArray data=new JSONArray(preferences.getString(session==null?"shortlisted_tenders":"shortlist_history_v1","[]"));
    for(int i=0;i<data.length();i++){
     JSONObject record=data.optJSONObject(i);if(record==null)continue;
     if(session==null)bids.add(record);
     else if(session.equals(record.optString("session"))&&record.optJSONObject("bid")!=null)bids.add(record.getJSONObject("bid"));
    }
    File file=session==null?new File(reportsFolder(),"Tender_Radar_Shortlisted.docx"):historyFile(session);
    if(bids.isEmpty()){
     if(file.exists()&&!file.delete())android.util.Log.w("TenderRadar","Could not clear empty report");
     return;
    }
    Map<String,JSONObject> reviews=new HashMap<>();
    JSONArray stored=new JSONArray(preferences.getString("gem_ai_reviews","[]"));
    for(int i=0;i<stored.length();i++){JSONObject review=stored.optJSONObject(i);if(review!=null)reviews.put(review.optString("bidId"),review);}
    for(JSONObject bid:bids){
     String id=bid.optString("bidId");String updated=preferences.getString("review:"+id,null);
     if(updated!=null)reviews.put(id,new JSONObject(updated));
    }
    TenderWordExport.writeAll(file,bids,reviews);
    if(destination!=null){
     try(OutputStream out=getContentResolver().openOutputStream(destination,"wt")){
      if(out==null)throw new IOException("Cannot open selected destination");java.nio.file.Files.copy(file.toPath(),out);
     }
    }
    if(open||destination!=null)runOnUiThread(()->{if(isDestroyed())return;if(open)openReportFile(file);else state.setText("Word report exported.");});
   }catch(Exception error){
    android.util.Log.e("TenderRadar","Word report failed",error);
    runOnUiThread(()->{if(!isDestroyed())state.setText("Word report failed: "+error.getMessage());});
   }
  });
 }
 private void exportHistoryReport(String session){
  selectedHistoryReportId=session;
  Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);
  intent.addCategory(Intent.CATEGORY_OPENABLE);
  intent.setType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
  intent.putExtra(Intent.EXTRA_TITLE,"Tender_Radar_"+session+".docx");
  try{startActivityForResult(intent,4210);}catch(Exception e){state.setText("Word export is unavailable.");}
 }
 private void showWordHistory(){
  JSONArray records=historyRecords();
  java.util.LinkedHashMap<String,Integer> groups=new java.util.LinkedHashMap<>();
  for(int i=0;i<records.length();i++){
   JSONObject rec=records.optJSONObject(i);if(rec==null)continue;
   String key=rec.optString("session");if(!key.isEmpty())groups.put(key,groups.containsKey(key)?groups.get(key)+1:1);
  }
  LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);list.setPadding(dp(14),dp(8),dp(14),dp(8));
  ScrollView scroll=new ScrollView(this);scroll.addView(list);
  android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this).setTitle("Word report history").setView(scroll).setPositiveButton("Close",null).create();
  if(groups.isEmpty())list.addView(dashText("No session reports yet. Shortlist a tender to create one.",14,uiText()));
  java.util.ArrayList<String> keys=new java.util.ArrayList<>(groups.keySet());java.util.Collections.reverse(keys);
  for(String key:keys){
   String display=key;
   try{java.util.Date date=new java.text.SimpleDateFormat("yyyyMMdd_HHmmss",java.util.Locale.US).parse(key);
    display=new java.text.SimpleDateFormat("dd MMM yyyy, h:mm a",java.util.Locale.getDefault()).format(date);
   }catch(Exception ignored){}
   list.addView(dashText(display+" • "+groups.get(key)+" tender(s)",14,uiText()));
   Button open=button("Open Word report");list.addView(open);
   open.setOnClickListener(v->openHistoryReport(key));
   Button export=button("Export copy");list.addView(export);
   export.setOnClickListener(v->exportHistoryReport(key));
  }
  dialog.show();styleDialog(dialog);
 }
 private void persistShortlist(){
  JSONArray a=new JSONArray();for(JSONObject j:shortlisted.values())a.put(j);
  getPreferences(0).edit().putString("shortlisted_tenders",a.toString()).apply();
  queueReport(null,false,null);
 }
 private void shortlistTender(JSONObject bid){
  String id=bid.optString("bidId");
  if(id.isEmpty()||shortlisted.containsKey(id))return;
  shortlisted.put(id,bid);
  persistShortlist();saveHistoryRecord(bid);
  renderDashboard();updateCollectedCount();scheduleAutoReview();
  android.widget.Toast.makeText(this,"Saved to Tender management",android.widget.Toast.LENGTH_SHORT).show();
 }
 private void openSavedShortlistWord(){queueReport(null,true,null);}
 private void exportAllShortlistedWord(){
  if(shortlisted.isEmpty())return;
  Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);
  intent.addCategory(Intent.CATEGORY_OPENABLE);
  intent.setType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
  intent.putExtra(Intent.EXTRA_TITLE,"Tender_Radar_Shortlisted.docx");
  try{startActivityForResult(intent,4209);}catch(Exception e){state.setText("No Word document provider available.");}
 }
 private void exportShortlistedWord(JSONObject bid){
  pendingWordBid=bid;
  Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);
  intent.addCategory(Intent.CATEGORY_OPENABLE);
  intent.setType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
  intent.putExtra(Intent.EXTRA_TITLE,"GeM_"+bid.optString("bidId").replace("/","_")+"_shortlist.docx");
  try{startActivityForResult(intent,SAVE_SHORTLIST_DOCX);}catch(Exception e){state.setText("No document provider available for Word export.");}
 }
 private static final String[] TENDER_STAGES={"Shortlisted","Pending","Quoted","Won","Lost"};
 private String tenderStage(JSONObject bid){
  String value=bid.optString("trackingStage","Shortlisted");
  for(String stage:TENDER_STAGES)if(stage.equals(value))return value;
  return "Shortlisted";
 }
 private void chooseTenderStage(JSONObject bid,android.app.AlertDialog parent){
  String current=tenderStage(bid);int selected=0;
  for(int i=0;i<TENDER_STAGES.length;i++)if(TENDER_STAGES[i].equals(current))selected=i;
  new android.app.AlertDialog.Builder(this).setTitle("Tender status • "+bid.optString("bidId"))
   .setSingleChoiceItems(TENDER_STAGES,selected,(d,which)->{
    try{bid.put("trackingStage",TENDER_STAGES[which]);}catch(Exception ignored){}
    shortlisted.put(bid.optString("bidId"),bid);persistShortlist();
    d.dismiss();parent.dismiss();renderDashboard();showShortlist();
   }).setNegativeButton("Cancel",null).show();
 }
 private void showShortlist(){
  LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);list.setPadding(dp(14),dp(8),dp(14),dp(12));
  ScrollView scroll=new ScrollView(this);scroll.addView(list);
  android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this).setTitle("Tender management • "+shortlisted.size()+" saved").setView(scroll).setPositiveButton("Close",null).create();
  int[] counts=new int[TENDER_STAGES.length];for(JSONObject item:shortlisted.values())for(int i=0;i<TENDER_STAGES.length;i++)if(TENDER_STAGES[i].equals(tenderStage(item)))counts[i]++;
  StringBuilder overview=new StringBuilder();for(int i=0;i<TENDER_STAGES.length;i++){if(i>0)overview.append("  •  ");overview.append(TENDER_STAGES[i]).append(" ").append(counts[i]);}
  TextView pipeline=dashText(overview.toString(),13,uiAccent());pipeline.setPadding(dp(4),0,dp(4),dp(14));list.addView(pipeline);
  LinearLayout reports=new LinearLayout(this);reports.setOrientation(LinearLayout.VERTICAL);reports.setPadding(dp(16),dp(14),dp(16),dp(12));reports.setBackground(flatShape(dynamicCard(),20));list.addView(reports);
  TextView reportTitle=dashText("Word reports",17,uiText());reportTitle.setTypeface(null,Typeface.BOLD);reports.addView(reportTitle);
  if(!shortlisted.isEmpty()){
   Button saved=button("Open saved report");saved.setBackground(flatShape(dynamicSurface(),12));reports.addView(saved,spacedAction(0));saved.setOnClickListener(v->openSavedShortlistWord());
   Button all=button("Export all to Word");all.setBackground(flatShape(dynamicSurface(),12));reports.addView(all,spacedAction(8));all.setOnClickListener(v->exportAllShortlistedWord());
  }
  LinkedHashMap<String,JSONObject> archived = new LinkedHashMap<>();
  JSONArray historyEntries = historyRecords();
  for (int i = 0; i < historyEntries.length(); i++) {
   JSONObject entry = historyEntries.optJSONObject(i);
   JSONObject bid = entry == null ? null : entry.optJSONObject("bid");
   if (bid != null && !bid.optString("bidId").isEmpty() && !shortlisted.containsKey(bid.optString("bidId")))
    archived.put(bid.optString("bidId"), bid);
  }
  if (!archived.isEmpty()) {
   Button recover = button("Restore a tender from history");
   reports.addView(recover, spacedAction(8));
   recover.setOnClickListener(v -> {
    ArrayList<JSONObject> bids = new ArrayList<>(archived.values());
    String[] labels = new String[bids.size()];
    for (int i=0; i<labels.length; i++) labels[i]=bids.get(i).optString("title")+" • "+bids.get(i).optString("bidId");
    showStyledDialog(new android.app.AlertDialog.Builder(this).setTitle("Restore to active shortlist")
      .setItems(labels,(choice,index)->{
       JSONObject bid=bids.get(index);
       shortlisted.put(bid.optString("bidId"),bid);
       persistShortlist();dialog.dismiss();updateCollectedCount();renderDashboard();showShortlist();
      }).setNegativeButton("Cancel",null));
   });
  }
  Button history=button("Report history");history.setTextColor(dynamicText());history.setBackground(flatShape(dynamicSurface(),12));LinearLayout.LayoutParams historyLp=spacedAction(8);reports.addView(history,historyLp);history.setOnClickListener(v->showWordHistory());
  TextView section=dashText("Saved tenders",17,uiText());section.setTypeface(null,Typeface.BOLD);section.setPadding(dp(4),dp(18),0,dp(8));list.addView(section);
  if(shortlisted.isEmpty())list.addView(dashText("No shortlisted tenders yet.",15,uiMuted()));
  for(JSONObject bid:new ArrayList<>(shortlisted.values())){
   String id=bid.optString("bidId");
   LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(16),dp(14),dp(16),dp(14));card.setBackground(flatShape(dynamicCard(),20));
   LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.setMargins(0,0,0,dp(12));list.addView(card,cp);
   TextView name=dashText(bid.optString("title","Untitled tender"),16,uiText());name.setTypeface(null,Typeface.BOLD);name.setMaxLines(3);name.setEllipsize(android.text.TextUtils.TruncateAt.END);card.addView(name);
   TextView meta=dashText(id+"  •  "+tenderStage(bid),13,uiAccent());meta.setPadding(0,dp(6),0,dp(8));card.addView(meta);
   Button statusButton=button("Change status");statusButton.setBackground(flatShape(dynamicTonal(),12));statusButton.setTextColor(uiText());card.addView(statusButton,spacedAction(8));statusButton.setOnClickListener(v->chooseTenderStage(bid,dialog));
   LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);LinearLayout.LayoutParams rowLp=new LinearLayout.LayoutParams(-1,-2);rowLp.setMargins(0,dp(8),0,0);card.addView(row,rowLp);
   Button word=button("Save Word");LinearLayout.LayoutParams half1=new LinearLayout.LayoutParams(0,dp(44),1);half1.setMargins(0,0,dp(4),0);word.setBackground(flatShape(dynamicSurface(),12));row.addView(word,half1);word.setOnClickListener(v->exportShortlistedWord(bid));
   Button open=button("GeM document");LinearLayout.LayoutParams half2=new LinearLayout.LayoutParams(0,dp(44),1);half2.setMargins(dp(4),0,0,0);open.setBackground(flatShape(dynamicSurface(),12));row.addView(open,half2);open.setOnClickListener(v->openBidPdf(bid));
   Button restore=button("Remove from shortlist");restore.setTextColor(uiMuted());restore.setBackground(flatShape(dynamicSurface(),12));card.addView(restore,spacedAction(8));
   restore.setOnClickListener(v->{shortlisted.remove(id);persistShortlist();dialog.dismiss();renderDashboard();updateCollectedCount();showShortlist();});
  }
  dialog.setOnShowListener(x->styleDialog(dialog));dialog.show();styleDialog(dialog);
 }
 private void addReviewSection(LinearLayout parent,String heading,String body){
  if(body==null||body.trim().isEmpty())return;
  LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(12),dp(12),dp(12),dp(12));
  panel.setBackground(glass(themeColor(0xffedf7f4,0xff22373d),16));
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(8),0,dp(4));parent.addView(panel,lp);
  TextView title=dashText(heading,15,uiAccent());title.setTypeface(null,Typeface.BOLD);panel.addView(title);
  TextView text=dashText(body.trim(),14,uiText());text.setTextIsSelectable(true);text.setPadding(0,dp(6),0,0);panel.addView(text);
 }
 private void addStructuredReview(LinearLayout parent,String raw){
  // Reorganize only headings that the AI actually supplied; never invent evidence.
  String[] titles={"Technical requirements","Manufacturing suitability","Eligibility requirements","Missing information","Recommendation"};
  String[] patterns={"technical|specifications?|scope of work|equipment details",
   "fabrication fit|manufacturing|suitability|capability",
   "eligibility|qualification|experience|turnover|emd",
   "missing|unclear|not provided|unknown|information required|limitations?",
   "recommendation|next steps?|action required|conclusion|verdict"};
  java.util.LinkedHashMap<Integer,StringBuilder> sections=new java.util.LinkedHashMap<>();
  StringBuilder other=new StringBuilder();int active=-1;
  for(String line:raw.replace("**","").replace("__","").split("\\r?\\n")){
   String clean=line.trim().replaceFirst("^#{1,6}\\s*","").replaceFirst("^[-*]\\s+","");
   if(clean.isEmpty())continue;
   java.util.regex.Matcher heading=java.util.regex.Pattern.compile("^([A-Za-z][A-Za-z /-]{2,45}):\\s*(.*)$").matcher(clean);
   boolean matched=false;
   if(heading.matches()){
    String label=heading.group(1).toLowerCase(java.util.Locale.ROOT);
    for(int i=0;i<patterns.length;i++)if(label.matches(".*("+patterns[i]+").*")){
     active=i;sections.putIfAbsent(i,new StringBuilder());
     if(!heading.group(2).isEmpty())sections.get(i).append(heading.group(2)).append("\\n");
     matched=true;break;
    }
   }
   if(!matched){
    if(active>=0)sections.get(active).append(clean).append("\\n");
    else other.append(clean).append("\\n");
   }
  }
  if(sections.isEmpty()){addReviewSection(parent,"AI summary",raw.replace("**","").replace("__",""));return;}
  if(other.length()>0)addReviewSection(parent,"Overview",other.toString());
  for(int i=0;i<titles.length;i++)if(sections.containsKey(i))addReviewSection(parent,titles[i],sections.get(i).toString());
  parent.addView(dashText("Sections are reorganized from the saved AI response; omitted sections were not provided by the model.",12,uiMuted()));
 }
 private void showTenderDetails(JSONObject bid){
  String id=bid.optString("bidId",""),title=bid.optString("title","Untitled tender");
  JSONObject review=aiReviews.get(id);
  LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(dp(16),dp(10),dp(16),dp(12));
  TextView heading=dashText(title,21,uiText());heading.setTypeface(null,Typeface.BOLD);heading.setTextIsSelectable(true);content.addView(heading);
  TextView identifier=dashText(id+"  •  "+workCategory(title),13,uiAccent());identifier.setTextIsSelectable(true);content.addView(identifier);
  String buyer=bid.optString("buyer",bid.optString("buyerName",""));
  if(!buyer.isEmpty())content.addView(dashText("Buyer: "+buyer,14,uiText()));
  content.addView(dashText("Closing date: "+bid.optString("deadlineText","Not provided"),14,uiText()));
  TextView section=dashText("AI assessment",17,uiText());section.setTypeface(null,Typeface.BOLD);content.addView(section);
  if(review==null){
   content.addView(dashText("No completed AI review yet. The tender must be checked against its technical documents.",14,uiMuted()));
   Button run=button(analyzingBids.contains(id)?"AI review in progress":"Run AI review");run.setBackground(flatShape(dynamicTonal(),12));run.setTextColor(uiText());content.addView(run,spacedAction(12));
   run.setEnabled(!analyzingBids.contains(id));
   run.setOnClickListener(v->{failedAutoReviews.remove(id);apiFailedReviews.remove(id);aiConnectionPaused=false;analyzeInline(bid);});
  }else{
   content.addView(dashText(review.optString("verdict","Needs review")+"  •  "+review.optInt("score",0)+"/100 (verdict-based score)",16,uiAccent()));
   content.addView(dashText("Priority: "+review.optString("priority","Needs review"),14,uiText()));
   content.addView(dashText("Evidence: "+review.optString("source","Source not recorded"),13,uiMuted()));
   if(review.has("submittedExcerpt")){
    Button evidence=button("View text sent for review");content.addView(evidence,spacedAction(8));
    evidence.setOnClickListener(v->showStyledDialog(new android.app.AlertDialog.Builder(this)
      .setTitle("Document excerpt").setMessage(review.optString("submittedExcerpt")).setPositiveButton("Close",null)));
   }
   addStructuredReview(content,review.optString("report","No summary provided"));
  }
  Button manual=button("Import PDF for this bid");content.addView(manual,spacedAction(8));
  manual.setEnabled(!analyzingBids.contains(id));
  manual.setOnClickListener(v->{
   pendingPdfBid=bid;
   Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/pdf").addCategory(Intent.CATEGORY_OPENABLE);
   try{startActivityForResult(pick,PICK_TENDER_PDF);}catch(android.content.ActivityNotFoundException e){state.setText("PDF picker unavailable");}
  });
  content.addView(dashText("Assessment is provisional. Confirm specifications, buyer requirements, eligibility and deadlines on GeM.",12,uiMuted()));
  Button document=button("Open GeM document");document.setBackground(flatShape(dynamicSurface(),12));content.addView(document,spacedAction(12));document.setOnClickListener(v->openBidPdf(bid));
  if(!shortlisted.containsKey(id)){
   Button save=button("Shortlist tender");save.setTextColor(uiAccent());save.setBackground(flatShape(dynamicSurface(),12));content.addView(save,spacedAction(10));
   save.setOnClickListener(v->{shortlistTender(bid);save.setEnabled(false);save.setText("Saved to Tender management");});
  }else content.addView(dashText("Already saved in Tender management / history",13,uiAccent()));
  ScrollView scroll=new ScrollView(this);scroll.addView(content);
  android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this).setTitle("Tender details").setView(scroll).setPositiveButton("Close",null).create();
  dialog.setOnShowListener(v->styleDialog(dialog));dialog.show();styleDialog(dialog);
 }
 private void renderDashboard(){
  if(!screenVisible||!showingDashboard||dashboardList==null||renderPending)return;
  renderPending=true;
  autoHandler.post(()->{renderPending=false;if(screenVisible&&showingDashboard&&!isDestroyed())drawResults();});
 }
 private String headerState="";
 private void drawResults(){
  ArrayList<JSONObject> open=new ArrayList<>(),unknown=new ArrayList<>();
  int expired=0,analyzed=0,waiting=0;
  Date now=new Date();long nextExpiry=Long.MAX_VALUE;
  HashMap<String,Integer> scores=new HashMap<>();
  for(JSONObject bid:matchesById.values()){
   String id=bid.optString("bidId");if(shortlisted.containsKey(id))continue;
   Date due=deadlines.get(id);
   if(due==null){unknown.add(bid);continue;}
   if(!due.after(now)){expired++;continue;}
   nextExpiry=Math.min(nextExpiry,due.getTime());
   open.add(bid);
   scores.put(id,qualificationScore(bid));
   if(aiReviews.containsKey(id))analyzed++;
   else if(!analyzingBids.contains(id)&&!failedAutoReviews.contains(id)&&!apiFailedReviews.contains(id))waiting++;
  }
  autoHandler.removeCallbacks(refreshAtDeadline);
  if(nextExpiry!=Long.MAX_VALUE)autoHandler.postDelayed(refreshAtDeadline,Math.max(1,nextExpiry-System.currentTimeMillis()+1));
  open.sort((left,right)->{
   String a=left.optString("bidId"),b=right.optString("bidId");
   if(tenderSortMode==2){
    JSONObject ar=aiReviews.get(a),br=aiReviews.get(b);
    int order=Integer.compare(br==null?-1:br.optInt("score"),ar==null?-1:ar.optInt("score"));
    if(order!=0)return order;
   }
   if(tenderSortMode!=1){int order=Integer.compare(scores.get(b),scores.get(a));if(order!=0)return order;}
   int order=deadlines.get(a).compareTo(deadlines.get(b));return order!=0?order:a.compareTo(b);
  });
  bidAdapter.update(open);
  unknownDates=unknown;
  updateCollectedCount();
  managementHeaderButton.setText(String.valueOf(shortlisted.size()));
  managementHeaderButton.setContentDescription("Tender management, "+shortlisted.size()+" saved");
  String key=Arrays.asList(open.size(),unknown.size(),expired,analyzed,waiting,analyzingBids.size(),tenderSortMode).toString();
  if(key.equals(headerState))return;
  headerState=key;
  while(dashboardList.getChildCount()>1)dashboardList.removeViewAt(1);
  int white=dynamicText(),muted=dynamicMuted(),teal=dynamicPrimary();
  LinearLayout resultsToolbar=new LinearLayout(this);resultsToolbar.setOrientation(LinearLayout.HORIZONTAL);resultsToolbar.setGravity(Gravity.CENTER_VERTICAL);dashboardList.addView(resultsToolbar,new LinearLayout.LayoutParams(-1,dp(48)));
  TextView resultsHeading=dashText("Matching tenders",22,white);resultsHeading.setTypeface(null,Typeface.BOLD);resultsToolbar.addView(resultsHeading,new LinearLayout.LayoutParams(0,-2,1));
  String[] sortLabels={"Relevance","Closing soon","AI score"};
  Button sort=button("Sort: "+sortLabels[tenderSortMode]+"  ▾");sort.setTextSize(13);sort.setTextColor(uiAccent());sort.setBackgroundColor(Color.TRANSPARENT);sort.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
  LinearLayout.LayoutParams sortLp=new LinearLayout.LayoutParams(-2,dp(40));sortLp.setMargins(dp(8),0,0,0);resultsToolbar.addView(sort,sortLp);
  sort.setOnClickListener(v->showSortDialog(sortLabels));
  LinearLayout metricsGrid=new LinearLayout(this);metricsGrid.setOrientation(LinearLayout.VERTICAL);dashboardList.addView(metricsGrid);
  LinearLayout metricsTop=new LinearLayout(this);metricsTop.setOrientation(LinearLayout.HORIZONTAL);metricsGrid.addView(metricsTop);
  addMetric(metricsTop,String.valueOf(open.size()),"Matches",teal);addMetric(metricsTop,String.valueOf(analyzed),"Reviewed",teal);
  LinearLayout metricsBottom=new LinearLayout(this);metricsBottom.setOrientation(LinearLayout.HORIZONTAL);
  LinearLayout.LayoutParams bottomLp=new LinearLayout.LayoutParams(-1,-2);bottomLp.setMargins(0,dp(8),0,dp(8));metricsGrid.addView(metricsBottom,bottomLp);
  addMetric(metricsBottom,String.valueOf(analyzingBids.size()),"Analyzing",teal);
  addMetric(metricsBottom,String.valueOf(Math.max(0,waiting)),"Waiting",teal);
  if(expired>0)dashboardList.addView(dashText(expired+" closed tenders",12,muted));
  if(!unknown.isEmpty()){
   Button dates=button("Check closing dates ("+unknown.size()+")");dashboardList.addView(dates);
   dates.setOnClickListener(v->{
    ArrayList<JSONObject> bids=new ArrayList<>(unknownDates);String[] labels=new String[bids.size()];
    for(int i=0;i<bids.size();i++)labels[i]=bids.get(i).optString("title")+" • "+bids.get(i).optString("bidId");
    showStyledDialog(new android.app.AlertDialog.Builder(this).setTitle("Closing date needs checking")
      .setItems(labels,(dialog,i)->showTenderDetails(bids.get(i))).setNegativeButton("Close",null));
   });
  }
  if(open.isEmpty())dashboardList.addView(dashText("No open matching tenders yet.",15,white));
 }
 private List<JSONObject> unknownDates=Collections.emptyList();
 private final class BidAdapter extends BaseAdapter {
  private List<JSONObject> rows=Collections.emptyList();
  void update(List<JSONObject> next){
   boolean changed=!rows.equals(next);
   rows=next;
   if(changed){notifyDataSetChanged();return;}
   for(int i=0;i<dashboard.getChildCount();i++){
    View child=dashboard.getChildAt(i);
    if(child instanceof BidCard){BidCard card=(BidCard)child;if(card.bid!=null)card.bind(card.bid);}
   }
  }
  public int getCount(){return rows.size();}
  public JSONObject getItem(int index){return rows.get(index);}
  public boolean hasStableIds(){return true;}
  public long getItemId(int index){return stableIds.getOrDefault(getItem(index).optString("bidId"),-1L);}
  public View getView(int index,View recycled,ViewGroup parent){
   BidCard card=recycled instanceof BidCard?(BidCard)recycled:new BidCard();card.bind(getItem(index));return card;
  }
 }
 private final class BidCard extends LinearLayout {
  JSONObject bid;
  final TextView title,meta,closing,status;
  String previous="";
  BidCard(){
   super(GemBrowserActivity.this);setOrientation(VERTICAL);setPadding(0,dp(6),0,dp(6));
   LinearLayout panel=new LinearLayout(GemBrowserActivity.this);panel.setOrientation(VERTICAL);
   panel.setPadding(dp(18),dp(16),dp(18),dp(12));panel.setBackground(flatShape(dynamicCard(),24));addView(panel);
   title=dashText("",18,dynamicText());title.setTypeface(null,Typeface.BOLD);title.setMaxLines(3);
   title.setEllipsize(android.text.TextUtils.TruncateAt.END);panel.addView(title);
   title.setOnClickListener(v->showTenderDetails(bid));
   meta=dashText("",12,uiAccent());panel.addView(meta);closing=dashText("",13,uiMuted());panel.addView(closing);
   status=dashText("",13,uiText());panel.addView(status);
   action(panel,"Tender details  ›",v->showTenderDetails(bid));
   action(panel,"GeM document  ↗",v->openBidPdf(bid));
   action(panel,"＋  Add to shortlist",v->shortlistTender(bid));
  }
  private void action(LinearLayout panel,String label,View.OnClickListener listener){
   View divider=new View(GemBrowserActivity.this);divider.setBackgroundColor(themeColor(0xffe9e9eb,0xff45414b));panel.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));
   Button action=button(label);action.setBackgroundColor(Color.TRANSPARENT);action.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
   panel.addView(action,new LinearLayout.LayoutParams(-1,dp(46)));action.setOnClickListener(listener);
  }
  void bind(JSONObject item){
   String id=item.optString("bidId");JSONObject review=aiReviews.get(id);
   boolean failed=apiFailedReviews.contains(id)||failedAutoReviews.contains(id);
   String label=review!=null?"Reviewed • "+review.optString("verdict")+" • "+review.optInt("score")+"/100":
     analyzingBids.contains(id)?"Analyzing technical documents":apiFailedReviews.contains(id)?"AI connection failed • Retry":
     failed?"Document unavailable • Manual review":"Waiting for AI review";
   if(bid==item && previous.equals(label))return;
   bid=item;previous=label;title.setText(bid.optString("title"));meta.setText(id+"  •  "+workCategory(bid.optString("title")));
   closing.setText("Closes "+bid.optString("deadlineText"));status.setText(label);
   status.setBackground(flatShape(failed?themeColor(0xffffeddb,0xff4c3223):dynamicTonal(),12));
  }
 }
 private void openBidPdf(JSONObject bid){
  String id=bid.optString("bidId","");
  JSONArray links=bid.optJSONArray("documentLinks");
  String url="";
  if(links!=null)for(int i=0;i<links.length();i++){
   String candidate=links.optString(i,"");
   if(safeGemDocument(Uri.parse(candidate))){url=candidate;break;}
  }
  if(url.isEmpty()){
   String listing=bid.optString("url");
   if(safeGemDocument(Uri.parse(listing))&&!listing.contains("/all-bids"))url=listing;
  }
  if(url.isEmpty()){showDocumentLinks(bid);return;}
  try{
   startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));
   state.setText("Opening GeM bid document for "+id+". Download depends on GeM access.");
  }catch(Exception e){state.setText("Unable to open bid document in browser.");}
 }
 private void showDocumentLinks(JSONObject bid){
  JSONArray links=bid.optJSONArray("documentLinks");
  ArrayList<String> urls=new ArrayList<>();
  if(links!=null)for(int i=0;i<links.length();i++){String u=links.optString(i);if(safeGemDocument(Uri.parse(u)))urls.add(u);}
  if(urls.isEmpty()){new android.app.AlertDialog.Builder(this).setTitle("GeM technical documents").setMessage("No public document URL was exposed on this listing card. Open the GeM bid and use its document/download section, then import the PDF for AI analysis. Login-only documents cannot be fetched automatically.").setPositiveButton("Open bid", (d,w)->{String url=bid.optString("url");browser.setVisibility(View.VISIBLE);dashboard.setVisibility(View.GONE);showingDashboard=false;browser.loadUrl(safe(Uri.parse(url))?url:GEM);}).setNegativeButton("Close",null).show();return;}
  String[] labels=new String[urls.size()];for(int i=0;i<labels.length;i++)labels[i]="GeM document "+(i+1);
  new android.app.AlertDialog.Builder(this).setTitle("Public document links").setItems(labels,(d,w)->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(urls.get(w))))).setNegativeButton("Close",null).show();
 }
 private void restoreAiReviews(){
  try{JSONArray a=new JSONArray(getPreferences(0).getString("gem_ai_reviews","[]"));for(int i=0;i<a.length();i++){JSONObject j=a.optJSONObject(i);if(j!=null&&!j.optString("bidId").isEmpty())aiReviews.put(j.optString("bidId"),j);}}catch(Exception ignored){}
  for(Map.Entry<String,?> entry:getPreferences(0).getAll().entrySet()){
   if(entry.getKey().startsWith("review:")&&entry.getValue() instanceof String)try{
    JSONObject review=new JSONObject((String)entry.getValue());aiReviews.put(review.getString("bidId"),review);
   }catch(JSONException e){android.util.Log.w("TenderRadar","Unreadable saved assessment",e);}
  }
 }
 private void saveAiReview(JSONObject bid,String response,String modelId,String evidenceType,String hash,String excerpt){
  String verdict="Needs review";
  java.util.regex.Matcher matcher=java.util.regex.Pattern.compile("(?im)^\\s*(?:[-*#]+\\s*)*verdict[\\s:*–-]*(not relevant|irrelevant|unclear|needs review|relevant)\\b").matcher(response);
  if(matcher.find()){String v=matcher.group(1).toLowerCase(Locale.ROOT);verdict=v.equals("relevant")?"Relevant":v.equals("not relevant")||v.equals("irrelevant")?"Not relevant":"Needs review";}
  int score=verdict.equals("Relevant")?60:verdict.equals("Not relevant")?10:40;
  String lowerReport=response.toLowerCase(Locale.ROOT);
  String priority=verdict.equals("Not relevant")?"Low":verdict.equals("Relevant")&&lowerReport.contains("fabrication fit:")&&!lowerReport.contains("fabrication fit: unclear")&&!lowerReport.contains("fabrication fit: not suitable")?"Review for quotation":"Needs review";
  try{JSONObject j=new JSONObject().put("bidId",bid.optString("bidId")).put("verdict",verdict).put("score",score).put("priority",priority).put("report",response).put("model",modelId).put("reviewedAt",System.currentTimeMillis()).put("source",evidenceType).put("documentSha256",hash).put("submittedExcerpt",excerpt).put("evidenceVerified",false);aiReviews.put(bid.optString("bidId"),j);
   getPreferences(0).edit().putString("review:"+bid.optString("bidId"),j.toString()).apply();
  }catch(Exception e){state.setText("Assessment displayed but could not be saved");}
 }
 private void showSavedReview(String id){
  JSONObject bid=collected.get(id);
  if(bid==null)bid=shortlisted.get(id);
  if(bid!=null){showTenderDetails(bid);return;}
  showStyledDialog(new android.app.AlertDialog.Builder(this).setTitle("AI review").setMessage("Tender details are no longer available in this session.").setPositiveButton("Close",null));
 }
 private boolean safeGemDocument(Uri uri){
  String host=uri==null?null:uri.getHost();
  return uri!=null&&"https".equalsIgnoreCase(uri.getScheme())&&host!=null&&(host.equals("gem.gov.in")||host.endsWith(".gem.gov.in"));
 }
 private PdfTenderReader.Result readListingDocument(String id,String listing,List<String> links)throws Exception{
  String failure="No public PDF found. Import the official document from tender details.";
  if(safeGemDocument(Uri.parse(listing))&&!listing.contains("/all-bids")&&!links.contains(listing))links.add(listing);
  for(int i=0;i<links.size()&&i<12;i++){
   String url=links.get(i);
   HttpURLConnection conn=(HttpURLConnection)new URL(url).openConnection();
   File file=null;
   try{
    conn.setConnectTimeout(12000);conn.setReadTimeout(20000);conn.setInstanceFollowRedirects(false);
    if(conn.getResponseCode()!=200)throw new IOException("Document HTTP "+conn.getResponseCode());
    String type=String.valueOf(conn.getContentType()).toLowerCase(Locale.ROOT);
    if(type.contains("text/html")){
     try(InputStream in=conn.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
      byte[] buf=new byte[4096];int n;
      while(out.size()<1024*1024&&(n=in.read(buf))!=-1)out.write(buf,0,n);
      String html=out.toString("UTF-8").replace("&amp;","&");
      java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)(?:https?://|/)[^\\\"'\\s<>]+[.]pdf(?:[?][^\\\"'\\s<>]*)?").matcher(html);
      while(m.find()&&links.size()<12){
       String candidate=new URL(new URL(url),m.group()).toString();
       if(safeGemDocument(Uri.parse(candidate))&&!links.contains(candidate))links.add(candidate);
      }
     }
     continue;
    }
    file=File.createTempFile("gem_bid_",".pdf",getCacheDir());
    try(InputStream in=conn.getInputStream();OutputStream out=new FileOutputStream(file)){
     byte[] buf=new byte[8192];int n,total=0;
     while((n=in.read(buf))!=-1){total+=n;if(total>12*1024*1024)throw new IOException("PDF exceeds 12 MB");out.write(buf,0,n);}
    }
    PdfTenderReader.Result pdf=PdfTenderReader.read(this,Uri.fromFile(file));
    DocumentIdentity.check(id,pdf.text,false);
    if(pdf.text.length()<80)throw new IOException("Insufficient PDF text");
    pdf.source=url;return pdf;
   }catch(Exception e){failure=e.getMessage();}
   finally{conn.disconnect();if(file!=null)file.delete();}
  }
  throw new IOException(failure);
 }

 private String omniModel(){return getPreferences(0).getString("omni_model","openrouter/liquid/lfm-3.1-7b:free");}
 private String requestProviderReview(String selectedModel,String instructions,String prompt) throws Exception{
  HttpURLConnection conn=(HttpURLConnection)new URL(OMNI_URL).openConnection();
  try{
   conn.setRequestMethod("POST");conn.setConnectTimeout(3500);conn.setReadTimeout(65000);conn.setDoOutput(true);
   conn.setRequestProperty("Content-Type","application/json");
   String gatewayKey=OmniSecret.load(this);if(!gatewayKey.isEmpty())conn.setRequestProperty("Authorization","Bearer "+gatewayKey);
   JSONObject body=new JSONObject().put("model",selectedModel).put("max_tokens",2000).put("messages",new JSONArray().put(new JSONObject().put("role","system").put("content",instructions)).put(new JSONObject().put("role","user").put("content",prompt)));
   try(OutputStream out=conn.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
   int code=conn.getResponseCode();
   if(code<200||code>=300){String detail="";try(InputStream err=conn.getErrorStream()){if(err!=null){ByteArrayOutputStream eb=new ByteArrayOutputStream();byte[] tmp=new byte[1024];int n;while((n=err.read(tmp))!=-1&&eb.size()<3000)eb.write(tmp,0,n);detail=new JSONObject(eb.toString("UTF-8")).optJSONObject("error").optString("message","");}}catch(Exception ignored){}throw new IOException("OmniRoute HTTP "+code+(detail.isEmpty()?"":": "+detail));}
   ByteArrayOutputStream buffer=new ByteArrayOutputStream();
   try(InputStream in=conn.getInputStream()){byte[] chunk=new byte[4096];int n;while((n=in.read(chunk))!=-1){if(buffer.size()+n>250000)throw new IOException("AI response too large");buffer.write(chunk,0,n);}}
   String answer=new JSONObject(buffer.toString("UTF-8")).getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content","");
   if(answer.trim().isEmpty())throw new IOException("OmniRoute returned an empty response");return answer;
  }catch(java.net.ConnectException e){throw new IOException("OmniRoute is offline. Start omniroute in Termux.",e);}
  finally{conn.disconnect();}
 }
 private void showAiSettings(){
  LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(dp(20),dp(12),dp(20),dp(12));
  TextView info=new TextView(this);info.setTextColor(uiText());info.setText("Local OmniRoute • Termux must be running on this phone. Enter the local OmniRoute gateway key below. Your provider keys stay in OmniRoute.");content.addView(info);
  TextView address=new TextView(this);address.setTextColor(uiMuted());address.setText("Server: http://127.0.0.1:20128/v1");address.setPadding(0,dp(12),0,dp(8));content.addView(address);
  EditText model=new EditText(this);model.setSingleLine(true);model.setHint("OmniRoute model ID");model.setText(omniModel());styleDialogField(model);content.addView(model);
  EditText apiKey=new EditText(this);apiKey.setSingleLine(true);apiKey.setHint("OmniRoute gateway API key");apiKey.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);styleDialogField(apiKey);content.addView(apiKey);
  TextView result=new TextView(this);result.setTextColor(uiMuted());try{apiKey.setText(OmniSecret.load(this));result.setText("Not tested");}catch(java.io.IOException e){result.setText(e.getMessage());}result.setPadding(0,dp(12),0,dp(12));content.addView(result);
  Button test=button("Test local connection");content.addView(test,spacedAction(10));
  test.setOnClickListener(v->{
   String id=model.getText().toString().trim();if(id.isEmpty()){model.setError("Enter a model ID");return;}
   try{OmniSecret.save(this,apiKey.getText().toString().trim());}catch(Exception e){result.setText("Cannot save encrypted key: "+e.getMessage());return;}getPreferences(0).edit().putString("omni_model",id).apply();test.setEnabled(false);result.setText("Testing local OmniRoute…");
   new Thread(()->{String message;try{String answer=requestProviderReview(id,"Reply briefly.","Reply OK");message="Connected • "+answer.substring(0,Math.min(answer.length(),100));}
    catch(Exception e){message="Connection failed: "+e.getMessage();}
    String status=message;runOnUiThread(()->{test.setEnabled(true);result.setText(status);if(status.startsWith("Connected")){aiConnectionPaused=false;apiFailedReviews.clear();scheduleAutoReview();}});}).start();
  });
  ScrollView scroll=new ScrollView(this);scroll.addView(content);
  showStyledDialog(new android.app.AlertDialog.Builder(this).setTitle("OmniRoute AI settings").setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Save",(dialog,which)->{
   String id=model.getText().toString().trim();if(!id.isEmpty()){try{OmniSecret.save(this,apiKey.getText().toString().trim());getPreferences(0).edit().putString("omni_model",id).apply();aiConnectionPaused=false;apiFailedReviews.clear();scheduleAutoReview();}catch(Exception e){state.setText("Unable to save OmniRoute key securely");}}
  }));;
 }
 @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
  super.onActivityResult(requestCode,resultCode,data);
  if(requestCode==4210||requestCode==4209||requestCode==SAVE_SHORTLIST_DOCX){
   Uri target=resultCode==RESULT_OK&&data!=null?data.getData():null;
   if(requestCode==4210){
    if(target!=null&&selectedHistoryReportId!=null)queueReport(selectedHistoryReportId,false,target);
    selectedHistoryReportId=null;
   }else if(requestCode==4209){if(target!=null)queueReport(null,false,target);}
   else{
    JSONObject bid=pendingWordBid;pendingWordBid=null;
    if(target!=null&&bid!=null){
     JSONObject review=aiReviews.get(bid.optString("bidId"));
     REPORTS.execute(()->{try{
      TenderWordExport.write(this,target,bid,review);runOnUiThread(()->{if(!isDestroyed())state.setText("Tender exported to Word.");});
     }catch(Exception e){runOnUiThread(()->{if(!isDestroyed())state.setText("Word export failed: "+e.getMessage());});}});
    }
   }
   return;
  }
  if(requestCode!=PICK_TENDER_PDF)return;
  JSONObject bid=pendingPdfBid;pendingPdfBid=null;
  if(resultCode!=RESULT_OK||data==null||data.getData()==null||bid==null)return;
  Uri selected=data.getData();
  showStyledDialog(new android.app.AlertDialog.Builder(this).setTitle("Review selected PDF")
    .setMessage("Use this document for "+bid.optString("bidId")+"? Up to 18,000 characters will be sent through your configured OmniRoute model.")
    .setNegativeButton("Cancel",null).setPositiveButton("Analyze",(d,w)->reviewDocument(bid,selected)));
 }
 private TextView addGlassStat(LinearLayout parent,String label){LinearLayout tile=new LinearLayout(this);tile.setOrientation(LinearLayout.VERTICAL);tile.setGravity(Gravity.CENTER);tile.setPadding(dp(12),dp(8),dp(12),dp(8));tile.setBackground(glass(dynamicCard(),16));tile.setElevation(0);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(80),1);lp.setMargins(dp(5),0,dp(5),0);parent.addView(tile,lp);TextView value=new TextView(this);value.setText("0");value.setTextSize(27);value.setTypeface(null,Typeface.BOLD);value.setTextColor(dynamicText());value.setGravity(Gravity.CENTER);value.setIncludeFontPadding(false);tile.addView(value,new LinearLayout.LayoutParams(-1,-2));TextView caption=new TextView(this);caption.setText(label);caption.setTextSize(12);caption.setTextColor(dynamicMuted());caption.setGravity(Gravity.CENTER);tile.addView(caption,new LinearLayout.LayoutParams(-1,-2));return value;}
 private class ScanRing extends View {
  private int value=0;private final android.graphics.Paint paint=new android.graphics.Paint(3);
  ScanRing(){super(GemBrowserActivity.this);setContentDescription("0 of "+batchTerms.length+" groups scanned");}
  void setValue(int v){value=Math.max(0,Math.min(batchTerms.length,v));setContentDescription(value+" of "+batchTerms.length+" groups scanned");invalidate();}
  @Override protected void onDraw(android.graphics.Canvas c){
   super.onDraw(c);float w=getWidth(),h=getHeight(),cx=w/2,cy=h/2,r=Math.min(w,h)*.37f;
   paint.setShader(null);paint.setStyle(android.graphics.Paint.Style.STROKE);paint.setStrokeWidth(dp(7));paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
   paint.setColor(dynamicTonal());c.drawCircle(cx,cy,r,paint);
   paint.setColor(dynamicPrimary());c.drawArc(cx-r,cy-r,cx+r,cy+r,-90,360f*value/Math.max(1,batchTerms.length),false,paint);
   paint.setStyle(android.graphics.Paint.Style.FILL);paint.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));paint.setTextAlign(android.graphics.Paint.Align.CENTER);
   paint.setColor(dynamicText());paint.setTextSize(dp(22));c.drawText(value+"/"+batchTerms.length,cx,cy+dp(1),paint);
   paint.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));paint.setTextSize(dp(10));paint.setColor(dynamicMuted());c.drawText("Groups",cx,cy+dp(16),paint);
  }
 }
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private android.graphics.drawable.GradientDrawable flatShape(int color,int radius){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 private android.graphics.drawable.GradientDrawable glass(int color,int radius){return flatShape(color,24);}
 private android.graphics.drawable.GradientDrawable rounded(int color,int radius,int border){return flatShape(color,24);}
 private int adaptiveColor(int attr,int fallback){
  android.util.TypedValue value=new android.util.TypedValue();
  if(getTheme().resolveAttribute(attr,value,true)){
   if(value.resourceId!=0){try{return getColor(value.resourceId);}catch(Exception ignored){}}
   if(value.type>=android.util.TypedValue.TYPE_FIRST_COLOR_INT&&value.type<=android.util.TypedValue.TYPE_LAST_COLOR_INT)return value.data;
  }
  return fallback;
 }
 private int adaptiveSurface(){return adaptiveColor(android.R.attr.colorBackground,themeColor(0xfff6faf9,0xff101b21));}
 private int adaptivePrimary(){return adaptiveColor(android.R.attr.colorAccent,themeColor(0xff008f82,0xff70e0d0));}
 private int uiText(){return dynamicText();}
 private int uiMuted(){return dynamicMuted();}
 private int uiSurface(){return dynamicCard();}
 private int uiAccent(){return dynamicPrimary();}
 private void styleDialog(android.app.AlertDialog dialog){
  if(dialog.getWindow()==null)return;
  android.graphics.drawable.GradientDrawable background=new android.graphics.drawable.GradientDrawable();
  background.setColor(dynamicCard());background.setCornerRadius(dp(24));
  dialog.getWindow().setBackgroundDrawable(background);
  int titleId=getResources().getIdentifier("alertTitle","id","android");
  TextView title=dialog.findViewById(titleId);if(title!=null)title.setTextColor(uiText());
  for(int which:new int[]{-1,-2,-3}){
   Button b=dialog.getButton(which);if(b!=null){b.setTextColor(uiAccent());b.setAllCaps(false);}
  }
 }
 private android.app.AlertDialog showStyledDialog(android.app.AlertDialog.Builder builder){
  android.app.AlertDialog d=builder.create();d.setOnShowListener(x->styleDialog(d));d.show();styleDialog(d);return d;
 }
 private void styleDialogField(EditText e){
  e.setTextColor(uiText());e.setHintTextColor(uiMuted());
  e.setBackgroundTintList(android.content.res.ColorStateList.valueOf(uiAccent()));
 }
 private LinearLayout.LayoutParams spacedAction(int topDp){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(44));p.setMargins(0,dp(topDp),0,0);return p;}
 private Button button(String label){Button b=new SpringButton();b.setText(label);b.setAllCaps(false);b.setTextSize(14);b.setTextColor(uiText());b.setBackground(flatShape(dynamicCard(),12));b.setStateListAnimator(null);b.setElevation(0);b.setMinHeight(dp(44));b.setPadding(dp(12),0,dp(12),0);return b;}
 private boolean motionEnabled(){return android.animation.ValueAnimator.areAnimatorsEnabled();}
 private void showSortDialog(String[] labels){
  LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(dp(20),dp(12),dp(20),dp(12));
  RadioGroup choices=new RadioGroup(this);choices.setOrientation(LinearLayout.VERTICAL);content.addView(choices);
  android.content.res.ColorStateList tint=new android.content.res.ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{dynamicPrimary(),dynamicMuted()});
  for(int i=0;i<labels.length;i++){RadioButton option=new RadioButton(this);option.setId(View.generateViewId());option.setText(labels[i]);option.setTextSize(16);option.setTextColor(dynamicText());option.setButtonTintList(tint);option.setPadding(dp(8),dp(8),dp(8),dp(8));option.setMinHeight(dp(56));choices.addView(option,new RadioGroup.LayoutParams(-1,-2));option.setChecked(i==tenderSortMode);}
  ScrollView scroll=new ScrollView(this);scroll.addView(content);
  android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this,darkMode()?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert).setTitle("Sort matching tenders").setView(scroll).setNegativeButton("Cancel",null).create();
  choices.setOnCheckedChangeListener((group,id)->{for(int i=0;i<group.getChildCount();i++)if(group.getChildAt(i).getId()==id){tenderSortMode=i;dialog.dismiss();renderDashboard();break;}});
  dialog.show();styleDialog(dialog);
 }
 // Press feedback does not consume touch events or delay existing click actions.
 private class SpringButton extends Button {
  SpringButton(){super(GemBrowserActivity.this);}
  @Override public void setPressed(boolean pressed){
   boolean changed=pressed!=isPressed();super.setPressed(pressed);if(!changed)return;
   animate().cancel();
   if(!motionEnabled()){setScaleX(1f);setScaleY(1f);return;}
   animate().scaleX(pressed?.97f:1f).scaleY(pressed?.97f:1f).setDuration(pressed?100:320)
    .setInterpolator(pressed?new android.view.animation.DecelerateInterpolator():new android.view.animation.OvershootInterpolator(1.4f)).start();
  }
  @Override protected void onDetachedFromWindow(){animate().cancel();setScaleX(1f);setScaleY(1f);super.onDetachedFromWindow();}
 }
 @Override protected void onSaveInstanceState(Bundle out){out.putString("report_session_id",sessionReportId);out.putString("pending_history",selectedHistoryReportId);
  if(pendingPdfBid!=null)out.putString("pending_pdf",pendingPdfBid.toString());
  if(pendingWordBid!=null)out.putString("pending_word",pendingWordBid.toString());
  super.onSaveInstanceState(out);}
 private long lastBackPressMs=0L;
 @Override public void onBackPressed(){
  // A WebView's internal GeM page history must not intercept exit from the dashboard.
  if(!showingDashboard&&browser!=null){
   if(browser.canGoBack())browser.goBack();else toggleDashboard();
   return;
  }
  long now=android.os.SystemClock.elapsedRealtime();
  if(now-lastBackPressMs<2000L){super.onBackPressed();return;}
  lastBackPressMs=now;
  android.widget.Toast.makeText(this,"Back again to exit Tender Radar",android.widget.Toast.LENGTH_SHORT).show();
 }
}
