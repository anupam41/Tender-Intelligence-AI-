package com.tenderintelligence.ai;

import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class TenderDetailsTest {

 @Test
 public void testEnrichBidIdAndDeadline() throws Exception {
  JSONObject input = new JSONObject();
  input.put("title", "Supply of Heat Exchanger for GEM/2024/B/1234567");
  input.put("snippet", "Closing Date: 2025-12-31 Department: Heavy Engineering");

  JSONObject enriched = TenderDetails.enrich(input);
  assertEquals("GEM/2024/B/1234567", enriched.optString("bidId"));
  assertEquals("2025-12-31", enriched.optString("deadline"));
  assertEquals("DATE_FOUND_UNVERIFIED", enriched.optString("deadlineStatus"));
 }
}
