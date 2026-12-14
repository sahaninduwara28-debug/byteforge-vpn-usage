# RashX Usage — Android

Android companion app for the official RashX Usage website:

https://usage.rashx.online/

## Features
- Existing RashX website runs inside a WebView with cookies and login session support.
- Lite Mode to reduce background video, CSS animations and visual effects.
- Local subscription manager: encrypted HTTPS subscription URLs, folders, favourites, search, QR scanner and masked URL previews.
- Insert a saved subscription into the RashX subscription field without automatically submitting the usage check.
- PIN and fingerprint/biometric app lock with Immediately / 1 minute / 30 minute auto-lock choices.
- Privacy cover and Android Recents screenshot protection while the app is locked.
- Save up to 200 usage snapshots and review recent activity analytics.
- DNS, TCP and HTTPS/TLS reachability check for saved subscription hosts. This does not prove a VPN tunnel is connected or that the subscription itself is valid.
- Optional one-day and expiry-day reminders. Notification content can be hidden.
- Password-protected encrypted backup and restore for saved subscriptions, folders, expiry dates, favourites and usage history.
- HTTP 429 and website-rendered access-block detection, plus a client-side double-tap guard.
- Offline error screen, reload, website file upload and download support.
- About RashX information screen.

## Privacy and security
- Subscription URLs are credentials. Treat them like passwords.
- Subscription URLs are encrypted locally with AES-256-GCM using a RashX-specific Android Keystore key.
- The saved-list preview hides the URL path and token.
- Usage history saves visible usage summaries and the subscription hostname only; it does not save the subscription URL or its token.
- Expiry notifications show a saved display name or a generic reminder; never include a subscription URL.
- Encrypted backups use a separate password-derived AES-GCM key. Keep the backup password safe.

## Build
Open **Actions → Build RashX Usage APK** on the `rashx-usage-app` branch. Download the `rashx-usage-apk` artifact from a successful workflow. APK signing verification checks that the build used the persistent RashX debug key.

This is a debug APK for personal device testing, not a Play Store release-signed build.

## Testing notes
The public website could not be fetched by the build environment. Confirm login, subscription field matching, usage figures, QR scanning, backup/restore, biometric unlock and reminders on a physical Android device. Rate-limit detection is best-effort and cannot remove or bypass a server-side IP restriction.
