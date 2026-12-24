# Grand Tap

An Android launcher for elderly people with very low vision. The plan and the agreed decisions are in `.github/tasks/v1-launcher.md`.

Priorities, in order: reliable, extremely large, simple, good-looking.

## Commands

| Command | What it does |
|---|---|
| `./gradlew spotlessApply` | Fixes formatting |
| `./gradlew check` | Formatting, detekt, Android Lint, unit tests, coverage |
| `./gradlew connectedDebugAndroidTest` | Instrumented tests on a running emulator or phone |

## Definition of done

1. Tests are written first: watch the test fail, write the least code that passes it, then clean up. A bug fix starts with a test that reproduces the bug.
2. `./gradlew check` and `./gradlew connectedDebugAndroidTest` pass locally before a push.
3. A behaviour change updates the plan when the plan describes that behaviour.
4. If something cannot be tested, the pull request says why.

## Tests

- Logic that needs no Android goes into plain functions and classes, tested in `app/src/test`. These have a coverage floor of 80%.
- `app/src/androidTest` is for what needs a device: the manifest, screens, system services. Test names there are camelCase, because API 26 rejects names with spaces.
- Expected values come from the plan or a worked example, never from repeating the code's own calculation.

## Rules

- Never weaken a check to make it pass: no `@Suppress`, `tools:ignore`, `@Ignore`, baseline, or lower threshold without the owner's permission.
- No `!!`. Use `requireNotNull(x) { "why" }`, `?.let` or an early return.
- No hidden singletons. Dependencies come through constructors.
- No network permission, analytics or Google Play Services.
- No personal data in the repository: no real names, phone numbers or photos, tests included.
- A new permission needs an entry in the plan's permission table, with what happens when it is denied.
- Versions live only in `gradle/libs.versions.toml`.
- Changes reach `main` only through a pull request.
