# chatapps

A simple GPT chat app for Android (Kotlin + Jetpack Compose) and iOS (Swift + SwiftUI).

## Android (`AndroidApp/`)
1. Copy `local.properties.example` to `local.properties` and add your OpenAI key.
2. Build: `gradlew assembleDebug` (or open the folder in Android Studio).
3. APK: `app/build/outputs/apk/debug/app-debug.apk`

## iOS (`iOSApp/`) - needs a Mac with Xcode
1. Copy `ChatBot/Secrets.example.swift` to `ChatBot/Secrets.swift` and uncomment it with your key.
2. `brew install xcodegen && xcodegen` to create the Xcode project.
3. Open `ChatBot.xcodeproj` and run.
