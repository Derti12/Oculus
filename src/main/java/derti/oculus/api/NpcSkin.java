package derti.oculus.api;

import org.jspecify.annotations.Nullable;

/**
 * What a body looks like, see {@link OculusNpcApi#dress}.
 *
 * @param texture value of the {@code textures} property of a player profile (base64), {@code null}: none
 * @param pack    a texture that players have in a resource pack, as in the {@code body} of a mannequin's profile
 *                ({@code namespace:path}), {@code null}: none. Without both it is the usual skin of a mannequin
 * @param slim    arms three pixels wide
 */
public record NpcSkin(@Nullable String texture, @Nullable String pack, boolean slim) {

    public static final NpcSkin DEFAULT = new NpcSkin(null, null, true);
}
