## 2026.53.0 - 2026-12-28

The enchanting table no longer spends lapis that another plugin turned into its own item. This only matters if your enchants cost lapis, which is off by default.

### Before you update
- Back up `plugins/RoyalEnchanting/`, as before any update. No settings change. Coming from a version older than 2026.52.3? Read the notes of the versions in between first.
- **The table now refuses lapis that any other plugin has marked.** That includes lapis that a RoyalItems older than 2026.52.4 wrote its name and lore on.
- **If your enchants cost lapis and you use RoyalItems, update RoyalItems to 2026.52.4 too.** Clean old items before that update, as the [RoyalItems upgrade notes](https://github.com/RoyalMCPlugins/RoyalItems/blob/main/UPGRADING.md) say.

### Fixes
- Items made from lapis by another plugin, such as EcoScrolls scrolls, are not taken as payment any more. Before, only lapis from EcoItems was left alone. (#31)
- Plain lapis works as before. Lapis that only has a different name, for example from an anvil, still counts as plain. Lapis with lore, a custom model or data from another plugin doesn't.

## 2026.52.3 - 2026-12-27

### Before you update
- **If you use RoyalItems, update it to 2026.52.4 at the same time.** An older one that writes its name and lore on items makes books something the table doesn't take. No settings change.

### Changes
- With `books.enabled: true` the table takes plain books. RoyalItems 2026.52.4 only shows its lines and doesn't write on items any more, so nothing looks different to players.
- Books that an older RoyalItems wrote on are not taken any more. The [RoyalItems upgrade notes](https://github.com/RoyalMCPlugins/RoyalItems/blob/main/UPGRADING.md) say how to clean them before you update.

## 2026.52.2 - 2026-12-27

### Before you update
- Nothing to do. This version works the same as 2026.52.1.

### Fixes
- Removed a comment from the default `enchants.yml` that doesn't apply to your server. Your own file is not touched.

## 2026.52.1 - 2026-12-25

### Before you update
- Back up `plugins/RoyalEnchanting/` first.
- `unblock-enchants` and `quests` are added to your `config.yml` at startup, after a backup. Your own lines are not changed.
- Enchants at the table now count for "enchant an item" quests. This is on by default. Set `quests.count-enchants: false` to turn it off.
- The default coin formula for the enchanter job (`rewards.job.money`) is new. Your `config.yml` keeps its own formula. If that is still the old default, the log shows the new one at startup. We recommend copying it.

### Features
- Quests and battle passes count enchants from the table. EcoQuests, EcoBattlepass and other plugins on libreforge need no setup. Quests, BeautyQuests and BetonQuest are listed in `quests.plugins`, where you can add others.
- Only an enchant that earns rewards counts for a quest. Taking one off and putting it back does not.
- Fortune, Looting and Luck of the Sea can be allowed at the table with `unblock-enchants`, for example `[fortune, looting]`. They stay blocked by default. Each one also needs an entry in `enchants.yml`.
- `%xp_points%` in the reward formulas and commands: the XP points that the spent levels are worth.

### Fixes
- An item in the table when its player dies goes back into the inventory first. Keep-on-death enchants such as Soulbound now work on it. If every slot and the off-hand are full, it still drops.
- An item with Curse of Vanishing in the table disappears on death, as in vanilla.

### Not tested
- Quests, BeautyQuests and BetonQuest. EcoQuests and EcoBattlepass were tested.
- A death with an item in the table on a server with a graves plugin.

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
