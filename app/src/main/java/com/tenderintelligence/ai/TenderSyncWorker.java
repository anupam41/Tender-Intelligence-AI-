package com.tenderintelligence.ai;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

public class TenderSyncWorker extends Worker {
 public TenderSyncWorker(@NonNull Context context, @NonNull WorkerParameters params) {
  super(context, params);
 }

 @NonNull
 @Override
 public Result doWork() {
  try {
   // Periodic background check for tender updates or deadline tracking
   TenderDatabase db = TenderDatabase.getDatabase(getApplicationContext());
   java.util.List<TenderEntity> shortlisted = db.tenderDao().getAll();
   java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US);
   String today = sdf.format(new java.util.Date());

   for (TenderEntity tender : shortlisted) {
    if (tender.getDeadline() != null && !tender.getDeadline().isEmpty()) {
     if (tender.getDeadline().compareTo(today) < 0 && !"EXPIRED".equals(tender.getDeadlineStatus())) {
      tender.setDeadlineStatus("EXPIRED");
      db.tenderDao().insert(tender);
     }
    }
   }
   return Result.success();
  } catch (Exception e) {
   return Result.failure();
  }
 }
}
