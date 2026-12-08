package lt.kodari.metulaikai;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.Locale;

public final class SeasonPlaceholderExpansion extends PlaceholderExpansion {
    private final MetuLaikuPlugin plugin;
    private final SeasonManager seasonManager;
    private final TemperatureManager temperatureManager;

    public SeasonPlaceholderExpansion(MetuLaikuPlugin plugin, SeasonManager seasonManager,
                                      TemperatureManager temperatureManager) {
        this.plugin = plugin;
        this.seasonManager = seasonManager;
        this.temperatureManager = temperatureManager;
    }

    @Override
    public String getIdentifier() {
        return "metulaikai";
    }

    @Override
    public String getAuthor() {
        return "Kodari";
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer offlinePlayer, String params) {
        return switch (params.toLowerCase(Locale.ROOT)) {
            case "sezonas", "dabartinis_sezonas", "season", "current_season" ->
                    seasonManager.getSeason().getColoredDisplayName();
            case "kitas_sezonas", "next_season" ->
                    seasonManager.getSeason().next().getColoredDisplayName();
            case "liko_dienu", "remaining_days" ->
                    Long.toString(seasonManager.getRemainingDays());
            case "liko_laiko", "remaining_time" ->
                    "Liko pramiegoti naktų: " + seasonManager.getRemainingDays();
            case "pabaigos_laikas", "end_time" -> "Priklauso nuo žaidėjų miego";
            case "pabaigos_unix", "end_timestamp" -> "0";
            case "sezono_trukme_dienomis", "season_duration_days" ->
                    Long.toString(seasonManager.getSeasonDurationDays());
            case "temperatura", "temperature" -> formatPlayerTemperature(offlinePlayer, false);
            case "aplinkos_temperatura", "ambient_temperature" ->
                    formatPlayerTemperature(offlinePlayer, true);
            case "temperaturos_busena", "temperature_status" -> getTemperatureStatus(offlinePlayer);
            default -> null;
        };
    }

    private String formatPlayerTemperature(OfflinePlayer offlinePlayer, boolean ambient) {
        Player player = offlinePlayer == null ? null : offlinePlayer.getPlayer();
        if (player == null) {
            return "";
        }
        double temperature = ambient
                ? temperatureManager.getAmbientTemperature(player)
                : temperatureManager.getBodyTemperature(player);
        return String.format(Locale.ROOT, "%.1f", temperature);
    }

    private String getTemperatureStatus(OfflinePlayer offlinePlayer) {
        Player player = offlinePlayer == null ? null : offlinePlayer.getPlayer();
        if (player == null) {
            return "";
        }
        double body = temperatureManager.getBodyTemperature(player);
        if (body <= 0.0) {
            return "ŠALTA";
        }
        if (body < 10.0) {
            return "VĖSU";
        }
        if (body >= 38.0) {
            return "KARŠTA";
        }
        return "GERA";
    }
}