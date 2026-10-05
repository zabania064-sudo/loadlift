# LoadLift

Mental-load / cognitive-offloading app. Android-first, Google Play.

> "Do it FOR me, don't give me another system."

## Build

APKs are built by GitHub Actions (`.github/workflows/build.yml`) on every push
to `main`. Download the APK from the workflow run's artifacts — no local
Android SDK needed.

## Architecture (framework: `FRAMEWORK.md` in the goal workspace)

One codebase, two build flavors → two Play listings:

| Flavor   | applicationId        | Listing            |
|----------|----------------------|--------------------|
| `parent` | `com.loadlift`       | LoadLift           |
| `child`  | `com.loadlift.family`| LoadLift Family    |

- **Local-first**: notification text is sanitized in memory (`notify/Sanitizer.kt`)
  and only semantic tokens (`[BILL_DUE, merchant, day]`) reach the database.
  Raw text is never logged or persisted.
- **Encrypted storage**: Room + SQLCipher (`net.zetetic:sqlcipher-android`),
  passphrase wrapped by an Android Keystore key (`data/crypto/DatabaseKeyManager.kt`).
- **Single-writer DB queue** (`DbWriteQueue`) for background sources.
- **No SMS / Call Log permissions** — notification listener only.
- **No email ingestion in v1** (removed 2026-10-05; returns as v2 only if Plus
  revenue funds the CASA audit).

## Module map

```
app/src/main/java/com/loadlift/
├── LoadLiftApp.kt            Application
├── MainActivity.kt           Launcher (skeleton UI)
├── data/
│   ├── crypto/DatabaseKeyManager.kt   Keystore-wrapped SQLCipher passphrase
│   └── db/
│       ├── Entities.kt       Bill / Reminder / NotificationToken + DAOs
│       └── LoadLiftDatabase.kt  Room DB + single-writer queue + provider
└── notify/
    ├── Sanitizer.kt                 In-memory PII scrubbing
    ├── SemanticToken.kt              The only storable notification output
    └── LoadLiftNotificationListener.kt  NotificationListenerService
app/src/child/                Phase-3 family flavor (manifest label only for now)
```

## SDK levels

`minSdk 29` · `targetSdk 36` · `compileSdk 36` (Play requires 36+).
