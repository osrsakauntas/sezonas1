package lt.kodari.metulaikai;

import org.bukkit.block.Block;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Bee;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public final class CropGrowthListener implements Listener {
    private static final Map<String, String> HARVEST_PRODUCTS = Map.of(
            "WHEAT", "WHEAT",
            "CARROTS", "CARROT",
            "POTATOES", "POTATO",
            "BEETROOTS", "BEETROOT",
            "MELON", "MELON_SLICE",
            "PUMPKIN", "PUMPKIN"
    );
    private static final Set<String> CROPS = Set.of(
            "WHEAT", "CARROTS", "POTATOES", "BEETROOTS", "MELON_STEM",
            "PUMPKIN_STEM", "ATTACHED_MELON_STEM", "ATTACHED_PUMPKIN_STEM",
            "SWEET_BERRY_BUSH", "COCOA", "NETHER_WART", "TORCHFLOWER_CROP",
            "PITCHER_CROP", "CAVE_VINES", "CAVE_VINES_PLANT"
    );

    private final MetuLaikuPlugin plugin;
    private final SeasonManager seasonManager;
    private final TemperatureManager temperatureManager;

    public CropGrowthListener(MetuLaikuPlugin plugin, SeasonManager seasonManager,
                              TemperatureManager temperatureManager) {
        this.plugin = plugin;
        this.seasonManager = seasonManager;
        this.temperatureManager = temperatureManager;
    }

    @EventHandler
    public void onCropGrow(BlockGrowEvent event) {
        Block crop = event.getBlock();
        if (!seasonManager.isManagedWorld(crop.getWorld())
                || !CROPS.contains(crop.getType().name())) {
            return;
        }

        Season season = seasonManager.getSeason();
        if (season == Season.WINTER && !temperatureManager.isWarmCropSpot(crop)) {
            event.setCancelled(true);
            return;
        }

        double chance = plugin.getConfig().getDouble(
                "crop-growth." + season.name().toLowerCase(Locale.ROOT), 1.0);
        if (season == Season.SPRING && hasNearbyBee(crop)) {
            chance += plugin.getConfig().getDouble("seasonal-benefits.spring.bee-growth-bonus", 0.20);
        }
        chance = Math.max(0.0, Math.min(1.0, chance));
        if (ThreadLocalRandom.current().nextDouble() >= chance) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onLivestockSpawn(CreatureSpawnEvent event) {
        if (seasonManager.getSeason() != Season.SUMMER
                || event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.BREEDING
                || !seasonManager.isManagedWorld(event.getLocation().getWorld())
                || !(event.getEntity() instanceof Ageable animal)
                || animal.isAdult()) {
            return;
        }

        double multiplier = Math.max(0.0, Math.min(1.0,
                plugin.getConfig().getDouble("seasonal-benefits.summer.livestock-growth-multiplier", 0.5)));
        animal.setAge((int) Math.ceil(animal.getAge() * multiplier));
    }

    @EventHandler
    public void onAutumnHarvest(BlockDropItemEvent event) {
        if (seasonManager.getSeason() != Season.AUTUMN
                || !seasonManager.isManagedWorld(event.getBlock().getWorld())) {
            return;
        }

        String product = HARVEST_PRODUCTS.get(event.getBlockState().getType().name());
        if (product == null || !isMatureCrop(event)) {
            return;
        }

        double chance = Math.max(0.0, Math.min(1.0,
                plugin.getConfig().getDouble("seasonal-benefits.autumn.harvest-bonus-chance", 0.25)));
        if (ThreadLocalRandom.current().nextDouble() >= chance) {
            return;
        }

        for (Item droppedItem : event.getItems()) {
            ItemStack stack = droppedItem.getItemStack();
            if (stack.getType().name().equals(product)) {
                stack.setAmount(stack.getAmount() + 1);
                droppedItem.setItemStack(stack);
                return;
            }
        }
    }

    private boolean hasNearbyBee(Block crop) {
        if (!plugin.getConfig().getBoolean("seasonal-benefits.spring.bee-pollination", true)) {
            return false;
        }
        int radius = Math.max(1, Math.min(16,
                plugin.getConfig().getInt("seasonal-benefits.spring.bee-pollination-radius", 8)));
        return !crop.getWorld().getNearbyEntities(crop.getLocation(), radius, radius, radius,
                entity -> entity instanceof Bee).isEmpty();
    }

    private boolean isMatureCrop(BlockDropItemEvent event) {
        if (!(event.getBlockState().getBlockData() instanceof org.bukkit.block.data.Ageable crop)) {
            return event.getBlockState().getType().name().equals("MELON")
                    || event.getBlockState().getType().name().equals("PUMPKIN");
        }
        return crop.getAge() >= crop.getMaximumAge();
    }
}