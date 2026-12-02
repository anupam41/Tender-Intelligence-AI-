package com.tenderintelligence.ai;

import java.io.IOException;

public class DocumentIdentityTest {
 public static void main(String[] args)throws IOException{
  String id="GEM/2026/B/123";
  DocumentIdentity.check(id,"Bid Number: gem/2026/b/123",false);
  DocumentIdentity.check(id,"Technical annexure without a bid number",true);
  reject(id,"Another bid GEM/2026/B/456",true);
  reject(id,"Includes GEM/2026/B/123 and GEM/2026/B/456",false);
  reject(id,"No bid number",false);
 }
 private static void reject(String id,String text,boolean manual){
  try{DocumentIdentity.check(id,text,manual);}
  catch(IOException expected){return;}
  throw new AssertionError(text);
 }
}
