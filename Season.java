package lt.kodari.metulaikai;

import java.util.Locale;
import java.util.Optional;

public enum Season {
    SPRING("Pavasaris", "pavasaris", 'f'),
    SUMMER("Vasara", "vasara", 'f'),
    AUTUMN("Ruduo", "ruduo", 'f'),
    WINTER("Žiema", "ziema", 'f');

    private final String displayName;
    private final String commandName;
    private final char colorCode;

    Season(String displayName, String commandName, char colorCode) {
        this.displayName = displayName;
        this.commandName = commandName;
        this.colorCode = colorCode;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getColoredDisplayName() {
        return "\u00A7" + colorCode + displayName;
    }

    public String getCommandName() {
        return commandName;
    }

    public Season next() {
        Season[] seasons = values();
        return seasons[(ordinal() + 1) % seasons.length];
    }

    public static Optional<Season> parse(String input) {
        String value = input.toLowerCase(Locale.ROOT);
        for (Season season : values()) {
            if (season.name().toLowerCase(Locale.ROOT).equals(value)
                    || season.commandName.equals(value)
                    || season.displayName.toLowerCase(Locale.ROOT).equals(value)) {
                return Optional.of(season);
            }
        }
        return Optional.empty();
    }
}