# VEYRA Android

Initial Android prototype for the VEYRA digital wallet concept.

## Current scope
- Android-native Jetpack Compose UI
- Demo wallet dashboard and demo balance
- Demo transaction history
- Demo send-money interaction (no transfer occurs)
- Profile placeholder
- GitHub Actions workflow to build a debug APK

## Important
This is a non-production prototype. It does not connect to a bank, MFS, PSP, payment gateway, or real-money ledger. Do not use it to collect, store, or transfer customer funds. Real-money functionality requires an approved regulated structure, partner contracts, security review, and applicable regulatory permissions.

## Build
Run `gradle assembleDebug` with JDK 17 and Android SDK installed, or use the included GitHub Actions workflow.


## CI verification
The GitHub Actions workflow installs Android SDK packages explicitly, builds the debug APK, verifies the output file, and uploads it as a workflow artifact.
