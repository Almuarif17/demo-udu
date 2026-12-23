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
