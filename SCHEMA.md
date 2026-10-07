# LoadLift — Build Schema & Status Map
*Living doc. Updated as milestones land. Last updated: 2026-10-07 (v0.1.2-fix-startup shipped: root cause was LL_* styled TextViews missing layout_width/height — InflateException at inflation, aapt never checks. Styles now carry the params; crash reporter kept as safety net. Awaiting Grimm's on-device test; Settings crash from v0.1.0-mockup still to verify separately).*

## 1. Database schema (Room, SQLCipher-encrypted)

**`bills`** — detected bills, user-confirmed
| column | type | notes |
|---|---|---|
| id | Long PK | auto-generated |
| name | String | e.g. "Meralco" |
| amountMinor | Long | minor units (centavos) — never floats |
| currencyCode | String | ISO-4217, e.g. "PHP" |
| dueDay | Int | day of month |
| sourcePackage | String | which app sent the notification (metadata only) |
| detectedAt | Long | epoch millis |
| isPaid | Boolean | default false |

**`reminders`** — smart reminders with escalation + audit trail
| column | type | notes |
|---|---|---|
| id | Long PK | auto-generated |
| title | String | |
| triggerAt | Long | epoch millis |
| isCantIgnore | Boolean | exact-alarm escalation |
| snoozeCount | Int | |
| state | String | SCHEDULED / SNOOZED / MISSED / DONE |
| auditTrail | String | append-only log of snoozes/misses |

**`notification_tokens`** — the ONLY thing the listener may store
| column | type | notes |
|---|---|---|
| id | Long PK | auto-generated |
| intent | String | BILL_DUE / REMINDER / PROMO / AUTH_CODE / OTHER |
| merchant | String? | sanitized merchant name only |
| dayOfMonth | Int? | extracted due day |
| sourcePackage | String | metadata, never raw text |
| receivedAt | Long | epoch millis |

Raw notification text is NEVER stored. Only semantic tokens reach these tables.

## 2. Code map

```
com.loadlift/
├── LoadLiftApp.kt                  # Application class
├── MainActivity.kt                 # ✅ M1 shell: bottom nav (Home/Bills/Reminders/Meals/More)
├── ui/
│   ├── HomeFragment.kt             # ✅ "Needs attention" + watcher status (digest engine in M4)
│   ├── BillsFragment.kt            # ✅ M2: list + calendar + add dialog + mark paid (manual)
│   ├── RemindersFragment.kt        # ✅ M3: list + add + snooze/done, basic exact alarms
│   ├── MealsFragment.kt            # ✅ M5: weekly planner, manual entries (meals table, v2)
│   ├── MoreFragment.kt             # ✅ settings: notification-access status + toggle entry
│   └── SetupWizardActivity.kt      # ✅ first-launch wizard: welcome → disclosure → done, all skippable
├── notify/
│   ├── LoadLiftNotificationListener.kt  # ✅ system-bound listener → sanitize → classify → persist
│   ├── Sanitizer.kt                     # ✅ in-memory redaction (cards, amounts, OTP codes)
│   ├── SemanticToken.kt                 # ✅ BILL_DUE / REMINDER / PROMO / AUTH_CODE / OTHER
│   └── PocDiagnostics.kt                # ✅ heartbeat + error surfacing (kept — useful)
├── data/
│   ├── crypto/
│   │   └── DatabaseKeyManager.kt   # ✅ Keystore-wrapped random DB passphrase
│   └── db/
│       ├── Entities.kt             # ✅ BillEntity, ReminderEntity, NotificationTokenEntity + DAOs
│       └── LoadLiftDatabase.kt     # ✅ SQLCipher Room + DbWriteQueue (single-writer) + provider
└── AndroidManifest.xml              # ✅ listener (exported, BIND permission), no SMS perms
```

## 3. v1 build milestones — where we are

- ✅ **Phase 1 PoC** — COMPLETE + verified on Grimm's phone (build #13). Listener → sanitizer → encrypted DB works end to end.
- 🔨 **M1 — App shell** — BUILT (build #14): real theme, bottom nav (Home / Bills / Reminders / Meals / More), first-launch setup wizard (notification disclosure → system prompt, skippable every step), Settings tab. Diagnostics UI retired.
- ⏳ **M2 — Bills** — detection → bills list → calendar view → watcher with honest miss-rate disclosure.
- ⏳ **M3 — Reminders** — smart reminders + can't-ignore escalation (exact alarms) + fail-safe + audit trail.
- ⏳ **M4 — Morning digest** — heuristic priority weight matrix + rule-based template summary.
- ⏳ **M5 — Meal planner** — weekly planner, brief steps, country-level price estimates (honestly labeled).
- ⏳ **M6 — Paywall** — Play Billing 8.x, paywall screen, Plus feature gating (free shows ONLY free features).
- ⏳ **M7 — Plus features** — subscription killer, unified calendar, grocery planner, detailed recipes, occasion radar, medicine cabinet, emergency cards.

## 4. Key decisions locked in
- Smart classification = heuristic engine (package reputation + intent keywords + regex date/amount extraction). ML Kit deferred — only if real usage shows gaps.
- No cloud AI in v1. No Gmail in v1. No SMS permissions ever.
- One codebase, two flavors → two Play listings (LoadLift / LoadLift Family). Child tracking = Phase 3.
