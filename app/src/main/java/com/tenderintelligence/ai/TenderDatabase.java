package com.tenderintelligence.ai;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {TenderEntity.class}, version = 1, exportSchema = false)
public abstract class TenderDatabase extends RoomDatabase {
 private static volatile TenderDatabase INSTANCE;

 public abstract TenderDao tenderDao();

 public static TenderDatabase getDatabase(Context context) {
  if (INSTANCE == null) {
   synchronized (TenderDatabase.class) {
    if (INSTANCE == null) {
     INSTANCE = Room.databaseBuilder(context.getApplicationContext(),
       TenderDatabase.class, "tender_database")
       .fallbackToDestructiveMigration()
       .build();
    }
   }
  }
  return INSTANCE;
 }
}
