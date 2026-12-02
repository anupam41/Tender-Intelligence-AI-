package com.tenderintelligence.ai;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class DocumentIdentity {
 private static final Pattern BID=Pattern.compile("GEM/20[0-9]{2}/[A-Z]+/[0-9]+",Pattern.CASE_INSENSITIVE);
 static void check(String selected,String text,boolean userSelected)throws IOException{
  Matcher ids=BID.matcher(text);boolean found=false;
  while(ids.find()){
   if(!selected.equalsIgnoreCase(ids.group()))throw new IOException("PDF references "+ids.group()+". Check the document for "+selected+".");
   found=true;
  }
  if(!found&&!userSelected)throw new IOException("PDF has no recognizable bid ID. Check it and use Import PDF.");
 }
}
