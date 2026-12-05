package me.twistedvoid;

import java.util.List;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.inventory.RecipeChoice;

/** Stats for each material. Damage is the total shown on the item, in half-hearts. */
public enum NunchuckTier {
    WOODEN("Wooden", 4, 5, 59, 15),
    STONE("Stone", 5, 6, 131, 5),
    COPPER("Copper", 5, 6.5, 190, 13),
    IRON("Iron", 6, 7, 250, 14),
    GOLDEN("Golden", 4, 6, 32, 22),
    DIAMOND("Diamond", 7, 9, 1561, 10),
    NETHERITE("Netherite", 8, 11, 2031, 15);

    public final String title;
    public final double melee;
    public final double thrown;
    public final int durability;

    public final int enchantability;

    NunchuckTier(String title, double melee, double thrown, int durability, int enchantability) {
        this.enchantability = enchantability;
        this.title = title;
        this.melee = melee;
        this.thrown = thrown;
        this.durability = durability;
    }

    public String id() { return name().toLowerCase() + "_nunchucks"; }

    /** Crafting material. Netherite is made at a smithing table instead. */
    public RecipeChoice ingredient() {
        return switch (this) {
            case WOODEN -> new RecipeChoice.MaterialChoice(List.copyOf(Tag.PLANKS.getValues()));
            case STONE -> new RecipeChoice.MaterialChoice(Material.COBBLESTONE, Material.COBBLED_DEEPSLATE, Material.BLACKSTONE);
            case COPPER -> new RecipeChoice.MaterialChoice(Material.COPPER_INGOT);
            case IRON -> new RecipeChoice.MaterialChoice(Material.IRON_INGOT);
            case GOLDEN -> new RecipeChoice.MaterialChoice(Material.GOLD_INGOT);
            case DIAMOND -> new RecipeChoice.MaterialChoice(Material.DIAMOND);
            case NETHERITE -> null;
        };
    }
}
