package me.twistedvoid;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.SmithingTransformRecipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/** Creates and recognises the nunchuck items. */
public final class Nunchucks {
    private final TwistedVoidPlugin plugin;
    private final NamespacedKey tierKey;

    public Nunchucks(TwistedVoidPlugin plugin) {
        this.plugin = plugin;
        this.tierKey = new NamespacedKey("twistedvoid", "nunchuck_tier");
    }

    public ItemStack create(NunchuckTier tier) {
        ItemStack item = new ItemStack(Material.STICK);
        ItemMeta meta = item.getItemMeta();
        meta.itemName(Component.text(tier.title + " Nunchucks"));
        meta.lore(List.of(
                line("Reach: " + plugin.getConfig().getDouble("nunchucks.reach", 5.0) + " blocks"),
                line("Thrown damage: " + tier.thrown),
                line("Right-click to throw")));
        meta.getPersistentDataContainer().set(tierKey, PersistentDataType.STRING, tier.name());
        meta.setMaxStackSize(1);
        if (plugin.getConfig().getBoolean("nunchucks.custom-model", true)) {
            meta.setItemModel(new NamespacedKey("twistedvoid", tier.id()));
        }
        ((Damageable) meta).setMaxDamage(tier.durability);

        // Player base values: 1 attack damage, 4 attack speed, 3 entity reach.
        modifier(meta, Attribute.ATTACK_DAMAGE, "damage", tier.melee - 1.0);
        modifier(meta, Attribute.ATTACK_SPEED, "speed",
                plugin.getConfig().getDouble("nunchucks.attack-speed", 2.2) - 4.0);
        modifier(meta, Attribute.ENTITY_INTERACTION_RANGE, "reach",
                plugin.getConfig().getDouble("nunchucks.reach", 5.0) - 3.0);

        meta.setEnchantable(tier.enchantability);   // lets the enchanting table accept it

        item.setItemMeta(meta);
        return item;
    }

    private void modifier(ItemMeta meta, Attribute attribute, String name, double amount) {
        meta.addAttributeModifier(attribute, new AttributeModifier(
                new NamespacedKey(plugin, "nunchuck_" + name), amount,
                AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
    }

    private static Component line(String text) {
        return Component.text(text, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false);
    }

    /** A copy that shows the stretched-out model while it is in the air. */
    public ItemStack thrownLook(ItemStack original, NunchuckTier tier) {
        ItemStack copy = original.clone();
        if (plugin.getConfig().getBoolean("nunchucks.custom-model", true)) {
            ItemMeta meta = copy.getItemMeta();
            meta.setItemModel(new NamespacedKey("twistedvoid", tier.id() + "_thrown"));
            copy.setItemMeta(meta);
        }
        return copy;
    }

    /** Returns the tier, or null if the item is not a pair of nunchucks. */
    public NunchuckTier tierOf(ItemStack item) {
        if (item == null || item.getType() != Material.STICK || !item.hasItemMeta()) return null;
        String name = item.getItemMeta().getPersistentDataContainer().get(tierKey, PersistentDataType.STRING);
        if (name == null) return null;
        try {
            return NunchuckTier.valueOf(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public void registerRecipes() {
        for (NunchuckTier tier : NunchuckTier.values()) {
            if (tier == NunchuckTier.NETHERITE) continue;
            NamespacedKey key = new NamespacedKey(plugin, tier.id());
            ShapedRecipe recipe = new ShapedRecipe(key, create(tier));
            recipe.shape("SSS", "M M", "M M");
            recipe.setIngredient('S', Material.STRING);
            recipe.setIngredient('M', tier.ingredient());
            Bukkit.removeRecipe(key);
            Bukkit.addRecipe(recipe);
        }
        NamespacedKey key = new NamespacedKey(plugin, NunchuckTier.NETHERITE.id());
        Bukkit.removeRecipe(key);
        // The base is checked to be diamond nunchucks in NunchuckListener.
        Bukkit.addRecipe(new SmithingTransformRecipe(key, create(NunchuckTier.NETHERITE),
                new RecipeChoice.MaterialChoice(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE),
                new RecipeChoice.MaterialChoice(Material.STICK),
                new RecipeChoice.MaterialChoice(Material.NETHERITE_INGOT),
                false));
    }
}
