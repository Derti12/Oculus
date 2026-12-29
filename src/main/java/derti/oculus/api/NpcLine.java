package derti.oculus.api;

import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Something that is said. The text is plain, without MiniMessage and color codes; placeholders must
 * be filled in already. It may contain tags, see {@link OculusNpcApi#tags()}. Long texts are divided into pieces.
 *
 * @param text    a text of nothing but tags is a silent gesture
 * @param shot    id from {@link OculusNpcApi#shots()}, {@code null}: the camera stays where it is
 * @param gesture id from {@link OculusNpcApi#gestures()}, {@code null}: he just talks
 * @param speaker name before the text, {@code null}: the name of the NPC. For words of the player it is their name,
 *                with the shot {@code player} and the gesture {@code stand}
 */
public record NpcLine(String text, @Nullable String shot, @Nullable String gesture, @Nullable String speaker) {

    public NpcLine {
        Objects.requireNonNull(text, "text");
    }

    public static NpcLine of(String text) {
        return new NpcLine(text, null, null, null);
    }

    public NpcLine withShot(@Nullable String id) {
        return new NpcLine(text, id, gesture, speaker);
    }

    public NpcLine withGesture(@Nullable String id) {
        return new NpcLine(text, shot, id, speaker);
    }

    public NpcLine withSpeaker(@Nullable String name) {
        return new NpcLine(text, shot, gesture, name);
    }
}
