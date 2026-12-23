# RideSwitch (test version)

For passengers, on Android (this folder) and iPhone (`ios/`). Enter a trip once, see Uber and Ola on their own web pages, and move to the other one when no captain accepts.

It does not read, change or fill in those pages, collect prices, or store logins. Uber's published API rules forbid comparing its prices with competitors, so any price table needs permission first. Read both companies' website terms before a public launch.

## iPhone

Open `ios/RideSwitch.xcodeproj` in Xcode 16 or newer (iOS 16 and up). SwiftUI, no other libraries. `Core.swift` holds the rules, `Page.swift` the web pages, `Model.swift` the trip and searches, `Look.swift` and `Screens.swift` the design.

- `.github/workflows/ios.yml` builds it on a GitHub Mac, runs `LogicTests` and `UITests`, and keeps the pictures.
- Not yet built on a Mac. So far only the logic checks have run, and the screens were compiled against small stand-ins for Apple's libraries.
- Differences from Android: places come from Apple's map search, and tapped links to another address are reopened inside so that iOS does not hand them to the Uber or Ola app.
- After adding a file, run `ruby ios/project.rb`.

## Android code

- `MainActivity`: the six screens (Home, Choose, Book, Waiting, Switch, My rides) and what each button does.
- `Look`: colours, typeface, buttons and the bottom sheet. `Dial`: the waiting dial.
- `Links`: trip addresses and which links may open. `Wait`: the one-minute timer. Neither uses Android, so both are tested alone.
- `design/rideswitch-ui.png`: the approved design. The typeface is Outfit (SIL Open Font License, in `assets`).

The last trip and the wait times are kept on the phone only. The reminder needs the app open on screen.

## Android build

`./build.sh ANDROID_JAR KEYSTORE`, with `android.jar` from the Android 34 SDK. On Ubuntu: `apt install aapt apksigner zipalign dalvik-exchange` and a JDK. The test key is not in this repository. A build signed with another key cannot update an installed app; uninstall first.

## Android tests

- `test/LogicTest.java`: links, blocked addresses, timer. Plain Java.
- `test/device`: presses through the app on a phone or emulator. Build it with `test/device/build.sh`, install both APKs, then run
  `adb shell am instrument -w app.rideswitch.trial.test/app.rideswitch.trial.DeviceTest`. It clears saved results.

## Trip links

- Uber: `m.uber.com/?action=setPickup&pickup[...]&dropoff[...]`. The live site keeps the trip, then asks for sign-in. Not checked after sign-in.
- Ola: `book.olacabs.com/?lat&lng&drop_lat&drop_lng`. The live site filled in both ends. Ola's docs also ask affiliates for a `utm_source` token, which this version does not have.
