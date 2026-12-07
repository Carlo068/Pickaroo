# Pickaroo

> **Taking over the project?** Start with the [handover](https://github.com/Carlo068/PickarooAPI/blob/main/docs/handover/HANDOVER.md) (kept in the PickarooAPI repository): how to run the backend, the dashboard and this Android app, the working rules, what is merged, what is in flight (the language branches `codex/PIC-99-string-resources` and `codex/PIC-100-language-choice` and what they still need) and what to do next.

Pickaroo is a platform that allows small businesses to easily offer pickup
services to their customers without building complex delivery infrastructure.

Customers can place orders online and schedule a pickup time, while businesses
manage orders and pickup slots through a simple dashboard.

## Features

- 🛒 Shop order pickup scheduling
- ⏰ Time slot management
- 📦 Order tracking
- 👤 Customer accounts
- 🏪 Business dashboard
- 🔔 Notifications for pickup readiness

## Android emulator tests

Run the instrumentation suite with `scripts/android/run-emulator-tests.sh`. It selects the
`Medium_Phone_API_36.1` AVD, starts a cold boot when no emulator is already running, waits for
Android to finish booting, and targets that device explicitly. The emulator stays open after the
run so it can be inspected or reused. Set `ANDROID_AVD_NAME` if the AVD has a different name, or
`ANDROID_SERIAL` when more than one emulator is connected. Debug builds use the deployed API for
sign-in and catalog reads so they share identity and products with the web app; other services may
still use local fixtures. Registration and sign-in therefore contact production. Automated UI tests
run with the isolated `qa` build type (`com.example.pikaroo.qa`) and local fixtures. QA is installed
beside the normal app (`com.example.pikaroo`), so instrumentation cannot replace or clear the
interactive production-connected app. The runner force-stops only the QA package and its test
package. A production order is allowed only for an explicitly approved, clearly tagged test and
remains in order and audit history. Do not change branch configuration for a test.
Set `ANDROID_EMULATOR_TEST_DRY_RUN=1` before the script to check the SDK, AVD name, and boot state
without starting Gradle tests. The script cold-boots the named AVD before each run to clear stale
ADB/test-runner state while preserving its app data; use `ANDROID_EMULATOR_COLD_BOOT=0` and
`ANDROID_SERIAL` to deliberately reuse a currently open emulator. The default emulator allocation
is 3072 MB with 4 virtual cores, and Gradle uses at most 2 workers. This gives Compose UI tests
enough CPU and memory while leaving room for Android Studio on an 8 GB workstation. The launcher
lets the emulator choose a compatible GPU renderer and disables its interactive crash-report
prompt so unattended cold boots cannot wait for a dialog. If a test run is interrupted, the
launcher force-stops only the app and instrumentation packages; it does not clear their local
app data or intentionally shut down the emulator.
The runner requires 2 GiB of free disk by default and fails before booting the emulator if the
workspace is below that threshold; set `ANDROID_MIN_FREE_DISK_KB` to change the threshold. Each
test run uses a single-use Gradle daemon so an interrupted run cannot leave a daemon holding this
worktree's cache lock.

Override the emulator resources with `ANDROID_EMULATOR_MEMORY_MB`, `ANDROID_EMULATOR_CORES`,
`ANDROID_EMULATOR_GPU_MODE`, and `ANDROID_GRADLE_MAX_WORKERS` when needed. The script starts an
emulator for the test run when none is connected; whether it remains open afterward depends on
how the script was launched. To keep one open for interactive use, start it from Android Studio.

## Android GraphQL contract

Android uses Apollo-generated operations against the shared PickarooAPI schema. Before changing
GraphQL operations, compare the checked-in schema with `PickarooAPI/schema/api.graphql`:

```bash
./scripts/check-graphql-contract.sh /path/to/PickarooAPI/schema/api.graphql
./gradlew :app:testQaUnitTest
```

The first command fails when the API and Android schemas drift. The Gradle build generates and
compiles the Apollo operation types, so removed or renamed fields fail the contract check before
they can ship. GitHub runs both checks for relevant pull requests and weekly against the API's
current `main` schema; it does not need production credentials or call production data.

## How It Works

1. A shop registers on the platform.
2. The shop adds products or services.
3. Customers place an order online.
4. Customers select a pickup time.
5. The shop prepares the order.
6. The customer receives a notification when the order is ready.
7. The customer picks up the order.

## Why Pickaroo?

Small businesses often struggle to implement pickup systems.
Pickaroo provides a simple, plug-and-play solution that allows any shop to
offer pickup services without building their own infrastructure.
