# Daily Balance

An Android app that answers one question: how much can you still spend today?

Give yourself a daily amount. What you don't spend carries over to the next day, and what you overspend is taken off. Everything stays on your phone: the app has no account to create and doesn't ask for network access.

<p>
  <img src="docs/today-light.png" width="24%" alt="Today screen showing the amount left to spend and a two-week strip">
  <img src="docs/new-transaction.png" width="24%" alt="New transaction screen with a calculator keypad">
  <img src="docs/stats.png" width="24%" alt="Stats screen with daily spending against the daily amount">
  <img src="docs/today-dark.png" width="24%" alt="Today screen in the dark theme">
</p>

From left to right: Today, a new transaction, Stats, and Today in the dark theme. The screenshots use sample data.

## Features

- **Daily allowance** that carries over, with a 14-day view of how far above or below the line you were
- **Calculator entry**, so you can type `12500×3` instead of working it out first
- **Several accounts**, such as cash, mobile money and bank, with transfers between them
- **Expenses outside the allowance**, so rent or a big bill doesn't use up your daily money
- **History** filtered by type, account, category and date
- **Stats** by week, month or all time, by day and by category
- **Backup and restore** to a JSON file
- **Light and dark themes**, with amounts in MGA (default), USD or EUR. Changing currency changes the label only.

## Built with

Kotlin, Jetpack Compose with Material 3, Room for the data and DataStore for the theme setting.

## Build

Open the root directory in Android Studio or run:

```sh
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest   # needs a device or emulator; may remove the app and its data
```

You need JDK 17 or newer and the Android SDK. The first build downloads its dependencies. The app targets Android 15 (API 35), compiles against API 36, and supports API 26+.

GitHub runs the build, unit tests and lint on every push and pull request. The device test only runs locally.

## Financial rules

- Calculator results are rounded to the nearest whole amount after the full expression is evaluated.
- A single entered amount can be at most 1,000,000,000,000.
- Account balance is initial balance plus income less expenses for that account.
- Allowance starts on its configured date. The initial allowance is the amount before that first day is credited.
- Daily target rows take effect on their selected calendar date. A later-dated change does not change earlier days; editing a historical target recalculates from that date.
- Expenses reduce allowance regardless of account, unless they are marked as not counting towards it. Income and transfers do not affect allowance.
- A transfer lowers one account and raises another by the same amount. It is neither income nor spending.
- Dates are stored as calendar-day numbers, so device time-zone changes do not move transaction dates.
- Monetary values are integer `Long` amounts in the configured currency; MGA is the default and uses whole Ariary amounts.

Accounts with transaction history cannot be deleted, preserving their financial records. JSON export includes accounts, categories, allowance configuration and target dates, theme, and transactions. Backups made by earlier versions can still be restored. Restoring a backup from Settings replaces all current data after confirmation; an invalid file is rejected without changing anything.

## Font

The app bundles [Sofia Sans](https://github.com/lettersoup/Sofia-Sans), used under the [SIL Open Font License 1.1](licenses/SofiaSans-OFL.txt).
