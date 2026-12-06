# ByteForge VPN Usage — Android

A lightweight native Android app that opens the existing ByteForge VPN usage checker inside Android WebView.

## Features
- Opens the original service: https://vpndatausage.electrohub.lk/usage
- Keeps the original VPN-link input and usage-check flow.
- Uses the website's own backend; no separate database is added.
- Includes page-load progress, Android back navigation, and a custom launcher icon.
- Does not store or transmit VPN links to a separate service.

## Build a test APK with GitHub Actions
1. Open the repository's **Actions** tab.
2. Choose **Build Android APK**.
3. Select **Run workflow** on the `main` branch.
4. Open the completed workflow run.
5. Download the `byteforge-vpn-usage-debug-apk` artifact.
6. Extract the downloaded ZIP and install `app-debug.apk` on your Android phone.

The workflow creates a debug APK for device testing. It is not a Play Store release-signed APK.

## Important
This app embeds the existing website and does not modify its server or backend. Test the VPN-link submission and usage result on a real Android device before relying on it. Only use VPN links you are authorized to check, and treat subscription links as secrets.
