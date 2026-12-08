package lt.kodari.metulaikai;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.Bukkit;

public final class MetuLaikuPlugin extends JavaPlugin {
    private SeasonManager seasonManager;
    private TemperatureManager temperatureManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        seasonManager = new SeasonManager(this);
        temperatureManager = new TemperatureManager(this, seasonManager);
        getServer().getPluginManager().registerEvents(
                new CropGrowthListener(this, seasonManager, temperatureManager), this);

        PluginCommand command = getCommand("metu");
        if (command == null) {
            throw new IllegalStateException("Komanda /metu nenurodyta plugin.yml faile.");
        }
        SeasonCommand seasonCommand = new SeasonCommand(seasonManager);
        command.setExecutor(seasonCommand);
        command.setTabCompleter(seasonCommand);
        seasonManager.start();
        temperatureManager.start();
        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new SeasonPlaceholderExpansion(this, seasonManager, temperatureManager).register();
        }
        getLogger().info("Lietuvisku metu laiku sistema ijungta.");
    }

    @Override
    public void onDisable() {
        if (temperatureManager != null) {
            temperatureManager.stop();
        }
        if (seasonManager != null) {
            seasonManager.saveState();
        }
    }
}