package com.tenderintelligence.ai;

import org.junit.Test;
import static org.junit.Assert.*;

public class EquipmentKeywordsTest {

 @Test
 public void testMatchesValidEquipment() {
  assertTrue(EquipmentKeywords.matches("Shell and tube heat exchanger required for refinery"));
  assertTrue(EquipmentKeywords.matches("Supply of surface condenser and tube bundle"));
  assertTrue(EquipmentKeywords.matches("Intercooler and aftercooler maintenance"));
  assertTrue(EquipmentKeywords.matches("Pressure vessel fabrication"));
 }

 @Test
 public void testRejectsUnrelatedText() {
  assertFalse(EquipmentKeywords.matches("Office stationery supply and printing"));
  assertFalse(EquipmentKeywords.matches("Supply of drinking water cooler for canteen"));
  assertFalse(EquipmentKeywords.matches("Split AC unit installation"));
 }
}
