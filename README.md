# PaisaTrack — automatic finance tracker for your phone

PaisaTrack is a native Android app that reads your bank / UPI / credit-card
**transaction SMS automatically, the moment they arrive**, figures out the
amount, account and type, and keeps a live dashboard of your money — per
account, by category, with self-transfers kept separate from real spending,
and a 14-day in/out trend.

Everything happens **on your phone**. No message, amount or balance is ever
uploaded anywhere — there is no server and the app needs no internet
permission.

---

## What it does

- **Live capture** — a background receiver catches every incoming SMS instantly,
  even when the app is closed, and stores any that look like a transaction.
- **One-time import** — on first launch it scans your existing SMS inbox so the
  dashboard starts full, not empty.
- **Per-account balances** — tracks money in and out of each account (identified
  by its last 4 digits) and shows the latest balance the bank reported.
- **Categories** — auto-tags spends (Food, Shopping, Bills, Transport, EMI,
  Investments, etc.).
- **Self-transfers** — when you move money between your own accounts, both legs
  are detected and excluded from income/expense totals.
- **Trends** — a 14-day inflow vs outflow chart.

It ignores OTPs, promos and balance-only alerts, so only real transactions show up.

---

## How to get it on your phone

You have two routes. **Route A needs nothing installed on your computer.**

### Route A — Build the APK in the cloud (easiest)

1. Create a free account at https://github.com and make a new **empty** repository
   (e.g. `paisatrack`).
2. Upload the contents of this folder to that repo. Easiest way: on the repo page,
   click **Add file → Upload files**, drag in everything here, and commit. (Or use
   `git push` if you know git.)
3. GitHub automatically runs the build (see the **Actions** tab). After ~3–4
   minutes, open the finished run and download **PaisaTrack-debug-apk** from the
   **Artifacts** section. Inside is `app-debug.apk`.
4. Send that `app-debug.apk` to your phone (email / WhatsApp / USB), tap it, and
   allow "install from unknown sources" when prompted.
5. Open PaisaTrack, tap **Grant SMS access**, and you're done.

### Route B — Android Studio (if you'd rather build locally)

1. Install Android Studio (free): https://developer.android.com/studio
2. **File → Open** this folder. Let it sync (it downloads the libraries).
3. Plug in your phone (USB debugging on) and press **▶ Run**, or build an APK
   with **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

---

## Permissions

| Permission | Why |
|-----------|-----|
| `RECEIVE_SMS` | catch each bank/UPI SMS the instant it arrives |
| `READ_SMS` | import the transaction SMS already in your inbox |

Google Play restricts SMS permissions, so this app is meant to be **installed
directly (sideloaded)**, not published on the Play Store — which is exactly what
the steps above do.

---

## Making it smarter

The parsing rules live in
`app/src/main/java/com/prashanth/paisatrack/sms/SmsParser.kt`.
If a particular bank's SMS isn't recognised, paste one of its messages to me and
I'll add a rule — the category keywords and account/amount patterns are all in
that one file.

---

## Project layout

```
app/src/main/java/com/prashanth/paisatrack/
  MainActivity.kt         UI entry + SMS permission flow
  sms/SmsParser.kt        the parsing engine (regex rules)
  sms/SmsReceiver.kt      real-time incoming-SMS capture
  sms/InboxImporter.kt    one-time inbox backfill
  data/                   Room database (TxnEntity, DAO, repository)
  vm/                     aggregation (balances, categories, transfers, trend)
  ui/                     Compose dashboard + charts
```

Built with Kotlin, Jetpack Compose (Material 3) and Room.
