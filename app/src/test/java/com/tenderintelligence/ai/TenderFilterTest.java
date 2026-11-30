package com.tenderintelligence.ai;

import org.json.JSONObject;
import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;

public class TenderFilterTest {

 @Test
 public void testFilterRejectsDrinkingWaterCooler() throws Exception {
  JSONObject j = new JSONObject();
  j.put("title", "Drinking water cooler for office");
  j.put("snippet", "Supply of drinking water cooler GEM/2024/B/9999999");
  j.put("url", "https://bidplus.gem.gov.in/showbidDocument/9999999");
  j.put("deadlineStatus", "DATE_FOUND_UNVERIFIED");

  TenderFilter.Result res = TenderFilter.apply(Arrays.asList(j));
  assertEquals(0, res.accepted.size());
  assertTrue(res.reasons.get(0).contains("Unrelated item"));
 }

 @Test
 public void testFilterAcceptsValidHeatExchanger() throws Exception {
  JSONObject j = new JSONObject();
  j.put("title", "Shell and tube heat exchanger tender");
  j.put("snippet", "Procurement of heat exchanger GEM/2024/B/8888888 End Date: 2027-01-01");
  j.put("url", "https://bidplus.gem.gov.in/showbidDocument/8888888");
  j.put("deadlineStatus", "DATE_FOUND_UNVERIFIED");

  TenderFilter.Result res = TenderFilter.apply(Arrays.asList(j));
  assertEquals(1, res.accepted.size());
 }
}
