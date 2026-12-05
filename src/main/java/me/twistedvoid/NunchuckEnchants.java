package me.twistedvoid;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.enchantments.EnchantmentOffer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.enchantment.PrepareItemEnchantEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.view.AnvilView;

/** Vanilla won't put these enchantments on a custom item, so the plugin handles it. */
public final class NunchuckEnchants implements Listener {
    /** Allowed enchantments and their maximum levels. */
    private static Map<Enchantment, Integer> allowed() {
        Map<Enchantment, Integer> map = new LinkedHashMap<>();
        map.put(Enchantment.SHARPNESS, 5);
        map.put(Enchantment.UNBREAKING, 3);
        map.put(Enchantment.LOYALTY, 3);
        map.put(Enchantment.MENDING, 1);
        return map;
    }

    private final Nunchucks nunchucks;

    public NunchuckEnchants(Nunchucks nunchucks) { this.nunchucks = nunchucks; }

    // ---- anvil: enchanted books, or combining two pairs of the same type ----

    @EventHandler(priority = EventPriority.HIGH)
    public void onAnvil(PrepareAnvilEvent event) {
        ItemStack left = event.getInventory().getItem(0);
        ItemStack right = event.getInventory().getItem(1);
        NunchuckTier tier = nunchucks.tierOf(left);
        if (tier == null) {
            if (nunchucks.tierOf(right) != null) event.setResult(null);
            return;
        }
        if (right == null || right.isEmpty()) return;      // plain renaming stays vanilla

        Map<Enchantment, Integer> incoming;
        boolean combining = nunchucks.tierOf(right) == tier;
        if (right.getType() == Material.ENCHANTED_BOOK
                && right.getItemMeta() instanceof EnchantmentStorageMeta book) {
            incoming = book.getStoredEnchants();
        } else if (combining) {
            incoming = right.getEnchantments();
        } else {
            event.setResult(null);
            return;
        }

        ItemStack result = left.clone();
        int cost = 0;
        for (Map.Entry<Enchantment, Integer> entry : allowed().entrySet()) {
            Integer added = incoming.get(entry.getKey());
            if (added == null) continue;
            int current = result.getEnchantmentLevel(entry.getKey());
            int level = added == current ? current + 1 : Math.max(current, added);
            level = Math.min(level, entry.getValue());
            if (level > current) {
                result.addUnsafeEnchantment(entry.getKey(), level);
                cost += level * 2;
            }
        }

        ItemMeta meta = result.getItemMeta();
        if (combining) {
            Damageable mine = (Damageable) meta;
            int otherLeft = tier.durability - ((Damageable) right.getItemMeta()).getDamage();
            if (mine.getDamage() > 0) {
                mine.setDamage(Math.max(0, mine.getDamage() - otherLeft - tier.durability * 12 / 100));
                cost += 2;
            }
        }
        if (cost == 0) {
            event.setResult(null);
            return;
        }
        AnvilView view = (AnvilView) event.getView();
        String name = view.getRenameText();
        if (name != null && !name.isBlank() && !name.equals(tier.title + " Nunchucks")) {
            meta.displayName(Component.text(name));
            cost += 1;
        }
        result.setItemMeta(meta);
        event.setResult(result);
        view.setRepairCost(Math.min(cost, 39));
    }

    // ---- enchanting table ----

    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepareTable(PrepareItemEnchantEvent event) {
        ItemStack item = event.getItem();
        if (nunchucks.tierOf(item) == null || !item.getEnchantments().isEmpty()) return;
        int bookshelves = Math.min(15, event.getEnchantmentBonus());
        int top = Math.max(1, bookshelves * 2);
        EnchantmentOffer[] offers = event.getOffers();
        offers[0] = new EnchantmentOffer(Enchantment.UNBREAKING, 1 + bookshelves / 8, Math.max(1, top / 3));
        offers[1] = new EnchantmentOffer(Enchantment.LOYALTY, 1 + bookshelves / 8, Math.max(2, top * 2 / 3));
        offers[2] = new EnchantmentOffer(Enchantment.SHARPNESS, 1 + bookshelves / 5, Math.max(3, top));
        event.setCancelled(false);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onTable(EnchantItemEvent event) {
        if (nunchucks.tierOf(event.getItem()) == null) return;
        int button = event.whichButton();
        Enchantment main = button == 0 ? Enchantment.UNBREAKING
                : button == 1 ? Enchantment.LOYALTY : Enchantment.SHARPNESS;
        int shelves = Math.min(30, event.getExpLevelCost()) / 2;
        int level = 1 + shelves / (button == 2 ? 5 : 8);
        level = Math.min(level, allowed().get(main));

        Map<Enchantment, Integer> toAdd = event.getEnchantsToAdd();
        toAdd.clear();
        toAdd.put(main, level);
        if (button == 2 && ThreadLocalRandom.current().nextBoolean()) {
            toAdd.put(Enchantment.UNBREAKING, 1 + ThreadLocalRandom.current().nextInt(3));
        }
        event.setCancelled(false);
    }
}
