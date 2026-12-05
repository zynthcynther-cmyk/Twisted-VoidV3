package me.twistedvoid;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.List;
import java.util.Random;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

public final class VoidGenerator extends ChunkGenerator {
    private final double density;
    private volatile ArmShapes shapes;
    private volatile long shapesSeed;

    public VoidGenerator(double density) { this.density = density; }

    @Override
    public void generateNoise(WorldInfo world, Random random, int chunkX, int chunkZ, ChunkData data) {
        ArmShapes s = shapes;
        if (s == null || shapesSeed != world.getSeed()) {
            s = new ArmShapes(world.getSeed(), density);
            shapesSeed = world.getSeed();
            shapes = s;
        }
        s.generate(chunkX, chunkZ, data.getMinHeight(), data.getMaxHeight(),
                (x, y, z, kind) -> data.setBlock(x & 15, y, z & 15, Material.BLACK_CONCRETE));
    }

    @Override public boolean shouldGenerateCaves() { return false; }
    @Override public boolean shouldGenerateDecorations() { return false; }
    @Override public boolean shouldGenerateMobs() { return false; }
    @Override public boolean shouldGenerateStructures() { return false; }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        return new Location(world, 0.5, ArmShapes.SPAWN_Y + 2, 0.5);
    }

    /** Biome names from the atmosphere data pack, lowest (pink) to highest (deep purple). */
    private static final String[] BANDS = {
            "void_pink", "void_magenta", "void_orchid", "void_violet", "twisted_void"};

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo world) {
        Biome[] bands = loadBands();
        List<Biome> all = List.copyOf(new java.util.LinkedHashSet<>(java.util.Arrays.asList(bands)));
        return new BiomeProvider() {
            @Override public Biome getBiome(WorldInfo info, int x, int y, int z) {
                int index = Math.max(0, Math.min(bands.length - 1, (y - 30) / 42));
                return bands[index];
            }
            @Override public List<Biome> getBiomes(WorldInfo info) { return all; }
        };
    }

    /** Missing data pack biomes fall back to twisted_void, then to a vanilla biome. */
    private static Biome[] loadBands() {
        var registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME);
        Biome top = registry.get(new NamespacedKey("twistedvoid", "twisted_void"));
        Biome[] bands = new Biome[BANDS.length];
        for (int i = 0; i < bands.length; i++) {
            Biome found = registry.get(new NamespacedKey("twistedvoid", BANDS[i]));
            bands[i] = found != null ? found : top != null ? top : Biome.BASALT_DELTAS;
        }
        return bands;
    }

    /** The top biome from the atmosphere data pack, or a vanilla fallback without it. */
    public static Biome atmosphereBiome() {
        Biome custom = RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME)
                .get(new NamespacedKey("twistedvoid", "twisted_void"));
        return custom != null ? custom : Biome.BASALT_DELTAS;
    }
}
