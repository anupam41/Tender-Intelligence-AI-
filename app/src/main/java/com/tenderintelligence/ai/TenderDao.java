package com.tenderintelligence.ai;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import java.util.List;

@Dao
public interface TenderDao {
 @Query("SELECT * FROM shortlisted_tenders ORDER BY savedAt DESC")
 List<TenderEntity> getAll();

 @Query("SELECT * FROM shortlisted_tenders WHERE bidId = :id")
 TenderEntity getById(String id);

 @Insert(onConflict = OnConflictStrategy.REPLACE)
 void insert(TenderEntity tender);

 @Delete
 void delete(TenderEntity tender);

 @Query("DELETE FROM shortlisted_tenders WHERE bidId = :id")
 void deleteById(String id);
}
