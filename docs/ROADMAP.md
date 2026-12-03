# Tender Radar coverage

The Android launcher searches the public GeM Bid Listing across the supplied equipment catalogue. It saves progress, reports partial category coverage, tracks the active shortlist, and supports PDF review and Word export. See the [user guide](../README.md) for current behavior.

## Outstanding coverage and validation

- CPPP, IREPS, state and PSU portals each require a separate adapter and tests against their own listing and document formats.
- Image-only tender PDFs require an OCR implementation before in-app review.
- Test long-running scans under phone-specific battery management, compare scrolling frame times with a large collection on the same handset, and periodically verify the GeM listing against the parser fixtures.
