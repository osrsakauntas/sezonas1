package lt.kodari.metulaikai;

import com.cryptomorin.xseries.XMaterial;
import com.cryptomorin.xseries.particles.XParticle;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Player;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.weather.WeatherChangeEvent;
import org.bukkit.event.world.TimeSkipEvent;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public final class SeasonManager implements Listener {
    private static final int MAX_SURFACE_CHANGES_PER_TICK = 64;
    private static final int MAX_MELT_CHANGES_PER_TICK = 32;
    private static final int MAX_SNOW_COLUMNS_SCANNED_PER_MELT_TICK = 32768;
    private static final int MAX_WATER_FREEZES_PER_TICK = 8;
    private static final Set<String> SNOW_BIOMES = Set.of(
            "ICE_SPIKES", "GROVE", "JAGGED_PEAKS", "COLD_TAIGA", "COLD_BEACH",
            "COLD_OCEAN", "DEEP_COLD_OCEAN", "ICE_MOUNTAINS", "ICE_PLAINS"
    );
    private static final Set<String> NATURAL_SNOW_SURFACES = Set.of(
            "GRASS_BLOCK", "DIRT", "COARSE_DIRT", "PODZOL", "MYCELIUM",
            "STONE", "DEEPSLATE", "MOSS_BLOCK", "ROOTED_DIRT", "MUD"
    );

    private final MetuLaikuPlugin plugin;
    private final File stateFile;
    private final YamlConfiguration state;
    private final WinterBiomeManager winterBiomes;
    private final List<Chunk> snowScanChunks = new ArrayList<>();
    private int snowScanChunkCursor;
    private int snowScanBlockCursor;
    private Season season;
    private long sleptDays;

    public SeasonManager(MetuLaikuPlugin plugin) {
        this.plugin = plugin;
        this.stateFile = new File(plugin.getDataFolder(), "season-state.yml");
        this.state = YamlConfiguration.loadConfiguration(stateFile);

        this.season = Season.parse(state.getString("season", "SPRING"))
                .orElse(Season.SPRING);
        this.sleptDays = Math.max(0L, state.getLong("slept-days", 0L));
        this.winterBiomes = new WinterBiomeManager(plugin, this);
    }

    public void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        winterBiomes.start();
        Bukkit.getScheduler().runTaskTimer(plugin, this::spawnSeasonalFoliageParticles, 40L, 40L);
        long snowfallInterval = Math.max(1L, Math.min(60L,
                plugin.getConfig().getLong("weather.snowfall-interval-seconds", 3L))) * 20L;
        Bukkit.getScheduler().runTaskTimer(plugin, this::snowTick, 20L, snowfallInterval);
        Bukkit.getScheduler().runTaskTimer(plugin, this::snowMeltingTick, 20L, 40L);
        if (plugin.getConfig().getBoolean("weather.enabled", true)) {
            applySeasonWeather();
        }
        saveState();
    }

    public Season getSeason() {
        return season;
    }

    public boolean isManagedWorld(World world) {
        List<String> configuredWorlds = plugin.getConfig().getStringList("worlds");
        if (!configuredWorlds.isEmpty()) {
            return configuredWorlds.contains(world.getName());
        }
        return world.getEnvironment().name().equals("NORMAL");
    }

    public void setSeason(Season season) {
        this.season = season;
        this.sleptDays = 0L;
        seasonChanged();
    }

    public void advanceSeason() {
        setSeason(season.next());
    }

    public long getRemainingDays() {
        return Math.max(0L, getSeasonDurationDays() - sleptDays);
    }

    public long getSeasonDurationDays() {
        return Math.max(1L, plugin.getConfig().getLong("season-duration-slept-days", 30L));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onNightSkipped(TimeSkipEvent event) {
        if (event.getSkipReason() != TimeSkipEvent.SkipReason.NIGHT_SKIP
                || event.getSkipAmount() <= 0L || !isManagedWorld(event.getWorld())) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            sleptDays++;
            if (sleptDays >= getSeasonDurationDays()) {
                advanceSeason();
            } else {
                saveState();
            }
        });
    }

    private void seasonChanged() {
        snowScanChunks.clear();
        snowScanChunkCursor = 0;
        snowScanBlockCursor = 0;
        winterBiomes.refreshSeason();
        if (season != Season.WINTER) {
            meltSnowInLoadedChunks();
        }
        if (plugin.getConfig().getBoolean("weather.enabled", true)) {
            applySeasonWeather();
        }
        Bukkit.broadcastMessage("§5✦ §dMetų laikai §8» §7Metų laikų kaita: dabar yra §f"
                + season.getDisplayName() + "§7!");
        saveState();
    }

    private void applySeasonWeather() {
        double chance = plugin.getConfig().getDouble(
                "weather.storm-chance." + season.name().toLowerCase(), 0.3);
        for (World world : Bukkit.getWorlds()) {
            if (!isManagedWorld(world)) {
                continue;
            }
            boolean storm = season == Season.WINTER || ThreadLocalRandom.current().nextDouble() < chance;
            world.setClearWeatherDuration(0);
            world.setStorm(storm);
            world.setWeatherDuration(12000 + ThreadLocalRandom.current().nextInt(12000));
            world.setThundering(false);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onWeatherChange(WeatherChangeEvent event) {
        if (season == Season.WINTER && isManagedWorld(event.getWorld())
                && plugin.getConfig().getBoolean("weather.enabled", true)
                && !event.toWeatherState()) {
            event.setCancelled(true);
        }
    }

    private void accumulateSnow() {
        com.cryptomorin.xseries.XMaterial.matchXMaterial("SNOW")
                .map(XMaterial::parseMaterial)
                .ifPresent(snowMaterial -> {
                    int attempts = Math.max(1, Math.min(100,
                            plugin.getConfig().getInt("weather.snow-accumulation-attempts-per-player", 18)));
                    for (Player player : Bukkit.getOnlinePlayers()) {
                        World world = player.getWorld();
                        if (!isManagedWorld(world) || !world.hasStorm()) {
                            continue;
                        }
                        for (int i = 0; i < attempts; i++) {
                            int x = player.getLocation().getBlockX()
                                    + ThreadLocalRandom.current().nextInt(-32, 33);
                            int z = player.getLocation().getBlockZ()
                                    + ThreadLocalRandom.current().nextInt(-32, 33);
                            Block ground = world.getHighestBlockAt(x, z);
                            if (ground.getType().name().equals("SNOW")) {
                                if (ground.getBlockData() instanceof org.bukkit.block.data.type.Snow layers
                                        && layers.getLayers() < 8) {
                                    layers.setLayers(layers.getLayers() + 1);
                                    ground.setBlockData(layers, false);
                                }
                                continue;
                            }
                            Block snow = ground.getRelative(0, 1, 0);
                            if (!NATURAL_SNOW_SURFACES.contains(ground.getType().name())
                                    || !snow.getType().isAir()) {
                                continue;
                            }
                            snow.setType(snowMaterial, false);
                        }
                    }
                });
    }

    private void snowTick() {
        if (season != Season.WINTER) {
            return;
        }
        freezeWaterInLoadedChunks();
        for (World world : Bukkit.getWorlds()) {
            if (isManagedWorld(world) && plugin.getConfig().getBoolean("weather.enabled", true)
                    && !world.hasStorm()) {
                world.setClearWeatherDuration(0);
                world.setStorm(true);
                world.setWeatherDuration(12000);
                world.setThundering(false);
            }
        }
        if (!plugin.getConfig().getBoolean("weather.snow-accumulation", true)) {
            return;
        }
        XParticle.of("SNOWFLAKE").ifPresent(particle -> {
            int particleCount = Math.max(1, Math.min(100,
                    plugin.getConfig().getInt("weather.snow-particles-per-player", 24)));
            for (Player player : Bukkit.getOnlinePlayers()) {
                World world = player.getWorld();
                if (!isManagedWorld(world)) {
                    continue;
                }
                Location location = player.getLocation();
                for (int i = 0; i < particleCount; i++) {
                    Location snowflake = location.clone().add(
                            ThreadLocalRandom.current().nextInt(-32, 33),
                            ThreadLocalRandom.current().nextInt(4, 10),
                            ThreadLocalRandom.current().nextInt(-32, 33));
                    world.spawnParticle(particle.get(), snowflake, 1,
                            0.2, 0.2, 0.2, 0.01);
                }
            }
        });
        accumulateSnow();
    }

    private void snowMeltingTick() {
        if (season != Season.WINTER) {
            meltSnowInLoadedChunks();
        }
    }

    private void spawnSeasonalFoliageParticles() {
        if (!plugin.getConfig().getBoolean("environment.seasonal-foliage-particles", true)) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            World world = player.getWorld();
            if (!isManagedWorld(world)) {
                continue;
            }
            Location playerLocation = player.getLocation();
            for (int i = 0; i < 4; i++) {
                int x = playerLocation.getBlockX() + ThreadLocalRandom.current().nextInt(-8, 9);
                int y = playerLocation.getBlockY() + ThreadLocalRandom.current().nextInt(2, 9);
                int z = playerLocation.getBlockZ() + ThreadLocalRandom.current().nextInt(-8, 9);
                if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                    continue;
                }
                Block leaves = world.getBlockAt(x, y, z);
                if (!leaves.getType().name().endsWith("_LEAVES")) {
                    continue;
                }
                Location particleLocation = leaves.getLocation().add(0.5, 0.3, 0.5);
                switch (season) {
                    case SPRING -> XParticle.of("CHERRY_LEAVES").ifPresent(particle ->
                            world.spawnParticle(particle.get(), particleLocation, 3,
                                    0.3, 0.3, 0.3, 0.01));
                    case SUMMER -> XParticle.of("HAPPY_VILLAGER").ifPresent(particle ->
                            world.spawnParticle(particle.get(), particleLocation, 3,
                                    0.3, 0.3, 0.3, 0.01));
                    case AUTUMN -> XParticle.of("DUST").ifPresent(particle ->
                            world.spawnParticle(particle.get(), particleLocation, 4,
                                    0.35, 0.3, 0.35, 0,
                                    new Particle.DustOptions(Color.fromRGB(205, 112, 35), 1.0f)));
                    case WINTER -> XParticle.of("SNOWFLAKE").ifPresent(particle ->
                            world.spawnParticle(particle.get(), particleLocation, 3,
                                    0.3, 0.3, 0.3, 0.01));
                }
            }
        }
    }

    private void meltSnowInLoadedChunks() {
        processLoadedSurfaceBlocks(MAX_MELT_CHANGES_PER_TICK);
    }

    private void freezeWaterInLoadedChunks() {
        processLoadedSurfaceBlocks(MAX_SURFACE_CHANGES_PER_TICK);
    }

    private void processLoadedSurfaceBlocks(int maxChanges) {
        Material airMaterial = XMaterial.matchXMaterial("AIR")
                .map(XMaterial::parseMaterial).orElse(null);
        Material iceMaterial = XMaterial.matchXMaterial("ICE")
                .map(XMaterial::parseMaterial).orElse(null);
        Material waterMaterial = XMaterial.matchXMaterial("WATER")
                .map(XMaterial::parseMaterial).orElse(null);
        if (airMaterial == null || iceMaterial == null || waterMaterial == null) {
            return;
        }
        int changed = 0;
        int scannedColumns = 0;
        while (changed < maxChanges
                && scannedColumns < MAX_SNOW_COLUMNS_SCANNED_PER_MELT_TICK) {
            if (snowScanChunkCursor >= snowScanChunks.size()) {
                snowScanChunks.clear();
                snowScanChunkCursor = 0;
                snowScanBlockCursor = 0;
                for (World world : Bukkit.getWorlds()) {
                    if (!isManagedWorld(world)) {
                        continue;
                    }
                    for (Chunk chunk : world.getLoadedChunks()) {
                        snowScanChunks.add(chunk);
                    }
                }
                if (snowScanChunks.isEmpty()) {
                    return;
                }
            }

            Chunk chunk = snowScanChunks.get(snowScanChunkCursor);
            World world = chunk.getWorld();
            if (!world.isChunkLoaded(chunk.getX(), chunk.getZ())) {
                snowScanChunkCursor++;
                snowScanBlockCursor = 0;
                continue;
            }

            int localColumn = snowScanBlockCursor++;
            if (snowScanBlockCursor >= 256) {
                snowScanChunkCursor++;
                snowScanBlockCursor = 0;
            }
            scannedColumns++;

            int x = (chunk.getX() << 4) + (localColumn & 15);
            int z = (chunk.getZ() << 4) + (localColumn >> 4);
            Block surface = world.getHighestBlockAt(x, z, HeightMap.WORLD_SURFACE);

            if (season == Season.WINTER) {
                if (!surface.getType().name().equals("WATER")
                        || !(surface.getBlockData() instanceof Levelled water)
                        || water.getLevel() != 0
                        || !surface.getRelative(0, 1, 0).getType().isAir()
                        || !isAdjacentToShoreOrIce(world, x, surface.getY(), z,
                        iceMaterial, waterMaterial)
                        || ThreadLocalRandom.current().nextInt(4) != 0) {
                    continue;
                }
                surface.setType(iceMaterial, false);
                changed++;
                if (changed >= MAX_WATER_FREEZES_PER_TICK) {
                    return;
                }
                continue;
            }

            String surfaceType = surface.getType().name();
            if (surfaceType.equals("ICE") || surfaceType.equals("FROSTED_ICE")) {
                surface.setType(waterMaterial, true);
                changed++;
                continue;
            }
            if (!plugin.getConfig().getBoolean("weather.snow-melting", true)
                    || !surfaceType.equals("SNOW")
                    || isSnowBiome(surface.getBiome().name())
                    || !(surface.getBlockData() instanceof org.bukkit.block.data.type.Snow layers)) {
                continue;
            }
            if (layers.getLayers() > 1) {
                layers.setLayers(layers.getLayers() - 1);
                surface.setBlockData(layers, false);
            } else {
                surface.setType(airMaterial, true);
            }
            changed++;
        }
    }

    private boolean isAdjacentToShoreOrIce(World world, int x, int y, int z,
                                            Material iceMaterial, Material waterMaterial) {
        int[][] directions = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] direction : directions) {
            int adjacentX = x + direction[0];
            int adjacentZ = z + direction[1];
            if (!world.isChunkLoaded(adjacentX >> 4, adjacentZ >> 4)) {
                continue;
            }
            Material adjacentType = world.getBlockAt(adjacentX, y, adjacentZ).getType();
            if (adjacentType.equals(iceMaterial)
                    || (!adjacentType.equals(waterMaterial) && adjacentType.isSolid())) {
                return true;
            }
        }
        return false;
    }

    private boolean isSnowBiome(String biomeName) {
        return biomeName.startsWith("SNOWY_") || biomeName.startsWith("FROZEN_")
                || SNOW_BIOMES.contains(biomeName);
    }

    public void saveState() {
        state.set("season", season.name());
        state.set("slept-days", sleptDays);
        state.set("season-ends-at", null);
        state.set("generated-snow", null);
        try {
            state.save(stateFile);
        } catch (IOException exception) {
            plugin.getLogger().severe("Nepavyko išsaugoti metų laikų būsenos: "
                    + exception.getMessage());
        }
    }
}