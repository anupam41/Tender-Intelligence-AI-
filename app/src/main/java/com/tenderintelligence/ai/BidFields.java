package com.tenderintelligence.ai;

import org.json.*;
import java.time.*;
import java.time.format.*;
import java.util.*;

final class BidFields {
 private static final DateTimeFormatter CLOSING=new DateTimeFormatterBuilder().parseCaseInsensitive()
    .appendPattern("dd-MM-uuuu h:mm").optionalStart().appendLiteral(' ').optionalEnd().appendPattern("a").toFormatter(Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT);
 static Date closing(String value){
  try{return Date.from(LocalDateTime.parse(value.trim(),CLOSING).atZone(ZoneId.of("Asia/Kolkata")).toInstant());}
  catch(DateTimeException e){return null;}
 }
 static boolean merge(JSONObject saved,JSONObject fresh) throws JSONException{
  boolean changed=false;
  for(String field:new String[]{"title","deadlineText","buyer","url"}){
   String value=fresh.optString(field).trim();
   if(value.isEmpty() || value.equals(saved.optString(field)))continue;
   if(field.equals("deadlineText") && value.length()==10 && saved.optString(field).startsWith(value+" ") && closing(saved.optString(field))!=null)continue;
   if(field.equals("title") && value.equalsIgnoreCase("GeM bid"))continue;
   if(field.equals("url") && value.endsWith("/all-bids"))continue;
   saved.put(field,value);changed=true;
  }
  LinkedHashSet<String> links=new LinkedHashSet<>();
  JSONArray first=saved.optJSONArray("documentLinks"),second=fresh.optJSONArray("documentLinks");
  if(first!=null)for(int i=0;i<first.length();i++)links.add(first.optString(i));
  int old=links.size();
  if(second!=null)for(int i=0;i<second.length();i++){String url=second.optString(i);if(!url.isEmpty())links.add(url);}
  if(links.size()!=old){saved.put("documentLinks",new JSONArray(links));changed=true;}
  return changed;
 }
}
