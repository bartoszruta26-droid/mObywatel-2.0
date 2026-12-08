<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: CC0-1.0 -->

# Historical PR reconciliation — 2026-12-08

Inspected main commit `e59be39f02b8fbe2fb31fc86ab546c9a5b4933a0`. These dispositions record source inspection, not a byte-identical or exhaustive audit. No application source or binary is modified by this record.

| Source PR | Evidence on main | Disposition |
|---|---|---|
| #148 | PaymentLedgerScreen CSV parser, bounded read, preview confirmation, NBP chart; BankStatementNbpValuatorTest historical date and missing rate cases | Core functionality present; no whole-branch merge |
| #153 | FinancialChartAnalyticsPanel, currencyBidAskHistory, Pine Script export and FinancialChartAnalyticsTest | Core functionality present |
| #162 | PairChartViewport future extent, RegressionPlotGeometry.forecastSegment and fitRange, one-finger pan in PriceHistoryChartCard, three historical tests in PairChartInteractionTest | Core functionality and three regression cases present |
| #207–209 | PdfPageCoordinateMapper, DocumentQuadrilateral, PdfNativeLayerExtractor currentImageCorners, seven historical regression cases in PdfPageCoordinateMapperTest | Core functionality present; preserve current provenance |
| #58 | DocumentMimeTypesTest and PdfPreviewSizingTest, historical cases retained | Equivalent coverage inspected |
| #87 | commonsChecksumMatches and persisted download retry; resumeSkipsOnlyAssetsWithMatchingSha256 | Inspected checksum/retry functionality present; other historical UI hunks still require review |
| #122 | failedVerificationQueue and VERIFY_RETRY_START | Retry mechanism present |
| #176 | OcrAndBarcodeComponents.kt provides OcrRoundAction, LoyaltyGeneratedCodes and generateLoyaltyCodeBitmap | Component extraction present |
| #13 | ImportedDocumentStoreTest, DocumentsScreenTest, DocxTextExtractorTest and ImagePreviewSizingTest exist with historical coverage; old MainActivityNavigationTest and HomeScreenTest paths absent | Partial: compare equivalent current navigation tests rather than restoring obsolete assertions |
| #76 | ForeignPrescriptionTest contains current date-input and Polish-label coverage; old date-input expectations differ from current behavior | Partial: historical multipage regression and current behavior require separate review |

Remaining historical branches are not certified complete. Do not equate closed PR count with integrated functionality. Preserve current provenance, authentication, and newer changes. Before final APK delivery, verify remaining applicable deltas, exact main CI and emulator validation, and APK publication for the final commit. This document does not certify the final APK.
