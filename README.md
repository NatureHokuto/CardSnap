# CardSnap Android app

A native Android Studio starter project for scanning English and Japanese business cards.

## Included
- Camera preview and photo capture using CameraX
- On-device ML Kit OCR for Latin and Japanese scripts
- Basic suggestions for name, organisation, title, telephone, email, website and address
- Editable fields before saving
- Opens Android Contacts with the details pre-filled for confirmation
- No app account or cloud backend

## Build and install
1. Install Android Studio on a computer.
2. Open this `CardSnap` folder in Android Studio.
3. Allow Gradle to sync and install Android SDK Platform 35 if prompted.
4. Connect the Xiaomi Redmi Note 13 with USB debugging enabled, or use an emulator.
5. Press **Run** in Android Studio and grant camera permission.

This is source code, not a pre-built APK. Android Studio builds the installable app.

## Notes
- OCR is not perfect. Review all fields before saving.
- Saving hands details to Android Contacts for confirmation. It does not silently write to the address book.
- Website and additional text are placed in Notes because the standard contact-insert intent has limited custom-field support.
- This first version recognises Latin and Japanese scripts. Recognition of other scripts is not guaranteed.
- Production enhancements could include card-image storage, duplicate detection, multi-number support, structured addresses and export.
