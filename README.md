# VEYRA Android

VEYRA is an Android account application prototype. It currently supports account registration and account-management flows. It is not a bank, licensed wallet, or payment service.

## Implemented in the Android app
- Firebase email/password registration and sign-in
- Email verification link delivery and verification status check
- Resend verification email
- Password reset email
- Encrypted local five-digit app unlock PIN
- Dashboard with verified account and wallet-not-activated status
- Activity screen that clearly shows there are no transactions
- Profile display-name update
- Change local app PIN
- Sign out

## Firebase setup
Firebase project: `veyra-81553`

In Firebase Console, enable **Authentication > Sign-in method > Email/Password** and configure the email verification and password reset templates. Firebase email verification uses a link, not a numeric OTP.

The Android app uses the Firebase configuration in `app/google-services.json`. Keep the Firebase project settings and authorized domains reviewed before any public release. Do not commit service-account private keys or other server credentials.

## Security and financial-service limitations
- The five-digit PIN is a local device app-lock PIN stored encrypted with Android Keystore. It is not the Firebase account password and is not a server-side financial authentication factor.
- The current app does not hold money, create a real wallet balance, send or receive funds, process payments, or maintain transaction records.
- A real-money wallet requires a regulated banking/payment partner, appropriate Bangladesh regulatory approvals, KYC/AML processes, secure backend ledger, fraud monitoring, privacy and security review, and independent testing. Do not use this prototype to accept customer funds.
- The backend directory contains an earlier API prototype and is not connected to the current Android app. Do not deploy it as a production financial backend.

## Build
GitHub Actions builds a debug APK with JDK 17 and Android SDK 35. The artifact is published by the Android workflow after a successful build. A debug APK is for testing, not public production distribution.
