package me.twistedvoid;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

public final class NunchuckListener implements Listener {
    private static final int MAX_FLIGHT_TICKS = 40;

    private final TwistedVoidPlugin plugin;
    private final Nunchucks nunchucks;
    /** Projectile id -> the item that is currently in the air. */
    private final Map<UUID, Flight> flights = new HashMap<>();
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private boolean applyingThrownHit;

    private static final class Flight {
        UUID owner;
        ItemStack item;
        NunchuckTier tier;
        Snowball projectile;
        BukkitTask task;
        ItemDisplay returning;     // set once the nunchucks are flying back
        int slot;
        int age;
    }

    public NunchuckListener(TwistedVoidPlugin plugin, Nunchucks nunchucks) {
        this.plugin = plugin;
        this.nunchucks = nunchucks;
    }

    // ---- throwing ----

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;
        Player player = event.getPlayer();
        ItemStack held = player.getInventory().getItemInMainHand();
        NunchuckTier tier = nunchucks.tierOf(held);
        if (tier == null || player.getGameMode() == GameMode.SPECTATOR) return;
        if (event.useItemInHand() == Event.Result.DENY) return;

        Block block = event.getClickedBlock();
        if (block != null && block.getType().isInteractable() && !player.isSneaking()) return;

        long now = System.currentTimeMillis();
        if (now < cooldowns.getOrDefault(player.getUniqueId(), 0L)) return;
        long cooldown = (long) (plugin.getConfig().getDouble("nunchucks.throw-cooldown-seconds", 1.0) * 1000);
        cooldowns.put(player.getUniqueId(), now + cooldown);
        event.setCancelled(true);

        ItemStack thrown = held.clone();
        double speed = plugin.getConfig().getDouble("nunchucks.throw-speed", 1.8);
        Snowball ball = player.launchProjectile(Snowball.class,
                player.getEyeLocation().getDirection().multiply(speed));
        if (!ball.isValid()) return;       // another plugin blocked the launch
        ball.setItem(nunchucks.thrownLook(thrown, tier));
        ball.setPersistent(false);
        player.getInventory().setItemInMainHand(null);

        Flight flight = new Flight();
        flight.owner = player.getUniqueId();
        flight.item = thrown;
        flight.tier = tier;
        flight.projectile = ball;
        flight.slot = player.getInventory().getHeldItemSlot();
        UUID id = ball.getUniqueId();
        flights.put(id, flight);
        // Safety net: the item comes back even if the projectile never hits anything.
        flight.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!ball.isValid() || ++flight.age >= MAX_FLIGHT_TICKS) startReturn(id, false);
        }, 1L, 1L);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, 1.4f);
    }

    @EventHandler
    public void onHit(ProjectileHitEvent event) {
        UUID id = event.getEntity().getUniqueId();
        Flight flight = flights.get(id);
        if (flight == null) return;
        event.setCancelled(true);          // no normal snowball effects
        if (flight.returning != null) return;

        boolean hurt = false;
        Entity target = event.getHitEntity();
        Player owner = Bukkit.getPlayer(flight.owner);
        if (owner != null && target instanceof LivingEntity living && !target.equals(owner)) {
            DamageSource source = DamageSource.builder(DamageType.THROWN)
                    .withCausingEntity(owner)
                    .withDirectEntity(flight.projectile)
                    .build();
            double before = living.getHealth();
            applyingThrownHit = true;
            try {
                int sharpness = flight.item.getEnchantmentLevel(Enchantment.SHARPNESS);
                double bonus = sharpness > 0 ? 0.5 * sharpness + 0.5 : 0;   // same as a sword
                living.damage(flight.tier.thrown + bonus, source);
            } finally {
                applyingThrownHit = false;
            }
            hurt = living.getHealth() < before;
            living.getWorld().playSound(living.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.0f, 0.8f);
        }
        startReturn(id, hurt);
    }

    /** Applies wear, then flies the nunchucks back. Higher Loyalty means a faster trip. */
    private void startReturn(UUID id, boolean wear) {
        Flight flight = flights.get(id);
        if (flight == null || flight.returning != null) return;
        flight.task.cancel();
        Location from = flight.projectile.getLocation();
        flight.projectile.remove();

        Player owner = Bukkit.getPlayer(flight.owner);
        if (wear && applyWear(flight, owner)) {      // it broke
            flights.remove(id);
            return;
        }
        if (owner == null || owner.isDead() || !owner.getWorld().equals(from.getWorld())) {
            finish(id);
            return;
        }

        int loyalty = Math.min(3, flight.item.getEnchantmentLevel(Enchantment.LOYALTY));
        double speed = Math.max(0.1, plugin.getConfig().getDouble(
                "nunchucks.return-speed." + loyalty, 0.5 + 0.5 * loyalty));
        from.setYaw(0);
        from.setPitch(0);
        flight.returning = from.getWorld().spawn(from, ItemDisplay.class, display -> {
            display.setItemStack(nunchucks.thrownLook(flight.item, flight.tier));
            display.setBillboard(Display.Billboard.CENTER);
            display.setPersistent(false);
            display.setTeleportDuration(1);
        });
        flight.age = 0;
        flight.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            Player p = Bukkit.getPlayer(flight.owner);
            ItemDisplay display = flight.returning;
            if (p == null || p.isDead() || !display.isValid()
                    || !p.getWorld().equals(display.getWorld()) || ++flight.age > 200) {
                finish(id);
                return;
            }
            Location now = display.getLocation();
            Vector toOwner = p.getEyeLocation().subtract(0, 0.4, 0).toVector().subtract(now.toVector());
            if (toOwner.length() <= speed + 0.8) {
                finish(id);
                return;
            }
            display.teleport(now.add(toOwner.normalize().multiply(speed)));
        }, 1L, 1L);
    }

    /** Uses one point of durability, respecting Unbreaking. Returns true if the item broke. */
    private boolean applyWear(Flight flight, Player owner) {
        if (owner != null && owner.getGameMode() == GameMode.CREATIVE) return false;
        int unbreaking = flight.item.getEnchantmentLevel(Enchantment.UNBREAKING);
        if (ThreadLocalRandom.current().nextInt(unbreaking + 1) != 0) return false;
        ItemMeta meta = flight.item.getItemMeta();
        Damageable damageable = (Damageable) meta;
        damageable.setDamage(damageable.getDamage() + 1);
        flight.item.setItemMeta(meta);
        if (damageable.getDamage() < flight.tier.durability) return false;
        if (owner != null) owner.playSound(owner.getLocation(), Sound.ENTITY_ITEM_BREAK, 1.0f, 1.0f);
        return true;
    }

    /** Ends a throw and gives the item back exactly once. */
    private void finish(UUID id) {
        Flight flight = flights.remove(id);
        if (flight == null) return;
        flight.task.cancel();
        Location last = flight.returning != null
                ? flight.returning.getLocation() : flight.projectile.getLocation();
        flight.projectile.remove();
        if (flight.returning != null) flight.returning.remove();

        Player owner = Bukkit.getPlayer(flight.owner);
        ItemStack item = flight.item;

        if (owner == null) {
            last.getWorld().dropItemNaturally(last, item);
        } else if (owner.isDead()) {
            owner.getWorld().dropItemNaturally(owner.getLocation(), item);
        } else {
            ItemStack inSlot = owner.getInventory().getItem(flight.slot);
            if (inSlot == null || inSlot.isEmpty()) {
                owner.getInventory().setItem(flight.slot, item);
            } else {
                for (ItemStack left : owner.getInventory().addItem(item).values()) {
                    owner.getWorld().dropItemNaturally(owner.getLocation(), left);
                }
            }
            owner.playSound(owner.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.8f, 0.8f);
        }
    }

    public void returnAll() {
        for (UUID id : new ArrayList<>(flights.keySet())) finish(id);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        UUID player = event.getPlayer().getUniqueId();
        for (Map.Entry<UUID, Flight> entry : new ArrayList<>(flights.entrySet())) {
            if (entry.getValue().owner.equals(player)) finish(entry.getKey());
        }
        cooldowns.remove(player);
    }

    // ---- melee wear ----

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMelee(EntityDamageByEntityEvent event) {
        if (applyingThrownHit || event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (!(event.getDamager() instanceof Player player) || !(event.getEntity() instanceof LivingEntity)) return;
        if (player.getGameMode() == GameMode.CREATIVE) return;
        if (nunchucks.tierOf(player.getInventory().getItemInMainHand()) == null) return;
        player.damageItemStack(EquipmentSlot.HAND, 1);
    }

    // ---- stop nunchucks being used as ordinary sticks ----

    @EventHandler
    public void onCraft(PrepareItemCraftEvent event) {
        for (ItemStack item : event.getInventory().getMatrix()) {
            if (nunchucks.tierOf(item) != null) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler
    public void onFuel(FurnaceBurnEvent event) {
        if (nunchucks.tierOf(event.getFuel()) != null) event.setCancelled(true);
    }

    // ---- netherite ----

    @EventHandler
    public void onSmithing(PrepareSmithingEvent event) {
        ItemStack base = event.getInventory().getItem(1);
        NunchuckTier baseTier = nunchucks.tierOf(base);
        ItemStack result = event.getResult();
        boolean netheriteResult = nunchucks.tierOf(result) == NunchuckTier.NETHERITE;

        if (baseTier == NunchuckTier.DIAMOND && netheriteResult) {
            ItemStack upgraded = nunchucks.create(NunchuckTier.NETHERITE);
            upgraded.addUnsafeEnchantments(base.getEnchantments());
            ItemMeta meta = upgraded.getItemMeta();
            ((Damageable) meta).setDamage(((Damageable) base.getItemMeta()).getDamage());
            upgraded.setItemMeta(meta);
            event.setResult(upgraded);
        } else if (netheriteResult || baseTier != null) {
            event.setResult(null);         // plain sticks or the wrong tier
        }
    }

    /** Dropped netherite nunchucks survive fire and lava, like other netherite gear. */
    @EventHandler(ignoreCancelled = true)
    public void onItemBurn(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Item item)) return;
        if (nunchucks.tierOf(item.getItemStack()) != NunchuckTier.NETHERITE) return;
        switch (event.getCause()) {
            case FIRE, FIRE_TICK, LAVA -> event.setCancelled(true);
            default -> { }
        }
    }
}
