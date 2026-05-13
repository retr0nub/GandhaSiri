# GandhaSiri - Sandalwood Farmer's Guard

GandhaSiri is a Kotlin Android application for sandalwood farmers to register trees, store ownership evidence, track growth, GPS-tag trees, estimate maturity, and trigger security alerts.

## Tech Stack

- Kotlin
- Android Studio
- XML layouts
- Room Database
- RecyclerView
- MPAndroidChart
- FusedLocationProviderClient
- NotificationCompat
- Material Design 3

## Features

- Register sandalwood trees with automatically generated unique Tree IDs.
- Store tree age, breadth, GPS latitude/longitude, and photo path in Room Database.
- Capture photos through a camera Intent when a camera app is available.
- Select an image when running on an emulator without a camera app.
- Auto-generate a sample tree image if no photo is available, so demo testing is not blocked.
- Show all registered trees in a RecyclerView dashboard.
- Display tree photo, ID, breadth, maturity status, and GPS status on each tree card.
- Share an ownership-style tree record with Tree ID, age, breadth, maturity status, GPS map link, and photo path.
- Visualize breadth growth using MPAndroidChart LineChart.
- Calculate maturity as Young Tree, Growing Well, or Mature Tree.
- Send a high-priority panic alert notification.
- Request runtime permissions for location, camera, and Android 13+ notifications.

## Maturity Logic

- Age >= 15 and breadth >= 20 cm: Mature Tree
- Age >= 10: Growing Well
- Otherwise: Young Tree

## Build

Open this folder in Android Studio:

```text
C:\Users\vitta\OneDrive\Documents\New project
```

Then run:

```text
Build > Build Bundle(s) / APK(s) > Build APK(s)
```

The debug APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Notes For Emulator Testing

Some Android emulators do not include a camera app or gallery media. GandhaSiri handles this by allowing image selection and by creating a sample tree image when saving a tree without a photo.
