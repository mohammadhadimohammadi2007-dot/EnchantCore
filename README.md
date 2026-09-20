# EnchantCore

A custom enchant system for Paper 1.21+, modelled on the Origin Realms
enchanting flow. It replaces vanilla enchanting with a tier-based table, moves
book application to the anvil, and adds a small ecosystem of runes, tomes,
repair items and a trader NPC around it.

Built on Java 25 and the paperweight `1.21.11-R0.1-SNAPSHOT` API.

## The enchanting flow

1. Right-clicking an enchanting table opens EnchantCore's own GUI instead of
   the vanilla interface. Vanilla enchanting is cancelled.
2. The table rolls three offers per player, one per tier. Which tiers are
   available depends on the number of bookshelves in range:
   - Tier 1 unlocks at `bookshelves-tier1` shelves (default 0)
   - Tier 2 unlocks at `bookshelves-tier2` (default 12)
   - Tier 3 unlocks at `bookshelves-tier3` (default 20)
3. Each offer costs lapis and XP levels scaled to its tier index.
4. Buying an offer produces an enchanted **book**, not a directly-enchanted
   item. Books are applied to gear at an anvil.

Rolls are persistent per player per table: leaving and returning shows the
same offers until the player buys one.

## Anvil application and shatter

Books are applied to items in the anvil. Each application has a base
**shatter chance** derived from which offer slot the book was rolled from
(not the enchant level):

- Slot 0 (tier 1): 25% shatter
- Slot 1 (tier 2): 20% shatter
- Slot 2 (tier 3): 15% shatter

A "low bookshelf" penalty scales linearly from `low-shelf-bonus-max` at 0
shelves down to 0 at `low-shelf-bonus-zero-at`, so under-built tables produce
riskier books.

If the item shatters, it gets a distinct `custom_model_data` for its visual
"broken" state. Repair (via a Pebble) reverts the item to whatever model it
had before shattering.

## Runes

Runes are consumable items applied at the anvil:

- **Power Rune** — raises the level of an existing enchant (respecting
  per-enchant caps if `power-cap-check` is on)
- **Slot Rune** — increases the item's rune-slot count (up to `slot-cap`,
  default 12)
- **Protection Rune** — absorbs the next shatter roll on that item. Consumed
  on the block.

Rune XP costs are configured under `anvil.rune-xp-cost`.

## Pebble repair

Pebbles are repair items that operate over real time, not click-to-mend.
Applying a pebble to a shattered item starts a repair timer of
`pebble.repair-minutes` real minutes. The item is unusable during repair.

Pebbles are purchased with Vault money (via EssentialsX or any Vault-backed
economy). If Vault or the economy provider is missing the plugin falls back
to an emerald cost.

## Phineas trader

Phineas is a Citizens NPC (or plain villager, depending on setup) who trades
enchanted books for **ashes**. Ashes are used to buy down a book's shatter
chance before application: `ash-reduction-per-use` percentage points per ash,
floored at `min-percent`.

Configured trades:
- Give N enchanted books, receive M ashes (`books-per-trade`, `ashes-per-trade`)

## Vein miner

Bundled vein miner tied to specific pickaxes (via config). Off by default.

## Storage

Enchant state is stored on the item itself using PersistentDataContainer:
level map, rune list, shatter flags, base model data for revert on repair.
Player-side state (open table offers) is held in memory and re-rolls per
session by design.

## Commands

| Command | Purpose | Permission |
|---|---|---|
| `/ec reload` | Reload config, messages, slots | `enchantcore.admin` |
| `/ec give <player> <book\|rune\|pebble\|ash>` | Give an item | `enchantcore.admin` |
| `/ec slots <get\|set> <player>` | Inspect / edit slot count on held item | `enchantcore.admin` |
| `/ec pebble` | Get a pebble in the console (debug) | `enchantcore.admin` |
| `/ec phineas` | Spawn a Phineas NPC at cursor | `enchantcore.admin` |

Aliases: `/enchantcore`, `/echantcore`.

## Configuration

- `config.yml` — anvil XP costs, table costs, shatter rules, pebble repair
  timings, Phineas trade ratios, feature toggles
- `slots.yml` — per-material default rune slot counts
- `messages.yml` — every player-facing string (language switch via
  `language: en` in `config.yml`)

## Build

```
mvn clean package
```

## Dependencies

- Paper API 1.21.11
- VaultAPI 1.7.1 (optional; pebble economy)
- Java 25

## License

All rights reserved.
