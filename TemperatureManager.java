package lt.kodari.metulaikai;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Lightable;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class TemperatureManager {
    private final MetuLaikuPlugin plugin;
    private final SeasonManager seasonManager;
    private final Map<UUID, Double> bodyTemperatures = new HashMap<>();
    private final Map<UUID, Integer> coldSeconds = new HashMap<>();
    private final Map<UUID, Integer> hotSeconds = new HashMap<>();
    private final Map<UUID, Integer> wetSeconds = new HashMap<>();
    private final Map<UUID, BossBar> activeDisplays = new HashMap<>();

    public TemperatureManager(MetuLaikuPlugin plugin, SeasonManager seasonManager) {
        this.plugin = plugin;
        this.seasonManager = seasonManager;
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void stop() {
        for (BossBar bar : activeDisplays.values()) {
            bar.removeAll();
        }
        activeDisplays.clear();
    }

    public boolean isWarmCropSpot(Block crop) {
        Location location = crop.getLocation();
        return isSheltered(location)
                && crop.getLightLevel() >= 9
                && (findHeatBonus(location, 4) >= 3.0 || crop.getLightLevel() >= 13);
    }

    public double getBodyTemperature(Player player) {
        return bodyTemperatures.getOrDefault(player.getUniqueId(), 18.0);
    }

    public double getAmbientTemperature(Player player) {
        return calculateTarget(player);
    }

    public boolean isSheltered(Location location) {
        int roofY = location.getWorld().getHighestBlockYAt(
                location.getBlockX(), location.getBlockZ());
        return roofY > location.getBlockY() + 1;
    }

    private void tick() {
        Set<UUID> online = new HashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            online.add(player.getUniqueId());
            if (!seasonManager.isManagedWorld(player.getWorld())) {
                BossBar bar = activeDisplays.remove(player.getUniqueId());
                if (bar != null) {
                    bar.removeAll();
                }
                continue;
            }
            updatePlayer(player);
        }
        activeDisplays.entrySet().removeIf(entry -> {
            if (online.contains(entry.getKey())) {
                return false;
            }
            entry.getValue().removeAll();
            return true;
        });
        bodyTemperatures.keySet().removeIf(id -> !online.contains(id));
        coldSeconds.keySet().removeIf(id -> !online.contains(id));
        hotSeconds.keySet().removeIf(id -> !online.contains(id));
        wetSeconds.keySet().removeIf(id -> !online.contains(id));
    }

    private void updatePlayer(Player player) {
        UUID id = player.getUniqueId();
        int wetDuration = Math.max(0, plugin.getConfig().getInt("temperature.wet-duration-seconds", 60));
        if (player.isInWater()) {
            wetSeconds.put(id, wetDuration);
        } else {
            int remaining = wetSeconds.getOrDefault(id, 0);
            if (remaining > 0) {
                wetSeconds.put(id, remaining - 1);
            } else {
                wetSeconds.remove(id);
            }
        }
        double current = bodyTemperatures.getOrDefault(id, 18.0);
        double target = calculateTarget(player);
        double rate = player.isInWater() ? 0.12 : 0.04;
        double limit = player.isInWater() ? 1.2 : 0.5;
        double change = Math.max(-limit, Math.min(limit, (target - current) * rate));
        double body = current + change;
        bodyTemperatures.put(id, body);

        double freezeStart = plugin.getConfig().getDouble("temperature.freeze-start-c", 0.0);
        if (body < freezeStart) {
            player.setFreezeTicks(Math.min(140, player.getFreezeTicks() + 10));
        } else {
            player.setFreezeTicks(Math.max(0, player.getFreezeTicks() - 20));
        }

        double coldDamage = plugin.getConfig().getDouble("temperature.cold-damage-c", -8.0);
        int cold = body <= coldDamage ? coldSeconds.getOrDefault(id, 0) + 1 : 0;
        coldSeconds.put(id, cold);
        if (cold >= 10) {
            player.damage(plugin.getConfig().getDouble("temperature.cold-damage-per-hit", 1.0));
            coldSeconds.put(id, 0);
        }

        double heatDamage = plugin.getConfig().getDouble("temperature.heat-damage-c", 48.0);
        int hot = body >= heatDamage ? hotSeconds.getOrDefault(id, 0) + 1 : 0;
        hotSeconds.put(id, hot);
        if (hot >= 10) {
            player.damage(plugin.getConfig().getDouble("temperature.heat-damage-per-hit", 1.0));
            hotSeconds.put(id, 0);
        }
        showTemperature(player, body);
    }

    private double calculateTarget(Player player) {
        String path = switch (seasonManager.getSeason()) {
            case SPRING -> "temperature.spring-base-c";
            case SUMMER -> "temperature.summer-base-c";
            case AUTUMN -> "temperature.autumn-base-c";
            case WINTER -> "temperature.winter-base-c";
        };
        Location location = player.getLocation();
        World world = player.getWorld();
        Block feet = location.getBlock();
        boolean sheltered = isSheltered(location);
        double ambient = plugin.getConfig().getDouble(path, 10.0);
        double biomeTemperature = feet.getTemperature();
        ambient += Math.max(-8.0, Math.min(10.0, (biomeTemperature - 0.8) * 12.0));

        if (world.getEnvironment().name().equals("NETHER")) {
            ambient += 25.0;
        }
        if (location.getBlockY() > 100) {
            ambient -= Math.min(10.0, (location.getBlockY() - 100) * 0.08);
        }
        if (world.hasStorm() && !sheltered) {
            ambient -= 7.0;
        }
        if (sheltered) {
            ambient += 3.0;
        }
        ambient += findHeatBonus(location, 5);
        ambient += clothingInsulation(player);
        if (world.hasStorm() && !sheltered && wearsLeather(player)) {
            ambient -= 2.0;
        }
        if (player.isInWater()) {
            ambient -= Math.max(0.0, plugin.getConfig().getDouble("temperature.water-cooling-c", 10.0));
            if (seasonManager.getSeason() == Season.WINTER) {
                ambient -= Math.max(0.0, plugin.getConfig().getDouble("temperature.winter-water-extra-c", 12.0));
            }
        } else if (wetSeconds.getOrDefault(player.getUniqueId(), 0) > 0) {
            ambient -= Math.max(0.0, plugin.getConfig().getDouble("temperature.wet-cooling-c", 4.0));
        }
        return ambient;
    }

    private double clothingInsulation(Player player) {
        double insulation = 0.0;
        for (ItemStack item : player.getInventory().getArmorContents()) {
            if (item == null || item.getType().isAir()) {
                continue;
            }
            String name = item.getType().name();
            if (name.startsWith("LEATHER_")) {
                insulation += 2.5;
            } else if (name.startsWith("CHAINMAIL_")) {
                insulation += 0.8;
            } else if (name.startsWith("GOLDEN_")) {
                insulation += 1.1;
            } else if (name.startsWith("IRON_")) {
                insulation += 0.5;
            } else if (name.startsWith("DIAMOND_")) {
                insulation += 0.7;
            } else if (name.startsWith("NETHERITE_")) {
                insulation += 1.0;
            }
        }
        return Math.min(10.0, insulation);
    }

    private boolean wearsLeather(Player player) {
        for (ItemStack item : player.getInventory().getArmorContents()) {
            if (item != null && item.getType().name().startsWith("LEATHER_")) {
                return true;
            }
        }
        return false;
    }

    private double findHeatBonus(Location center, int radius) {
        double best = 0.0;
        World world = center.getWorld();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -3; y <= 3; y++) {
                for (int z = -radius; z <= radius; z++) {
                    double distanceSquared = x * x + y * y + z * z;
                    if (distanceSquared > radius * radius) {
                        continue;
                    }
                    Block block = world.getBlockAt(center.getBlockX() + x,
                            center.getBlockY() + y, center.getBlockZ() + z);
                    String name = block.getType().name();
                    boolean heatSource = name.equals("CAMPFIRE")
                            || name.equals("SOUL_CAMPFIRE")
                            || name.equals("FURNACE")
                            || name.equals("BLAST_FURNACE")
                            || name.equals("SMOKER")
                            || name.equals("LAVA")
                            || name.equals("FIRE")
                            || name.equals("SOUL_FIRE");
                    if (!heatSource || (block.getBlockData() instanceof Lightable lightable && !lightable.isLit())) {
                        continue;
                    }
                    double bonus = Math.max(0.0, 12.0 - Math.sqrt(distanceSquared) * 2.0);
                    best = Math.max(best, bonus);
                }
            }
        }
        return best;
    }

    private void showTemperature(Player player, double body) {
        Season season = seasonManager.getSeason();
        String icon = switch (season) {
            case SPRING -> "✿";
            case SUMMER -> "☀";
            case AUTUMN -> "❧";
            case WINTER -> "❄";
        };
        String title = "§f" + icon + " Sezonas: " + season.getDisplayName()
                + "§8  │  §f" + String.format(Locale.ROOT, "Temperatūra: %.1f °C", body);
        BossBar bar = activeDisplays.computeIfAbsent(player.getUniqueId(), id ->
                Bukkit.createBossBar(title, BarColor.WHITE, BarStyle.SOLID));
        bar.setTitle(title);
        bar.setProgress(1.0);
        bar.addPlayer(player);
        bar.setVisible(true);
    }
}