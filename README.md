# Tender Radar for Android

Tender Radar searches ongoing public GeM bids for industrial fabrication work. The catalogue covers heat exchangers, condensers, coolers, heaters, tube bundles, coils, tanks and vessels. The GeM scanner, saved tenders and Word reports work on the phone. AI document review uses an optional local OmniRoute gateway.

## Find and track a tender

1. Tap **Find tenders** to search GeM with the equipment catalogue. Each confirmed page saves its bids and scan position together. You can switch apps during the scan. The notification shows the current category and offers **Stop**.
2. If a scan is interrupted, tap **Resume scanning**. The scanner replays the unfinished category from page one and merges bids by their GeM number. The completion message reports how many categories reached the 25-page limit. An unavailable portal leaves a reason and a recovery position.
3. Open a matching tender to inspect its buyer, public documents and closing time. Deadlines use Indian Standard Time. Matches with a missing or date-only closing time are available for manual review.
4. Add a bid to the shortlist and track it as Shortlisted, Pending, Quoted, Won or Lost. Tender management retains the active shortlist across launches. Its history also lets you recover previously archived tenders.
5. In **Tender management**, open a Word report with a compatible viewer or export a copy through the Android document picker.

## Review a PDF

Configure the gateway and model in **AI settings**. The reviewer checks public attachments against the selected bid. For a document you have downloaded, use **Import PDF for this bid**. A PDF that cites another bid needs manual inspection. An imported annexure without a bid number requires your confirmation. Image-only PDFs require OCR outside this release.

A saved assessment includes its source, PDF fingerprint, model and the excerpt sent for review. Its score is derived from the verdict. Check the actual buyer documents before preparing a quotation.

## Install or build

For an update to a release-signed installation, use the APK from the **TenderRadar-signed-release-apk** artifact in GitHub Actions. Extract the ZIP and install over the existing app to retain local records. The debug artifact uses a separate signing identity.

Build prerequisites, test commands and gateway settings are in [PROJECT_SETUP.md](PROJECT_SETUP.md). The active portal is [GeM Bid Listing](https://bidplus.gem.gov.in/all-bids).
