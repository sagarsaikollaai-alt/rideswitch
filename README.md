# RideSwitch (test version)

One Android app for passengers. Enter a trip once, see Uber and Ola on their own web pages, and move to the other one when no captain accepts.

It does not read, change or fill in those pages, collect prices, or store logins. Uber's published API rules forbid comparing its prices with competitors, so any price table needs permission first. Read both companies' website terms before a public launch.

## Build

`./build.sh ANDROID_JAR KEYSTORE`, with `android.jar` from the Android 34 SDK. On Ubuntu: `apt install aapt apksigner zipalign dalvik-exchange` and a JDK. The test key is not in this repository. A build signed with another key cannot update an installed app; uninstall first.

## Tests

- `test/LogicTest.java`: links, blocked addresses, timer. Plain Java.
- `test/device`: presses through the app on a phone or emulator. Build it with `test/device/build.sh`, install both APKs, then run
  `adb shell am instrument -w app.rideswitch.trial.test/app.rideswitch.trial.DeviceTest`. It clears saved results.

## Trip links

- Uber: `m.uber.com/?action=setPickup&pickup[...]&dropoff[...]`. The live site keeps the trip, then asks for sign-in. Not checked after sign-in.
- Ola: `book.olacabs.com/?lat&lng&drop_lat&drop_lng`. The live site filled in both ends. Ola's docs also ask affiliates for a `utm_source` token, which this version does not have.
