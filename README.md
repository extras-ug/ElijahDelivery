# ElijahDelivery

Android delivery application built with Kotlin and Jetpack Compose. Orders can be saved to Cloud Firestore, and an SMS update can be drafted in the user's messaging app.

## Firebase setup

1. Create a Firebase project and register an Android app with package name `com.elijahdelivery.app`.
2. Download `google-services.json` and place it at `app/google-services.json`. Do not commit this file if your project policy treats Firebase project configuration as private; use your CI's secure file provisioning instead.
3. In Firebase Console, enable **Authentication → Sign-in method → Anonymous**.
4. Create a **Cloud Firestore** database and publish the included `firestore.rules` rules in the Firebase console.
5. Sync/build the Android project. The Google Services Gradle plugin is applied automatically when `google-services.json` exists. Without Firebase configuration the app still builds, but order cloud storage stays disabled.

Orders are saved to the `orders` collection under a Firebase anonymous user ID. Firestore rules let a user create and read only their own orders and disallow client-side updates/deletes. Review and adapt the rules before production deployment. Anonymous accounts are installation-scoped and do not provide a recoverable customer identity.

## SMS behavior

After an order is saved, **Open SMS app with order update** opens the device's messaging app with the entered phone number and order details prefilled. The user must review and tap Send. The app does not request direct SMS permission or send messages silently; carrier charges may apply. For automated business SMS, use a trusted SMS provider through a secured backend or Firebase Cloud Function, never put provider credentials in the Android app.

## Build

- Android Studio with Android SDK 35
- JDK 17
- Internet access for the first dependency download
