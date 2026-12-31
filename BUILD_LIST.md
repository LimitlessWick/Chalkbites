# Chalkbites Build List

Queued features and upgrades ready to build next.

## Shipped in v1.4.0

### 1. Everyday Micronutrients — Totals + Trends (Option 1) ✓
- **Nutrients:** Fiber (g), Sugar (g), Sodium (mg), Saturated fat (g), Potassium (mg).
- **Display:**
  - **Today:** collapsible **Micros** card showing daily totals (no cluttered goals/bars by default).
  - **Trends:** 7-day / 30-day average totals for each of the 5 micros.
- **Data & AI:**
  - Proper Room DB migration (v3 → v4, no destructive fallback) adding defaulted micro fields to `Meal`, `Favorite`, and `MealItem`.
  - Updated **Gemini AI** prompts (`estimate`, `readLabel`, `tweakMeal`) to estimate/read the 5 micros.
  - Backward-compatible **Backup / Restore** & CSV export.
  - Mirrored on the **iPhone PWA** (`pwa/index.html`, `chalkbites-pwa-v10`).

### 2. Smart Calorie Rebalance (Optional, 2–3 Day Smoothing) ✓
- **Setting:** off by default in **Me › Goals**; choose smoothing window (**2 days** or **3 days**).
- **Behavior:**
  - Automatically smooths a calorie overage across the next **2–3 days** (e.g., +450 kcal → `-150 kcal/day` for 3 days).
  - **Safety guardrails:** cap reduction at **`-250 kcal/day`** max and never drop below **`1,200 kcal`** (`MIN_KCAL`).
  - **Protect protein:** trim proportionally from **carbs/fat** only; keep protein target intact.
  - **Today banner + Skip:** shows a subtle chalk note (*"Adjusted −150 kcal · smoothing yesterday over 3d · Skip"*) with one-tap revert.
- **Parity:** shipped on both Android and the **iPhone PWA** (`pwa/index.html`).
