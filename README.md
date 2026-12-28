# Financial Tracker — for everyone

Free Android app to track bills, income, expenses and todos. Works offline,
starts empty for every user — add your own entries.

## Download APK

Download **FinancialTracker.apk** from this repository's **Releases** page
(right side of the repo home page → Releases → latest version → Assets).
Install it on Android (allow "Install unknown apps" when asked).

Current version: **v2.1** · Package: `com.financialtracker.app` · Android 8.0+
APK SHA-256: `7801a51d7bf188f83119f80d6cf16b7633271d5b976733970f8ea04f1754e572`

## Features

- Dashboard, Bills, Income, Expenses, Todo list, Monthly view
- Slide-in sidebar, animated touch UI
- 9 colour themes to choose: Emerald, Ocean Blue, Royal Purple, Sunset
  Orange, Rose Pink, Gold, Dark Black, Light White, animated Rainbow
- FT logo background watermark
- Live updates: optional notification access detects bill notices on-device
  and queues them for Accept/Dismiss. Nothing is changed automatically,
  OTPs and personal chats are ignored, no data leaves the phone.
- CRED / Google Pay / PhonePe shortcuts (open the official apps;
  transactions don't auto-sync). The app never asks for UPI PINs,
  passwords or card details.
- Data stored on-device only.

## Build from source

Source is in `web/` (single-file UI) and `android/` (WebView wrapper +
notification listener). Build with JDK 17 + Android SDK 34:

```bash
./build-apk.sh
```

## Screenshots

See the `screenshots/` folder.

© Copyrights @ dheerajbaskaran.
