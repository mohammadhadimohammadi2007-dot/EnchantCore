package ir.mohammadhadi.enchantcore.util;

import ir.mohammadhadi.enchantcore.EnchantCore;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;

public final class NbtKeys {
    private NbtKeys() {}

    // Item state
    public static NamespacedKey SLOT_MAX;      // int — total slots
    public static NamespacedKey SLOT_USED;     // int — used slots (redundant, derived, but faster)
    public static NamespacedKey SHATTERED;     // byte — 1 if shattered
    public static NamespacedKey PROTECTION;    // byte — 1 if a Protection Rune is loaded
    public static NamespacedKey ENCHANT_LIST;  // string — csv of enchantId:level

    // Book state
    public static NamespacedKey BOOK_UUID;         // string — unique so books can't stack
    public static NamespacedKey BOOK_ENCHANT_ID;   // string — enchant registry id
    public static NamespacedKey BOOK_ENCHANT_LEVEL; // int
    public static NamespacedKey BOOK_TIER;         // int — 1/2/3, drives shatter %
    public static NamespacedKey BOOK_SHATTER_PCT;  // int — actual shatter %, mutable via Ash

    // Rune state
    public static NamespacedKey RUNE_ID;           // string — POWER|SLOT|PROTECTION
    public static NamespacedKey RUNE_UUID;         // string — no-stack

    // Tome state
    public static NamespacedKey TOME_ID;           // string — RENEWAL|REVERSAL
    public static NamespacedKey TOME_UUID;         // string — no-stack

    // Ash
    public static NamespacedKey ASH_UUID;          // string — no-stack

    // Shatter timing (Pebble repair)
    public static NamespacedKey REPAIR_READY_AT;   // long — epoch ms when Pebble will finish

    // Player table state (stored on player PDC per-table-location key composed)
    public static NamespacedKey TABLE_CURRENT;     // string — csv of enchantId:level:tier for current 3
    public static NamespacedKey TABLE_PREVIOUS;    // string — csv for reversal
    public static NamespacedKey TABLE_TIER_UNLOCK; // int — max tier unlocked at this table (derived from bookshelves)

    // Managed-lore accounting
    public static NamespacedKey LORE_MANAGED_COUNT; // int — how many trailing lore lines this plugin owns

    // Shatter meta
    public static NamespacedKey ORIGINAL_MODEL_DATA; // int — model-data an item had BEFORE we shattered it

    // Soul Collector
    public static NamespacedKey SOUL_MOB;            // string — EntityType name of the soul's source mob
    public static NamespacedKey SOUL_UUID;           // string — no-stack (only if we later want distinct souls)

    public static void init(EnchantCore plugin) {
        SLOT_MAX          = new NamespacedKey(plugin, "slot_max");
        SLOT_USED         = new NamespacedKey(plugin, "slot_used");
        SHATTERED         = new NamespacedKey(plugin, "shattered");
        PROTECTION        = new NamespacedKey(plugin, "protection");
        ENCHANT_LIST      = new NamespacedKey(plugin, "enchant_list");

        BOOK_UUID         = new NamespacedKey(plugin, "book_uuid");
        BOOK_ENCHANT_ID   = new NamespacedKey(plugin, "book_enchant_id");
        BOOK_ENCHANT_LEVEL = new NamespacedKey(plugin, "book_enchant_level");
        BOOK_TIER         = new NamespacedKey(plugin, "book_tier");
        BOOK_SHATTER_PCT  = new NamespacedKey(plugin, "book_shatter_pct");

        RUNE_ID           = new NamespacedKey(plugin, "rune_id");
        RUNE_UUID         = new NamespacedKey(plugin, "rune_uuid");

        TOME_ID           = new NamespacedKey(plugin, "tome_id");
        TOME_UUID         = new NamespacedKey(plugin, "tome_uuid");

        ASH_UUID          = new NamespacedKey(plugin, "ash_uuid");

        REPAIR_READY_AT   = new NamespacedKey(plugin, "repair_ready_at");

        TABLE_CURRENT     = new NamespacedKey(plugin, "table_current");
        TABLE_PREVIOUS    = new NamespacedKey(plugin, "table_previous");
        TABLE_TIER_UNLOCK = new NamespacedKey(plugin, "table_tier_unlock");

        LORE_MANAGED_COUNT = new NamespacedKey(plugin, "lore_managed_count");

        ORIGINAL_MODEL_DATA = new NamespacedKey(plugin, "original_model_data");

        SOUL_MOB          = new NamespacedKey(plugin, "soul_mob");
        SOUL_UUID         = new NamespacedKey(plugin, "soul_uuid");
    }

    public static final PersistentDataType<Byte, Byte> BYTE = PersistentDataType.BYTE;
    public static final PersistentDataType<Integer, Integer> INT = PersistentDataType.INTEGER;
    public static final PersistentDataType<Long, Long> LONG = PersistentDataType.LONG;
    public static final PersistentDataType<String, String> STR = PersistentDataType.STRING;
}
