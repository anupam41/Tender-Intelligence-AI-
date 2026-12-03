package com.tenderintelligence.ai;
import org.json.*;
import java.util.*;
import java.util.regex.*;
import java.time.*;
import java.time.format.*;

public final class TenderDetails {
 private static final Pattern BID=Pattern.compile("GEM/\\d{4}/[A-Z]/\\d+",Pattern.CASE_INSENSITIVE);
 private static final Pattern DUE=Pattern.compile("(?:closing|submission|last|end|due)\\s*(?:date|time)?\\s*[:\\-]?\\s*(\\d{1,2}[-/.]\\d{1,2}[-/.]20\\d{2}|20\\d{2}[-/.]\\d{1,2}[-/.]\\d{1,2})",Pattern.CASE_INSENSITIVE);
 public static JSONObject enrich(JSONObject original)throws JSONException{
  JSONObject j=new JSONObject(original.toString());String text=j.optString("title")+"\n"+j.optString("snippet");
  Matcher bid=BID.matcher(text);if(j.optString("bidId").isEmpty())j.put("bidId",bid.find()?bid.group().toUpperCase(Locale.ROOT):"");
  String due=j.optString("deadline").trim();
  if(due.isEmpty()){
   Matcher date=DUE.matcher(text);
   if(date.find())due=date.group(1);
  }
  LocalDate date=parseDate(due);
  String state="UNKNOWN";
  if(date!=null){
   LocalDate today=LocalDate.now(ZoneId.of("Asia/Kolkata"));
   if(date.isBefore(today))state="EXPIRED";
   if(date.isAfter(today))state="DATE_FOUND_UNVERIFIED";
   due=date.toString();
  }
  j.put("deadline",due).put("deadlineStatus",state);
  if(j.optString("verification").isEmpty())j.put("verification","SEARCH_RESULT_ONLY");
  return j;
 }
 private static LocalDate parseDate(String raw){
  String normalized=raw.replace('/','-').replace('.','-');
  String pattern=normalized.matches("^20[0-9]{2}-.*")?"uuuu-M-d":"d-M-uuuu";
  try{return LocalDate.parse(normalized,DateTimeFormatter.ofPattern(pattern,Locale.ROOT).withResolverStyle(ResolverStyle.STRICT));}
  catch(DateTimeParseException e){return null;}
 }
}
