# Meishi Reader Android app

A native Android Studio project for scanning English and Japanese business cards with AI and on-device OCR.

## Included
- Camera preview and document scanning using Google ML Kit Document Scanner
- On-device OCR for Latin and Japanese scripts
- AI-powered card extraction (Gemini, OpenAI, Claude)
- Editable fields before saving
- Direct Google/Phone Contacts sync
- Local-first privacy with no cloud backend required

## Build and install
1. Install Android Studio on a computer.
2. Open this project folder in Android Studio.
3. Allow Gradle to sync and install Android SDK Platform 35 if prompted.
4. Connect an Android device with USB debugging enabled, or use an emulator.
5. Press **Run** in Android Studio and grant camera permission.

## Notes
- OCR is highly accurate, but always review extracted fields before syncing.
- Direct contact sync adds details to your selected Google or phone contact account.
