# VEYRA Android

Android account app prototype for the VEYRA brand.

## Current Android features
- Firebase Authentication email/password registration and sign-in
- Email verification message and verification status check
- Password reset email
- Encrypted local five-digit app PIN
- Signed-in account screen with wallet status clearly marked as not activated

## Important limitations
This app does not hold money, show a real balance, or send/receive funds. Firebase email verification uses a verification link, not a numeric OTP. Enable Email/Password sign-in and the email verification template in Firebase Console for project `veyra-81553`. Configure the authorized domains and review Firebase security settings before public release.

Real-money services require regulated partners, compliance/KYC operations, security and privacy review, and applicable approvals. Do not represent this prototype as a licensed wallet or financial service.

## Build
GitHub Actions builds a debug APK with JDK 17 and Android SDK 35. The Firebase Android configuration is stored at `app/google-services.json`.
