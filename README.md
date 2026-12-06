# ByteForge VPN Usage — Android

Native Android WebView app for the existing ByteForge VPN usage checker.

## Features
- Opens the original ByteForge VPN usage checker.
- Saved Links manager for VLESS and Trojan links.
- Saved links are encrypted locally with AES-256-GCM using an Android Keystore key.
- System-bar insets are applied so the Android notification/status bar and gesture bar do not cover app controls.
- About Us section includes founder/developer and contact links.
- Android back navigation and page-load progress indicator.

## About
Founder & Developer: Sahan Induwara  
Email: sahaninduwara28@gmail.com  
Facebook Page: https://www.facebook.com/share/1SQP3DHATm/

## Build
Run the **Build Android APK** workflow from the Actions tab, then download the `byteforge-vpn-usage-debug-apk` artifact.

This is a debug APK for device testing, not a Play Store release-signed APK.

## Security
VLESS/Trojan subscription links contain credentials. Keep them private. The Saved Links vault is local to the device and encrypted with Android Keystore; uninstalling the app or clearing app data can remove saved links.

## v2.0.2 security update
- PIN-protected installations show a full-screen lock cover before loading the VPN dashboard.
- The cover is shown when leaving the app, and the Android Recents preview is protected with FLAG_SECURE.
- Biometric or PIN authentication is required according to the selected Immediately / 1 minute / 30 minutes policy, including after a process restart.
- Approved system screens such as the QR scanner and Android file picker temporarily use the privacy cover without forcing a new unlock when returning.
- Expiry reminders are cancelled before new expiry alarms are scheduled, preventing stale alerts after a date change.
