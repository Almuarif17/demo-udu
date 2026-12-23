# demo-udu — tiny pilot that proves the whole system (Almuarif17)

**Purpose:** prove the full loop on YOUR real GitHub account before touching real apps:
`taps on phone → GitHub builds patch free → Release with patch + full + update.json`.

## Week 1 path
1. **Day 2 — Proof (this workflow, no keys needed):**
   Upload this folder to repo `Almuarif17/demo-udu` → Actions tab → `prove-loop` → **Run workflow** → watch green → open Release → see patch ~96% smaller + `update.json`.
2. **Day 3 — Real signed demo:** copy `delta-template/native` over this repo, add 4 signing secrets + 2 vars, tag `v1.0.0` → real APK + real patches.
3. **Day 5 — DeltaDeck drives it:** the "Run workflow" tap moves INTO the DeltaDeck app (same GitHub API, same permission — just tapped in-app instead of browser).

## Why this order (senior reasoning)
The proof workflow uses zero secrets and zero SDKs, so if anything about your account/connection is wrong, we learn in 5 minutes with nothing at risk. Signing + real builds come only after the connection is proven green.

## Day 3 — minimal native Android app (Step 1: scaffolding only)

Added a minimal native Android project (`com.deltadeck.demo`, version 1.0.0 / code 1)
next to the Day-2 proof workflow. Scaffolding only in this step: **no keystore, no
secrets, and no workflow has been run yet** — signing secrets and the first real
build are the next step.

- Versions: Gradle **8.9** (wrapper committed: `gradlew`, `gradle/wrapper/*`),
  Android Gradle Plugin **8.7.3**, Kotlin **2.0.21**, JDK **17**,
  compileSdk/targetSdk **35**, minSdk **24**.
- `.github/workflows/release.yml` is a byte-identical copy from
  `delta-template-native` FIXED2 (SHA-256 `502ee6c2…`); `prove-loop.yml` is unchanged.
- `app/build.gradle.kts` reads `key.properties` only if that file exists (it is
  git-ignored and absent); `release.yml` supplies signing values via environment
  variables decoded from GitHub Secrets at build time.
- `MainActivity` is a plain `android.app.Activity` showing `UDU demo v1.0.0` —
  no AppCompat/Compose and no extra dependencies.
