# Meishi Reader Pro: Google Play Promo Code Guide

This document explains how to set up the Pro in-app product in Google Play Console, generate one-time-use promo codes, send them to recipients, and how users redeem them to unlock **Meishi Reader Pro**.

---

## 1. How to Create the In-App Product in Google Play Console

1. Log in to the [Google Play Console](https://play.google.com/console).
2. Select **Meishi Reader** (`jp.meishireader.app`).
3. In the left navigation menu, go to **Monetize** > **Products** > **In-app products**.
4. Click **Create product**.
5. Configure the product details:
   - **Product ID**: `meishi_reader_pro` *(Must match `PRO_PRODUCT_ID` in `ProBillingRules.kt` exactly)*
   - **Name**: `Meishi Reader Pro`
   - **Description**: `Unlocks all Pro features including batch card scanning, full business QR profiles, Google Contacts direct sync, and multi-model AI extractions.`
6. Set the default price (e.g. `$4.99` / `¥800`).
7. Click **Save**, then click **Activate** to publish the product.

---

## 2. How to Generate One-Time Promo Codes in Play Console

Google Play allows developers to issue up to **500 one-time-use promo codes per calendar quarter** for in-app products.

1. In Play Console, go to **Monetize** > **Products** > **Promo codes**.
2. Click **Create promo code**.
3. Fill in the promotion details:
   - **Promotion name**: e.g., `IGES Member Pro License Q1`
   - **Start date & time**: Set start date
   - **End date & time**: Set expiration date (up to 1 year max)
   - **Promotion type**: Select **One-time use promo codes**
   - **Product**: Select `meishi_reader_pro`
   - **Number of promo codes**: Enter the count (e.g. `50`)
4. Click **Save**.
5. Once created, click **Download promo codes** to download a `.csv` file containing the unique alphanumeric promo codes.

---

## 3. How to Send a Code to a Recipient

Each promo code in the CSV can only be redeemed **once** by **one Google account**.

1. Open the downloaded CSV file.
2. Pick an unused promo code line (e.g. `ABC123XYZ456`).
3. Send an email to the recipient with instructions:

> **Subject**: Your Meishi Reader Pro License Code
> 
> Dear Recipient,
> 
> You have been granted a free lifetime license for **Meishi Reader Pro**.
> 
> **Your Unique Promo Code**: `ABC123XYZ456`
> 
> **How to Redeem**:
> 1. Open this link on your Android device: https://play.google.com/redeem?code=ABC123XYZ456
> 2. Confirm redemption in Google Play.
> 3. Open Meishi Reader — all Pro features will be unlocked automatically!
> 
> Alternatively, in Meishi Reader, tap **PRO** > **Use Code (Redeem in Google Play)**.

---

## 4. How a User Redeems the Promo Code

Users can redeem their promo code in any of three ways:

1. **Direct Link**: Tapping `https://play.google.com/redeem?code=YOUR_CODE` in their email automatically opens Google Play with the code pre-filled.
2. **In-App "Use Code" Option**: In Meishi Reader, opening the Pro dialog and tapping **Option 2: Use Promo Code** opens `https://play.google.com/redeem`.
3. **Google Play Store App**: Opening Google Play Store > Profile icon > **Payments & subscriptions** > **Redeem code**, entering the code, and tapping **Redeem**.

Once redeemed, Google Play grants the `meishi_reader_pro` purchase entitlement to the user's Google account. When Meishi Reader opens or resumes, `ProAuthManager.queryPurchases()` detects the verified purchase and permanently unlocks Pro features.

---

## 5. How to Test with License Testers

To test purchases and promo codes without incurring real charges:

1. In Play Console, go to **Setup** > **License testing**.
2. Add your testing Google account email address to the **License testers** list.
3. Set **License response** to `RESPOND_NORMALLY`.
4. Upload the app APK/AAB to an **Internal testing** or **Closed testing** track.
5. On the test device, log in with the License Tester Google account.
6. Purchases will present a test payment window ("Test card, always approves") and promo codes will redeem instantly for testing.
