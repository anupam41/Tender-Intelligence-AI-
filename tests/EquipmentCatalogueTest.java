package com.tenderintelligence.ai;

public class EquipmentCatalogueTest {
 public static void main(String[] args) {
  String[] supplied = {
   "HeatExchanger",
   "Condenser",
   "Ventcondenser",
   "AC condensers",
   "Surface Condenser",
   "Gland steam Condenser",
   "Cooler",
   "Air-Fin-Fan cooler",
   "MOT cooler",
   "Turbine oil cooler",
   "Turbine air cooler",
   "Inter Stage Cooler",
   "Inter Cooler",
   "After cooler",
   "SWAS Cooler",
   "BFP Lub oil cooler",
   "Working oil cooler",
   "Oil cooler",
   "Stator water cooler",
   "Generator AirCooler",
   "Stator air cooler",
   "Seal Oil cooler",
   "Generator air cooler",
   "Gas cooler",
   "Guide bearing & Thrust bearing oil cooler",
   "Furnace Oil cooler",
   "Gland steam cooler",
   "Sampling cooler",
   "Voith cooler",
   "Vacuum pump water cooler",
   "Water cooler",
   "ID-FD-PA-FAFan Air&Oil cooler",
   "Chiller",
   "Radiator",
   "Dryer",
   "Heater",
   "LP heater",
   "HP heater",
   "Air-pre heater",
   "Economizer",
   "Ejector",
   "Evaporator",
   "“U” Tube bundle",
   "Cooling coil",
   "Tank",
   "Vessels"
  };
  for (String term : supplied) {
   if (!EquipmentKeywords.matches("Supply of "+term)) throw new AssertionError(term);
  }
  for (String excluded : new String[]{"drinking water cooler", "room heater", "civil work for tankers"}) {
   if (EquipmentKeywords.matches(excluded)) throw new AssertionError(excluded);
  }
  if (!EquipmentKeywords.matches("Drinking water cooler and SWAS cooler")) throw new AssertionError("Mixed lot");
 }
}
