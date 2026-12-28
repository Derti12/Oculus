package derti.oculus.config;

/** Unread notes ({@code notes.unread}). */
public record UnreadSettings(boolean announce, String marker, ButtonSpec readAll) {

    static UnreadSettings parse(ConfigReader reader) {
        String base = "notes.unread";
        return new UnreadSettings(
                reader.config().getBoolean(base + ".announce", true),
                reader.string(base + ".marker", ""),
                reader.button(base + ".read-all", 8, FrameSettings.ROWS * ConfigReader.COLUMNS));
    }
}
