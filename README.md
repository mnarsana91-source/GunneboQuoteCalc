# Gunnebo QuoteCalc (DiscountCalc v2.1)

Android app for **Gunnebo India Private Limited**, **Steelage**, and **Chubbsafes** sales quoting, discount/GST calculations, price list lookup, and unit conversion.

## Download APK Directly
Open the **Releases** tab on the right side of this repository and tap the latest `.apk` file to download and install directly on your Android phone (no ZIP extraction needed).
You can also download builds from **Actions → Build DiscountCalc APK → Artifacts**.

## What's New in v2.1
- **Official Brand Logos**: Uses the official **Gunnebo "G."** logo (`#0090D4`) and **Steelage / Chubbsafes ("Trusted the world over.")** logo across the launcher icon, app bar, drawer, letterhead card, PDF header, watermark, signatory box, and footer.
- **Clean White-First Theme**: Predominantly crisp white UI and quotation layout with restrained official Gunnebo (`#0090D4`) & Steelage (`#05528A`) blue accents (light & dark mode supported).
- **Smooth UI Animations**: directional screen transitions, animated top bar title, animated dropdowns & product previews, bouncy tactile calculator keypad, animated grand total counters, inline edit transitions, and list item animations.
- **Full-Page A4 White & Blue PDF Quotation**:
  - Covers the entire A4 page (`595×842 pt`) edge-to-edge with crisp white letterhead, thin official blue top bar, outer frame, subtle `"G."` watermark, and slim footer (`Page X of Y`).
  - Wrapped product descriptions, right-aligned INR formatting, and clean ruled guide rows so even 1–2 item quotes fill the whole page cleanly.
  - Amount in **Indian Rupees Words** (Lakhs / Crores), trust strip, Commercial Terms & Conditions, Authorized Signatory box with official `"G."` logo, and Customer Acceptance box.
  - **Preview PDF** button alongside **Share PDF** and **Text** share.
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
