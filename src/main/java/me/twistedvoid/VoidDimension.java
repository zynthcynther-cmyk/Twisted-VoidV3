package me.twistedvoid;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class VoidDimension implements TabExecutor, Listener {
    private final TwistedVoidPlugin plugin;
    private final World world;
    private final NamespacedKey returnKey;

    public VoidDimension(TwistedVoidPlugin plugin, World world) {
        this.plugin = plugin;
        this.world = world;
        this.returnKey = new NamespacedKey("twistedvoid", "return_location");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }
        String action = args.length > 0 ? args[0].toLowerCase() : "enter";
        if (action.equals("enter")) enter(player);
        else if (action.equals("leave")) leave(player);
        else return false;
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        return args.length == 1
                ? List.of("enter", "leave").stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList()
                : List.of();
    }

    private void enter(Player player) {
        if (player.getWorld().equals(world)) {
            player.sendMessage("You are already in the Twisted Void.");
            return;
        }
        Location from = player.getLocation();
        String saved = from.getWorld().getName() + ";" + from.getX() + ";" + from.getY() + ";" + from.getZ();

        world.getChunkAtAsync(0, 0).thenAccept(chunk -> {
            // Land on top of whatever is highest at the spawn point, so nobody suffocates.
            int top = world.getHighestBlockYAt(0, 0);
            Location to = new Location(world, 0.5, top + 1, 0.5);
            player.teleportAsync(to).thenAccept(ok -> {
                if (ok) {
                    player.getPersistentDataContainer().set(returnKey, PersistentDataType.STRING, saved);
                    player.setFallDistance(0);
                }
            });
        });
    }

    private void leave(Player player) {
        if (!player.getWorld().equals(world)) {
            player.sendMessage("You are not in the Twisted Void.");
            return;
        }
        PersistentDataContainer data = player.getPersistentDataContainer();
        Location target = Bukkit.getWorlds().get(0).getSpawnLocation();
        String saved = data.get(returnKey, PersistentDataType.STRING);
        if (saved != null) {
            String[] p = saved.split(";");
            World back = Bukkit.getWorld(p[0]);
            if (back != null) {
                target = new Location(back, Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]));
            }
        }
        player.teleportAsync(target).thenAccept(ok -> {
            if (ok) player.setFallDistance(0);
        });
    }

    @EventHandler
    public void onSpawn(CreatureSpawnEvent event) {
        // Stops ghasts and magma cubes from the borrowed biome.
        if (event.getLocation().getWorld().equals(world)
                && event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL) {
            event.setCancelled(true);
        }
    }

    public void startAmbience() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            boolean darkness = plugin.getConfig().getBoolean("dimension.darkness-pulses", true);
            ThreadLocalRandom random = ThreadLocalRandom.current();
            for (Player player : world.getPlayers()) {
                if (random.nextInt(4) == 0) {
                    player.playSound(player.getLocation(), Sound.AMBIENT_CAVE, 1.0f, 0.5f + random.nextFloat() * 0.4f);
                }
                if (random.nextInt(12) == 0) {
                    player.playSound(player.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1.0f, 0.7f);
                    if (darkness) {
                        player.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 120, 0, true, false, false));
                    }
                }
            }
        }, 100L, 100L);
    }
}
