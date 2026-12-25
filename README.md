# RoyalEnchanting

A SkyBlock-style enchanting table. Right-clicking an enchanting table opens a menu where the player puts
in an item, picks the enchant they want from everything that fits it, and picks the level — no random
rolls. Stronger enchants are gated behind the player's Enchanting skill and the table's Bookshelf Power.

Built for RoyalSkyblock on top of EcoEnchants: EcoEnchants' custom enchants and a chosen set of vanilla
ones share one table. Part of the Royal plugin suite.

---

## The menu

```text
 . . . . . . . . .
 . . . E E E E E .      E  enchants that fit the item (15 per page)
 . I . E E E E E .      I  the item slot: click it with an item, or shift-click one in your inventory
 . T . E E E E E .      T  help
 . . . . . . . . .
 < . . B X S . . >      B  Bookshelf Power   X  close   S  sort   < >  pages
```

- **Put an item in** by clicking the open slot with it on your cursor, or by shift-clicking it in your
  inventory. One item from a stack goes in. Books are refused unless
  `books.enabled` is on (below).
- **The list** shows every enchant in `enchants.yml` that can go on that item. Enchants you haven't
  unlocked still show, as a plain book in red, with what's missing. An enchant the item already has
  glows and shows its current level; one that conflicts with something on the item says what it would
  replace.
- **Sort** cycles default (the order in `enchants.yml`, which is by unlock tier) → missing first →
  A–Z → Z–A. The choice is remembered until you log out.
- **Click an enchant** to see its levels, I up to the highest the table offers, each with its cost,
  requirements and what clicking it would do:
  - a level above the item's current one **applies** it, replacing any conflicting enchant. A
    conflicting enchant above its own max level (Smite VII from a boss book) is never replaced: the
    level reads "Blocked by a higher enchantment!" instead;
  - a level that can't join the item's other enchants (an EcoEnchants type limit, a missing required
    enchant) reads "Can't be combined with this item!";
  - the level the item already has **removes** the enchant, for the same cost. Because that costs
    levels, the first click only arms it (the level reads "Click again to confirm removal!") and a
    second click on the same level within 5 seconds removes it (`click-protection.confirm-remove-ms`);
  - a lower level does nothing;
  - an enchant above the table's maximum (a VI from a boss book) can't be changed or removed here.
- **Take the item out** by clicking it (to your cursor) or shift-clicking it (to your inventory).
  Closing the menu, logging out, dying, a reload and a server stop all give it back; with a full
  inventory it drops at your feet.

Every apply and remove charges XP levels (and lapis, if `costs.lapis` is set above 0; the shipped config
charges none, as on Hypixel). An apply then pays the rewards below.

Clicks on a level closer together than 400 ms (`click-protection.cooldown-ms`) count once, so a
double-click applies a level once and never applies-then-removes it, and can't confirm a removal either.

## Books

Off by default. With `books.enabled: true` in `config.yml`, a plain book takes any enchant in `enchants.yml`,
for the same requirements, costs and rewards as an item, and comes out as an enchanted book for the anvil.
One book from a stack is used each time and holds one enchant. Books with a custom name or another plugin's
data are refused, and so are books that are already enchanted. The record of paid rewards stays on the book
through a grindstone, so clearing it and enchanting it again pays nothing.

## Bookshelf Power

The number of bookshelves around the table, counted exactly the way vanilla counts them: the ring two
blocks out from the table, on the table's level and the level above, each shelf needing air (or another
replaceable block) in the block between it and the table. Vanilla stops at 15; here the cap is 20
(`bookshelf-power.max`), so a full two-high ring of 32 shelves gives 20.

## Requirements and costs

Each enchant in `enchants.yml` asks for an **Enchanting skill level** (EcoSkills) and a **Bookshelf
Power**. Every level of every enchant costs, by default:

| Level | I | II | III | IV | V |
|---|---|---|---|---|---|
| XP levels | 5 | 10 | 15 | 20 | 30 |
| Lapis Lazuli | 0 | 0 | 0 | 0 | 0 |

Lapis is off in the shipped `config.yml` (`costs.lapis: [0, 0, 0, 0, 0]`). Set the list to charge it.
A config with no `costs.lapis` key takes the plugin's own default, which is also no lapis; an explicitly
empty list (`lapis: []`) charges 1, 2, 3, 4, 5. When lapis is
charged, the level's cost, the applied and removed messages and the removal prompt all say how much.
Only plain lapis counts; custom items built on lapis (enchanted lapis) are never spent.
The table offers as many levels as the cost lists have entries, never more than the enchant's own
max-level.

**Fortune, Looting and Luck of the Sea are not offered** unless you want them: name them in
`unblock-enchants` (config.yml) and give each an entry in `enchants.yml`. The vanilla
enchanting screen is also cancelled if anything else tries to open it (`block-vanilla-table`).

## Rewards

The `enchant_item` triggers EcoSkills and EcoJobs normally react to don't pay for this table. The plugin pays
instead when an apply raises an enchant above the
highest level that item has already been paid for:

| Reward | Default | Through |
|---|---|---|
| Enchanting skill XP | `3.5 * %levels% ^ 1.5` | EcoSkills API (XP multipliers apply) |
| Enchanter job pay | `min(%xp_points% * 0.01, %levels% * 0.5) * %job_level%` coins | Vault |
| Enchanter job XP | `%levels% * 0.5` | EcoJobs API |

`%levels%` is the XP levels spent, and `%xp_points%` the same levels in XP points (a level is worth more points the
higher the player is). A config from before keeps its own formula. Job rewards go only to players with the `enchanter` job active.
Removing an enchant pays nothing, and the item remembers the highest level it was paid for (in its
persistent data, through removes), so removing Sharpness I and putting it back pays nothing again, while
going on to Sharpness II does pay. The extra commands still run on every apply and remove.
Every formula, the skill and job ids, and a list of extra console commands are in `config.yml`.
Formulas take `+ - * / ^`, parentheses, `min max floor ceil round sqrt abs`, the placeholders listed
there and any PlaceholderAPI placeholder.

---

## Refunds

Two chances to get an enchant's cost back, by Enchanting level, in `refunds:` (config.yml). They stand in
for EcoSkills' Reimbursement and Overcompensation perks, whose effects only hook the vanilla table:

| Refund | From | Chance |
| --- | --- | --- |
| XP levels (Reimbursement) | Enchanting 10 | 0.5% per level from 10 (20.5% at 50) |
| Lapis (Overcompensation) | Enchanting 20 | 0.75% per level from 20; off by default, since the table costs no lapis |

Rewards (skill XP, job pay) are still given for a refunded enchant.

## Configuration

### enchants.yml

What the table offers, in the menu's default order. Anything not listed is not offered.

```yaml
enchants:
  harvesting:               # the enchant's key (EcoEnchants and vanilla enchants are both minecraft:<id>)
    name: "Harvesting"      # shown in the menu
    skill-level: 0          # Enchanting level needed
    bookshelf-power: 0      # Bookshelf Power needed
  sharpness:
    name: "Sharpness"
    skill-level: 0
    bookshelf-power: 0
    max-level: 5            # optional cap below the enchant's own max
    enabled: true           # optional
    costs:                  # optional: its own prices in place of config.yml's
      xp-levels: [10, 20, 30, 40, 50]
      lapis: [0, 0, 0, 0, 0]
```

With its own `costs`, an enchant goes up to as many levels as its list has prices. Leave out `lapis` or
`xp-levels` and that half comes from `config.yml`, with the last price covering any extra levels. An enchant
whose costs can't be read is not offered, and the log says so.

An enchant only appears for items it can go on: EcoEnchants' `targets` for custom enchants, vanilla's
rules for vanilla ones. The shipped file is RoyalSkyblock's unlock table:

| Enchanting | Power | Enchants |
|---|---|---|
| 0 | 0 | Harvesting, Prosperity, Sylvan Fortune, Swift Reel, Critical, Growth, Efficiency, Unbreaking, Sharpness, Power, Protection |
| 3 | 4 | Tremor, Siren's Call, Magic Seeker, Rooted, Stonebound, Barkskin, Tidebound |
| 5 | 8 | Green Thumb, Woodworker, Angler, Vicious, Sugar Rush, Smite, Bane of Arthropods |
| 8 | 12 | Replenish, Timber, Arborist, Frail, Spiked Hook, Lifesteal, Scavenger, Infinite Quiver |
| 12 | 16 | Leafblower, Executioner, Giant Killer, Cleave, Snipe, Overload, Rejuvenate |
| 16 | 20 | Thunderlord, Smelting Touch |

On RoyalSkyblock the file is generated by `rsb-content/generators/gen_p2_enchant_table.py`; edit the
generator, not the server copy.

### config.yml

Bookshelf Power cap, the cost lists, the skill used for requirements, the rewards, extra blocked
enchants, `unblock-enchants`, `quests`, click protection (`click-protection.cooldown-ms`, default 400; `click-protection.confirm-remove-ms`,
default 5000, 0 to remove on the first click) and sounds. Every option is commented in the file.

Settings that a new version adds are written into your file at startup. Your own lines stay as
you wrote them, and the file from before is kept as `config.yml.bak-<date>`. A setting that can't be added
safely, for example to a section written on one line, is left out and its default is used.

### messages.yml

Every chat line and every name and lore line in the menu. `&` colour codes and `&#RRGGBB` hex.

### Mistakes in a file

A file with a YAML error never replaces working settings. On `/royalenchanting reload` that file keeps its last
good copy, and you are told which file and line to fix. If `config.yml` or `enchants.yml` is broken when the
server starts, enchanting tables stay shut (the vanilla screen included) until the file is fixed and reloaded.
A broken `messages.yml` only means the plugin's own text is used.

New settings are added to `config.yml` at startup after an update. The file from before is kept next to it as
`config.yml.bak-<date>`.

## Commands

```text
/royalenchanting reload                  Re-read config.yml, enchants.yml and messages.yml; open menus redraw
/royalenchanting import                  Add every enchant enchants.yml doesn't list yet, switched off
/royalenchanting open <player> [power]   Open the menu without a table, for NPCs, hub menus and buttons
```

`import` keeps the file from before as `enchants.yml.before-import-<date>`. Blocked enchants are left out. Set each new
entry's requirements before removing `enabled: false`: they start at 0.

`open` uses the Bookshelf Power you give, 0 if you leave it out, and never more than `bookshelf-power.max`. The
player still needs `royalenchanting.use` and the Enchanting level.

Alias: `/renchanting`.

## Permissions

```text
royalenchanting.use     default: true   Use enchanting tables (without it, the table does nothing)
royalenchanting.admin   default: op     The commands above
```

---

## Integrations

All optional; the plugin soft-depends on each.

- **EcoEnchants** registers every custom enchant in the server's enchantment registry as
  `minecraft:<id>`, with its max level, conflicts and item targets behind the standard Bukkit
  `Enchantment` methods. The table uses only that Bukkit API, so it has no compile-time dependency on
  EcoEnchants. Descriptions in the menu come from EcoEnchants when it's there.
- **EcoSkills** and **EcoJobs** are called through their public API classes (`EcoSkillsAPI`,
  `EcoJobsAPI`) by reflection, since their shaded jars aren't something to compile against. When the
  API can't be reached, the skill level and job level fall back to the PlaceholderAPI placeholders in
  `config.yml`, and the rewards that need the API are skipped with one warning.
- **Vault** pays the job money. **PlaceholderAPI** placeholders work in formulas and commands.
- **EconGuard**, when installed, gets every enchanter job payment as incoming money (source `other`,
  action `enchanting_job`), like the Bazaar and Auction House report theirs. If the report fails, the
  pay still goes through.

- **Quest plugins**: an "enchant an item" task counts an enchant at the table when that enchant earns rewards, so
  taking one off and putting it back doesn't count twice. EcoQuests, EcoBattlepass and other plugins built on
  libreforge need no setup (their `enchant_item` trigger). Quests, BeautyQuests and BetonQuest are listed in
  `quests.plugins`, where you can add others that use the vanilla enchant event. `quests.count-enchants: false`
  turns it off. Plugins that aren't listed never see an `EnchantItemEvent` from the table.

The startup log lists which integrations were found.

### Events for other plugins

`com.mystipixel.royalenchanting.api` has two cancellable events, fired on the main thread once every check
has passed and before anything is charged: `RoyalEnchantApplyEvent` and `RoyalEnchantRemoveEvent`. Both give
the player, copies of the item before and after, the enchant and its `enchants.yml` id, the level, the XP
and lapis cost, and whether the table's rewards will be paid. Cancelling one charges nothing and leaves the
item as it was. To count finished enchants, listen at `MONITOR` with `ignoreCancelled = true`. To stop one,
cancel it: closing the menu or taking the XP inside the event also drops the change, but without a cancel.

---

## Building

```bash
mvn clean package     # target/RoyalEnchanting.jar
```

Requires Paper 26.2 or newer to run, and JDK 25 to build (paper-api 26.2 ships Java 25 bytecode).
