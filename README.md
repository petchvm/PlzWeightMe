<div align="center">

<img src="assets/icon.png" alt="A bathroom scale with big pleading eyes" width="112">

# PlzWeightMe

Log your weight with one button. Share your week on Discord with another.

<a href="https://github.com/petchvm/PlzWeightMe/releases/latest/download/PlzWeightMe.apk"><img src="assets/download.png" alt="Download for Android" height="56"></a><br>
<sub>Android 8 or newer, under 120 KB</sub>

<img src="assets/card.png" alt="The card it posts: 84.35 kg with a happy face, a chart of the last 30 days, the weekly average down 0.38 kg, 6.35 kg to go, and a banner for a new lowest weight." width="440">

<img src="assets/light.png" alt="Before logging, with a begging face. In light mode." width="30%">&nbsp;&nbsp;
<img src="assets/log.png" alt="Logging 84.35 kg, with the date and time." width="30%">&nbsp;&nbsp;
<img src="assets/home.png" alt="After logging, with a happy face, the progress to the goal and a chart. In dark mode." width="30%">

</div>

## How it works

- **+** logs a weight, with up to two decimals. It starts from your last one, and you can change the date and time.
- **Post to Discord** sends a card with your latest weight, a chart of the last 30 days, how your weekly average moved, and what is left to your goal. It shows you the card first, and you can undo the post for a few seconds after.
- **Share** sends the same card to any other app, like Messenger.
- Tap a weight in the history to change or delete it. Hold one to pick several, or all of them, and delete them together. You can undo that too.
- Touch the chart to read the weight of a day.
- The statistics show how much you lose or gain each week, about when you reach your goal, your lowest and highest weight, your streak, and the average of each month.
- The card celebrates a new lowest weight and every full kg toward your goal.
- The widget shows your latest weight on the home screen, with a button to log.
- The face next to the name shows how things are going. It begs until you log today's weight.

In the settings you can choose your goal, turn on a weekly post and a daily reminder, and import or export your weights.

If a day has more than one weight, the last one counts. The weekly post waits for internet if there is none, and still covers the week it was meant for.

## Importing and exporting

Most weight apps can export a file. The app can import these:

| File | What it needs |
| --- | --- |
| CSV | A column with dates and one with weights, with names like `Date` and `Weight (kg)`. The order and other columns don't matter. |
| Excel (.xlsx) | The same, on any sheet. |
| Fitbit (.json) | The `weight-` files from a Google Takeout export. You can pick several at once. |

Before it adds anything, it shows how many weights it found and from which days. Weights can be in kg or pounds. If the file doesn't say which, the app tells you which one it used, and you can switch it.

Export saves every weight as CSV or Excel, and the app can import both again. That's also how you keep a copy before starting over.

## Connecting Discord

In Discord, open Server Settings, Integrations, Webhooks. Make a webhook, choose your channel, copy its link, and paste it in the app. If you can't open those settings, ask an admin to make the webhook and send you the link privately.

To post in a thread, also copy the link of the thread and paste it under Forum thread in the app. In a forum this is required. The thread has to be in the same channel as the webhook.

> [!WARNING]
> Anyone with the link can post in that channel, so keep it private. The app stores it only on your phone and leaves it out of backups.

Your weights stay on your phone and in its own backup. The app only sends something when it posts to Discord or when you share a card.

## Building it yourself

With JDK 17 or newer and the Android SDK for Android 17 (API 37), run:

```
./gradlew testDebugUnitTest assembleRelease
```

This puts the app in `app/build/outputs/apk/release`, signed with the debug key of your PC. Android only installs an update that is signed with the same key.

The rules are in `app/src/main/java/com/plzweightme/core`, and are tested without a phone.
