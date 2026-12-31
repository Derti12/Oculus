package derti.oculus.gui;

/**
 * The arrow on a projected window. The client only says where the player looks, so the arrow goes as far as the look
 * has turned since the last time. No game classes.
 */
public final class Pointer {

    private final float left;
    private final float top;
    private final float right;
    private final float bottom;
    /** Pixels of the window for one degree. */
    private final float speed;
    private float x;
    private float y;
    private float yaw;
    private float pitch;
    private boolean known;

    public Pointer(float left, float top, float right, float bottom, float speed) {
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
        this.speed = speed;
        x = (left + right) / 2;
        y = (top + bottom) / 2;
    }

    /** @return whether the arrow is somewhere else now */
    public boolean look(float nowYaw, float nowPitch) {
        float beforeX = x;
        float beforeY = y;
        if (known) {
            float turned = (nowYaw - yaw) % 360;
            turned = turned > 180 ? turned - 360 : turned < -180 ? turned + 360 : turned;
            x = Math.clamp(x + turned * speed, left, right);
            y = Math.clamp(y + (nowPitch - pitch) * speed, top, bottom);
        }
        yaw = nowYaw;
        pitch = nowPitch;
        known = true;
        return x != beforeX || y != beforeY;
    }

    public float x() {
        return x;
    }

    public float y() {
        return y;
    }

    /** From -1, the left edge, to 1. */
    public float across() {
        return (x - left) / (right - left) * 2 - 1;
    }

    /** From -1, the upper edge, to 1. */
    public float down() {
        return (y - top) / (bottom - top) * 2 - 1;
    }
}
