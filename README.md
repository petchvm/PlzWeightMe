<div align="center">

<img src="assets/icon.png" alt="A bathroom scale with big pleading eyes" width="112">

# PlzWeightMe

Log your weight with one button. Share your week on Discord with another.

<sub>Android 8 or newer, under 100 KB</sub>

</div>

## How it works

- **+** logs a weight, with up to two decimals. It starts from your last one, and you can change the date and time.
- **Post to Discord** sends your latest weight, how your average moved since last week, and what is left to your goal. The stripe is green on the way to your goal and orange otherwise.
- Tap a weight in the history to change or delete it.
- Touch the chart to read the weight of a day.
- The face next to the name shows how things are going. It begs until you log today's weight.

In the settings you can choose your goal, turn on a weekly post and a daily reminder, and import your history from [WeightLogger](https://github.com/kochka/WeightLogger) (Export, then CSV).

If a day has more than one weight, the last one counts. The weekly post waits for internet if there is none, and still covers the week it was meant for.

## Connecting Discord

In Discord, open Server Settings, Integrations, Webhooks. Make a webhook for your channel, copy its link, and paste it in the app. You need the Manage Webhooks permission.

> [!WARNING]
> Anyone with the link can post in that channel, so keep it private. The app stores it only on your phone and leaves it out of backups.

Your weights stay on your phone and in its own backup. The app only sends something when it posts to Discord.

## Building it yourself

With JDK 17 or newer and the Android SDK for Android 17 (API 37), run:

```
./gradlew testDebugUnitTest assembleRelease
```

This puts the app in `app/build/outputs/apk/release`, signed with the debug key of your PC. Android only installs an update that is signed with the same key.

The rules are in `app/src/main/java/com/plzweightme/core`, and are tested without a phone.
