# Gunnebo QuoteCalc (DiscountCalc v2.2)

Android app for **Gunnebo India Private Limited**, **Steelage**, and **Chubbsafes** sales quoting, discount/GST calculations, price list lookup, and unit conversion.

## Download APK Directly
Open the **Releases** tab on the right side of this repository and tap the latest `.apk` file to download and install directly on your Android phone (no ZIP extraction needed).
> **Tip:** If Android says *"App not installed / package conflicts"*, uninstall the previous debug APK first before installing the new one (until signing secrets are configured in GitHub Secrets, each Actions run signs with a fresh debug key).

## What's New in v2.2
- **Fixed Double-GST Bug in Discount & GST**: When **Inclusive (MRP)** is selected and you tap a GST slab (e.g. `18%`), the app now **extracts the included GST breakup** (`Basic = Inclusive ÷ (1 + GST%)`) instead of adding GST a second time on top. Clear labels (`GST Included` / `Excl. GST (Basic)`) make the tax breakup unmistakable.
- **Official Brand Logos Hardened in Quotation PDF**: Unscaled `ARGB_8888` white-composited **Gunnebo "G."** (`#0090D4`) and **Steelage / Chubbsafes ("Trusted the world over.")** bitmaps plus a pre-blended watermark bitmap ensure identical crisp rendering across all Android PDF viewers.
- **Fresh PDF Filenames**: Generated PDFs include a timestamp suffix so Android PDF viewers never display an older cached quotation.
- **Clean White-First Theme & Animations**: Predominantly white UI & A4 PDF layout with restrained official Gunnebo/Steelage blue accents, smooth screen transitions, bouncy calculator keypad, animated counters, and full-page A4 quotation layout.

## Tech Stack
- Kotlin `2.0.20` · Jetpack Compose (BOM `2024.09.00`) · Material 3
- AGP `8.5.2` · Gradle `8.8` · JDK `17`
- `compileSdk = 34` · `targetSdk = 34` · `minSdk = 26`
