package com.tenderintelligence.ai;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Equipment families from the fabrication team's GeM search sheet. */
public final class EquipmentKeywords {
 private EquipmentKeywords() {}

 private static final String[][] FAMILIES = {
  {"Heat exchanger", "HeatExchanger"},
  {"Condenser", "Vent condenser", "Ventcondenser", "AC condensers", "Surface condenser", "Gland steam condenser"},
  {"Cooler", "Air-fin-fan cooler", "MOT cooler", "Turbine oil cooler", "Turbine air cooler",
   "Inter stage cooler", "Inter cooler", "After cooler", "SWAS cooler", "BFP lub oil cooler",
   "Working oil cooler", "Oil cooler", "Stator water cooler", "Generator AirCooler", "Stator air cooler",
   "Seal oil cooler", "Generator air cooler", "Gas cooler", "Guide bearing & thrust bearing oil cooler",
   "Guide bearing oil cooler", "Thrust bearing oil cooler", "Furnace oil cooler", "Gland steam cooler",
   "Sampling cooler", "Voith cooler", "Vacuum pump water cooler", "Water cooler",
   "ID-FD-PA-FAFan Air&Oil cooler", "Fan air and oil cooler"},
  {"Chiller"}, {"Radiator"}, {"Dryer"}, {"Heater", "LP heater", "HP heater", "Air-pre heater"},
  {"Economizer"}, {"Ejector"}, {"Evaporator"}, {"U tube bundle", "Tube bundle"}, {"Cooling coil"},
  {"Tank"}, {"Vessels", "Vessel"}
 };
 private static final String[] ORIGINAL_QUERIES = {"Heat exchanger","Tube bundle","Retubing","Condenser",
   "Oil cooler","Sample cooler","SWAS cooler","Pressure vessel","Economizer","Air preheater","LP heater","HP heater"};
 private static final String[] OTHER_MATCHES = {"hydrojet","shell and tube","tubesheet","tube sheet","reboiler",
   "fin tube","finned tube","intercooler","aftercooler","vaporizer","expansion bellow","FRP cooling tower",
   "air receiver","industrial cooler","storage tank","process tank","flue gas cooler","industrial blender","industrial reactor","heat recovery","steam coil","retubing","economiser"};
 private static final Pattern HOUSEHOLD = Pattern.compile("\\b(?:(?:room|water|space|fan|electric|hand|laboratory) heaters?|(?:drinking|domestic) water coolers?|hair drye?rs?|foot massagers?|gas stoves?|hot plates?|heat (?:shrink|guns?))\\b");
 private static final Map<String,Pattern> TERMS = new LinkedHashMap<>();

 static {
  for (String query : queries()) addTerm(query);
  for (String alias : OTHER_MATCHES) addTerm(alias);
 }

 public static String[] queries() {
  LinkedHashSet<String> queries = new LinkedHashSet<>(Arrays.asList(ORIGINAL_QUERIES));
  for (String[] family : FAMILIES) queries.addAll(Arrays.asList(family));
  return queries.toArray(new String[0]);
 }

 private static void addTerm(String label) {
  String words = normalize(label);
  if (words.endsWith("s")) words = words.substring(0,words.length()-1);
  String expression = "\\b"+Pattern.quote(words)+"s?\\b";
  TERMS.putIfAbsent(words, Pattern.compile(expression));
 }

 private static String normalize(String text) {
  return text.toLowerCase(Locale.ROOT).replace("&"," and ").replaceAll("[^a-z0-9]+"," ").trim()
      .replace("heat exchanger","heatexchanger").replace("vent condenser","ventcondenser")
      .replace("aircooler","air cooler").replace("fafan","fa fan").replace("air pre heater","air preheater")
      .replaceAll("\\blub(?:e|ricating)? oil\\b","lub oil").replace("re tubing","retubing");
 }

 public static List<String> matchedTerms(String text) {
  String words=HOUSEHOLD.matcher(normalize(text)).replaceAll(" ");
  List<String> found=new ArrayList<>();
  for (Map.Entry<String,Pattern> term : TERMS.entrySet())
   if (term.getValue().matcher(words).find()) found.add(term.getKey());
  return found;
 }

 public static boolean matches(String text) {
  String words=HOUSEHOLD.matcher(normalize(text)).replaceAll(" ");
  for (Pattern term : TERMS.values()) if (term.matcher(words).find()) return true;
  return false;
 }

 private static final Pattern GENERIC=Pattern.compile("cooler|dryer|heater|tank|vessel|water cooler|chiller|radiator|ejector");

 static String workCategory(String title) {
  String words=normalize(title);
  if (words.matches(".*(retub|refurbish|overhaul|hydrojet|(?:cleaning|repair|maintenance) of heatexchanger).*"))
   return "Refurbishment / service";
  if (words.matches(".*(tube bundle|tubesheet|tube sheet).*")) return "Tube bundle / components";
  for (String term : matchedTerms(title))
   if (!GENERIC.matcher(term).matches()) return "Equipment manufacturing";
  return "Other equipment / manual review";
 }

 public static String list() {
  List<String> groups=new ArrayList<>();
  for (String[] family : FAMILIES) groups.add(String.join(", ",family));
  return String.join("\n\n",groups);
 }
}
