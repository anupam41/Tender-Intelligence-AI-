package com.tenderintelligence.ai;

import androidx.room.Entity;
import androidx.room.PrimaryKey;
import androidx.annotation.NonNull;

@Entity(tableName = "shortlisted_tenders")
public class TenderEntity {
 @PrimaryKey
 @NonNull
 private String bidId = "";
 private String title = "";
 private String snippet = "";
 private String deadline = "";
 private String deadlineStatus = "";
 private String source = "";
 private String verification = "";
 private String url = "";
 private String verdict = "";
 private int score;
 private String text = "";
 private long savedAt;

 @NonNull
 public String getBidId() { return bidId; }
 public void setBidId(@NonNull String bidId) { this.bidId = bidId; }

 public String getTitle() { return title; }
 public void setTitle(String title) { this.title = title; }

 public String getSnippet() { return snippet; }
 public void setSnippet(String snippet) { this.snippet = snippet; }

 public String getDeadline() { return deadline; }
 public void setDeadline(String deadline) { this.deadline = deadline; }

 public String getDeadlineStatus() { return deadlineStatus; }
 public void setDeadlineStatus(String deadlineStatus) { this.deadlineStatus = deadlineStatus; }

 public String getSource() { return source; }
 public void setSource(String source) { this.source = source; }

 public String getVerification() { return verification; }
 public void setVerification(String verification) { this.verification = verification; }

 public String getUrl() { return url; }
 public void setUrl(String url) { this.url = url; }

 public String getVerdict() { return verdict; }
 public void setVerdict(String verdict) { this.verdict = verdict; }

 public int getScore() { return score; }
 public void setScore(int score) { this.score = score; }

 public String getText() { return text; }
 public void setText(String text) { this.text = text; }

 public long getSavedAt() { return savedAt; }
 public void setSavedAt(long savedAt) { this.savedAt = savedAt; }
}
