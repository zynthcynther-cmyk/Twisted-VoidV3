package me.twistedvoid;

import java.util.Objects;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.command.PluginCommand;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.java.JavaPlugin;

public final class TwistedVoidPlugin extends JavaPlugin {
    private Nunchucks nunchucks;
    private NunchuckListener listener;
    private World voidWorld;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        String worldName = getConfig().getString("dimension.world-name", "twisted_void_v2");
        double density = getConfig().getDouble("dimension.island-density", 0.75);
        voidWorld = new WorldCreator(worldName)
                .environment(World.Environment.NETHER)   // no daylight cycle, murky fog
                .generator(new VoidGenerator(density))
                .generateStructures(false)
                .createWorld();
        if (voidWorld == null) {
            getLogger().severe("Could not create the world " + worldName);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        if (VoidGenerator.atmosphereBiome() == org.bukkit.block.Biome.BASALT_DELTAS) {
            getLogger().warning("Atmosphere data pack not found. Using the gray Basalt Deltas look. See README.");
        } else {
            getLogger().info("Purple-black atmosphere data pack found.");
        }

        nunchucks = new Nunchucks(this);
        nunchucks.registerRecipes();
        listener = new NunchuckListener(this, nunchucks);
        getServer().getPluginManager().registerEvents(listener, this);

        VoidDimension dimension = new VoidDimension(this, voidWorld);
        getServer().getPluginManager().registerEvents(dimension, this);
        dimension.startAmbience();

        getServer().getPluginManager().registerEvents(new NunchuckEnchants(nunchucks), this);

        PluginCommand tv = Objects.requireNonNull(getCommand("twistedvoid"));
        tv.setExecutor(dimension);
        tv.setTabCompleter(dimension);
        PluginCommand nc = Objects.requireNonNull(getCommand("nunchucks"));
        NunchuckCommand command = new NunchuckCommand(nunchucks);
        nc.setExecutor(command);
        nc.setTabCompleter(command);
    }

    @Override
    public void onDisable() {
        if (listener != null) listener.returnAll();
        Bukkit.getScheduler().cancelTasks(this);
    }

    @Override
    public ChunkGenerator getDefaultWorldGenerator(String worldName, String id) {
        return new VoidGenerator(getConfig().getDouble("dimension.island-density", 0.75));
    }
}
