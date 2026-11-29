# ElijahDelivery

Android delivery application built with Kotlin and Jetpack Compose.

## Support contact

- WhatsApp/SMS: **0732884216**

After saving an order, users can:
- Open the SMS app with the entered customer number and order summary prefilled.
- Open WhatsApp with the fixed ElijahDelivery support number `0732884216` and the order summary prefilled.

Apps open only after the user chooses an action. The app does not send messages automatically.

## Firebase setup

1. Create a Firebase project and register the Android app as `com.elijahdelivery.app`.
2. Place `app/google-services.json` in the app directory.
3. Enable **Authentication → Anonymous**.
4. Create Cloud Firestore and publish `firestore.rules`.

## Build

- Android Studio with Android SDK 35
- JDK 17
