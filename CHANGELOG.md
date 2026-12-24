## 2026.52.0 - 2026-12-24

### Before you update
- Back up `plugins/RoyalEnchanting/` first.
- If `config.yml` or `enchants.yml` has a YAML error at startup, enchanting tables stay shut until it is fixed and reloaded.

### Features
- Enchant plain books at the table (`books.enabled`). Off by default.
- Costs per enchant.
- `/royalenchanting import` adds every enchant that is not listed yet, switched off, and `/royalenchanting open` opens the menu without a table.
- New settings are added to your `config.yml` with their comments, after a backup.
- Events other plugins can cancel before an enchant is applied or removed.

### Fixes
- EcoEnchants descriptions show again on current eco versions.
- An enchant above its own maximum level is never replaced by a weaker one.
- Items the table refuses stay out of it, and a level that can't be combined says so.
- One broken description no longer hides all the others.
- A reload with a YAML error keeps the settings from before.

## 2026.50.0 - 2026-12-10

### Fixes
- log which Vault economy is in use (`ad10807`)
- load after EcoBits and RoyalEconomy (#11) (`a53053c`)
- read lapis and reward tags through the read-only PDC view (`e5caaa7`)

### Other
- Stop double charges from fast clicks (#10) (`b0faf85`)

## 2026.41.0 - 2026-10-11

### Features
- charge XP only, no lapis, like Hypixel (`4063e69`)
- refund XP and lapis by Enchanting level (`0088505`)
- add the RoyalEnchanting pick-your-enchant table (`1c1dfa3`)

### Fixes
- report enchanter job pay to EconGuard (`b6fbff1`)
- stop apply and remove cycling from paying rewards every click (`90f7318`)
- count RoyalItems-dressed lapis (`188ce42`)
- count lapis that item plugins have tagged (`6768db5`)

### Documentation
- add AGENTS.md with the suite's development standards (`78180c6`)

## 2026.39.0 — unreleased

### ✨ Features
- replace the enchanting table with a pick-your-enchant menu gated by Enchanting skill and Bookshelf Power
- pay Enchanting skill XP and enchanter job money and XP after every apply and remove
