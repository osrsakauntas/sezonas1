package lt.kodari.metulaikai;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.Arrays;
import java.util.List;

public final class SeasonCommand implements CommandExecutor, TabCompleter {
    private static final String PREFIX = "&5✦ &dMetų laikai &8» &7";
    private static final String SEPARATOR = "&8&m________________________";
    private final SeasonManager seasonManager;

    public SeasonCommand(SeasonManager seasonManager) {
        this.seasonManager = seasonManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
            send(sender,
                    "&5✦ &fMetų laikai",
                    SEPARATOR,
                    "&8SEZONO INFORMACIJA",
                    "",
                    "&7Metų laikai keičia aplinką ir išgyvenimo sąlygas.",
                    "",
                    "&dDabartinis sezonas",
                    "&7Sezonas: &f" + seasonManager.getSeason().getDisplayName(),
                    "&7Iki kito sezono liko: &f" + seasonManager.getRemainingDays(),
                    "",
                    "&dKomandos",
                    "&7Informacija: &f/sezonai info",
                    "&7Kitas sezonas: &f/metu kita",
                    "&7Nustatyti sezoną: &f/metu nustatyti <sezonas>",
                    "",
                    "&d▶ &fDaugiau apie sezonus: /sezonai info",
                    SEPARATOR);
            return true;
        }

        if (args[0].equalsIgnoreCase("info") && args.length == 1) {
            send(sender,
                    "&5✦ &fMetų laikai",
                    SEPARATOR,
                    "&8SEZONŲ INFORMACIJA",
                    "",
                    "&7Sezonas keičiasi pramiegojus &f" + seasonManager.getSeasonDurationDays()
                            + " &7Minecraft naktų.",
                    "",
                    "&d&lPAVASARIS",
                    "&7Šyla, tirpsta sniegas ir ledas.",
                    "&7Bitės padeda augti pasėliams.",
                    "",
                    "&d&lVASARA",
                    "&7Šilčiausias sezonas, pasėliai auga sparčiai.",
                    "&7Veisiami jaunikliai bręsta greičiau.",
                    "",
                    "&d&lRUDUO",
                    "&7Vėsta, pasėliai auga lėčiau.",
                    "&7Nuimant subrendusį derlių galima gauti daugiau.",
                    "",
                    "&d&lŽIEMA",
                    "&7Sninga, kaupiasi sniegas, vanduo užšąla nuo krantų.",
                    "&7Lauko pasėliai neauga.",
                    "",
                    "&dIšgyvenimas",
                    "&7Žiemą pasėliams reikia pastogės, šviesos ir šilumos.",
                    "&7Vanduo šaldo, o žiemą ypač pavojingas.",
                    "&7Sušilti padeda apranga ir šilumos šaltiniai.",
                    "",
                    "&d▶ &fDabartinis sezonas: /sezonai status",
                    SEPARATOR);
            return true;
        }

        if (!sender.hasPermission("metulaikai.admin")) {
            send(sender, PREFIX + "Neturite teisės keisti metų laikų.");
            return true;
        }

        if (args[0].equalsIgnoreCase("kita") && args.length == 1) {
            seasonManager.advanceSeason();
            send(sender, PREFIX + "Dabartinis sezonas: &f"
                    + seasonManager.getSeason().getDisplayName() + "&7.");
            return true;
        }

        if (args[0].equalsIgnoreCase("nustatyti") && args.length == 2) {
            Season.parse(args[1]).ifPresentOrElse(season -> {
                seasonManager.setSeason(season);
                send(sender, PREFIX + "Nustatytas sezonas: &f"
                        + season.getDisplayName() + "&7.");
            }, () -> send(sender, PREFIX
                    + "Nežinomas sezonas. Galimi: &fpavasaris&8, &fvasara&8, &fruduo&8, &fžiema&7."));
            return true;
        }

        send(sender, PREFIX
                + "Naudojimas: &f/" + label + " [status|info|kita|nustatyti <sezonas>]");
        return true;
    }

    private void send(CommandSender sender, String... lines) {
        for (String line : lines) {
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&', line));
        }
    }

    public List<String> getCompletions(String[] args) {
        if (args.length == 1) {
            return Arrays.asList("status", "info", "kita", "nustatyti");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("nustatyti")) {
            return Arrays.asList("pavasaris", "vasara", "ruduo", "ziema");
        }
        return List.of();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return getCompletions(args);
    }
}