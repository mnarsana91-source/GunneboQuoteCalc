# Gunnebo QuoteCalc (DiscountCalc v2.0)

Android app for **Gunnebo India Private Limited** & **Steelage** sales quoting, discount/GST calculations, price list lookup, and unit conversion.

## Download APK Directly
Open the **Releases** tab on the right side of this repository and tap the latest `.apk` file to download and install directly on your Android phone (no ZIP extraction needed).
You can also download builds from **Actions → Build DiscountCalc APK → Artifacts**.

## What's New in v2.0
- **Corporate Blue & White Theme** matching Gunnebo & Steelage branding (light & dark mode).
- **Gunnebo "G" & Steelage Shield Logos** across the launcher icon, app header, drawer, letterhead card, PDF header, watermark, signatory seal, and footer.
- **Smooth UI Animations**: directional screen transitions, animated top bar title, animated dropdowns & product previews, bouncy tactile calculator keypad, animated grand total counters, inline edit transitions, and list item animations.
- **Full-Page A4 Blue & White PDF Quotation**:
  - Covers the entire A4 page (`595×842 pt`) edge-to-edge with corporate blue gradient header, cyan accents, outer frame, subtle watermark, and full-width bottom footer (`Page X of Y`).
  - Wrapped product descriptions, right-aligned INR formatting, and extended table frame so even 1–2 item quotes fill the whole page professionally.
  - Amount in **Indian Rupees Words** (Lakhs / Crores), Gunnebo & Steelage trust strip, Commercial Terms & Conditions, Authorized Signatory box with "G" seal, and Customer Acceptance box.
  - New **Preview PDF** button alongside **Share PDF** and **Text** share.
  - Preserves confidentiality: internal Discount % and Unit Basic are never shown on generated quotes.

## Tech Stack
- Kotlin `2.0.20` · Jetpack Compose (BOM `2024.09.00`) · Material 3
- AGP `8.5.2` · Gradle `8.8` · JDK `17`
- `compileSdk = 34` · `targetSdk = 34` · `minSdk = 26`

## Automatic Signed Builds (Optional)
To let future APK updates install over an existing signed release without uninstalling, add these repository secrets under **Settings → Secrets and variables → Actions**:
- `KEYSTORE_BASE64`
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

Without those secrets, GitHub Actions automatically builds and publishes a Debug APK.
