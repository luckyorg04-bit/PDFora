# PDFora

PDFora is the Ghost Group-branded Android document workspace based on the open-source Artefact project.

## Project status
This repository is the source-import and rebranding workspace. The first milestone is to reproduce the upstream Android build before changing application identity, UI assets, network permissions, consent and AdMob integration.

## Planned application identity
- App name: PDFora
- Android application ID: com.ghostgroup.pdfora
- Monetization: Google AdMob (to be integrated after build and policy review)
- Document processing: on-device by default; no document uploads without explicit user action.

## Upstream source and notices
Upstream project: https://github.com/crl33/artefact
The upstream README is preserved as [UPSTREAM_README.md](UPSTREAM_README.md). Original MIT/Apache license files, NOTICE, attribution records and third-party notices are retained. Do not remove or alter required upstream and dependency notices.

## Build
See [UPSTREAM_README.md](UPSTREAM_README.md) for the upstream build requirements and commands. The project requires Android Studio/JDK 17+, Android SDK 36, the pinned Android NDK and Rust/cargo-ndk toolchain.

## Rebranding policy
PDFora branding must not remove upstream copyright notices or imply ownership of third-party components. AdMob, privacy disclosures and consent must be implemented and tested before production release.
