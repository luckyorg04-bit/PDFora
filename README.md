# PDFora

PDFora is an Android document workspace branded for Ghost Group of Industries, based on the open-source Artefact project.

## App identity

- App name: PDFora
- Android application ID: com.ghostgroup.pdfora
- Minimum Android version: Android 10 (API 29)
- UI: Kotlin + Jetpack Compose
- Document engine: Rust / UniFFI
- Processing: on-device; PDFora does not upload user documents to its own server
- Monetization: Google Mobile Ads Next-Gen SDK with UMP consent management

## Included functionality from upstream

PDF reading, search, OCR, annotation, signatures, form filling, page organization, merge, split, compression, password protection, PDF creation/export, Word editing, Excel editing, PowerPoint viewing, image editing, notes, lists, voice memos and quick preview. See UPSTREAM_README.md for the detailed upstream feature and format matrix.

## Advertising setup

The current source uses Google's official test AdMob App ID and adaptive banner test unit. Do not publish with these test IDs. Before production:
1. Create PDFora in the AdMob account.
2. Replace the test App ID in AndroidManifest.xml and PdforaAds.kt.
3. Supply PDFORA_ADMOB_BANNER_ID with PDFora's real banner unit ID. Supply PDFORA_ADMOB_APP_ID with the real App ID. Release builds deliberately fail while either test ID is in use.
4. Configure and publish the relevant privacy messages in AdMob.
5. Review PRIVACY.md, publish it at a public HTTPS URL, and use that URL in Play Console and AdMob.

## Build

The GitHub Actions workflow builds an arm64 debug APK. Open the Actions tab for the latest run and its downloadable artifact. The pinned Rust version and Android NDK are in engine/rust-toolchain.toml and android/app/build.gradle.kts.

## Upstream source and legal notices

Upstream project: https://github.com/crl33/artefact

The upstream README is preserved as UPSTREAM_README.md. Original MIT/Apache license files, NOTICE, attribution records and third-party notices are retained. Do not remove required upstream or dependency notices.

## Release blockers

A verified successful Android build, real AdMob publisher IDs, a public privacy-policy URL, and a release upload keystore are required before a Play Store-ready AAB can be produced. Do not distribute a debug-signed APK as a production release.
