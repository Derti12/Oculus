package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.Stance.Temper;
import org.joml.Vector3f;

/**
 * How somebody sits, leans or keeps guard, what he does there out of boredom, and how he gets up. Like {@link NpcPose}
 * without game classes. Hips and feet are given as places and the knees follow from them, so feet that stand on the
 * ground stay there while the rest of him moves.
 */
final class StancePose {

    /** From a wall to the feet of somebody who leans on it, in pixels. */
    static final double WALL = 11;
    /** From the hips of somebody on an edge to where he stands after he has climbed back. */
    static final double CLIMBED = -3;
    private static final double SHANK = 6;
    private static final double HIPS = 12;

    /**
     * @param risen   0 is the stance, 1 is standing
     * @param rising  whether he gets up; otherwise he sits down
     * @param clock   for breathing
     * @param act     what he does out of boredom, below zero: nothing
     * @param done    the part of it that is over
     * @param swapped he leans on the other leg
     * @param yaw     as in {@link NpcPose#of}, like the pitch
     */
    record Moment(double risen, boolean rising, double clock, int act, double done, boolean swapped, Gesture gesture, int age,
                  float yaw, float pitch, Temper temper, Seat seat) {
    }

    // What a frame consists of. Places are in pixels from where he lives: Z forward, Y up.
    private static final int HIP_Z = 0;
    private static final int HIP_Y = 1;
    private static final int ASIDE = 2;
    private static final int BODY = 3;
    /** Added to where he looks. */
    private static final int HEAD = 6;
    /** Forward or back, in, out, bend, across: as the arms of {@link NpcPose}. */
    private static final int RIGHT_ARM = 9;
    private static final int LEFT_ARM = 14;
    /** Z, Y, turned out, spread. */
    private static final int RIGHT_FOOT = 19;
    private static final int LEFT_FOOT = 23;
    /** How much the legs are crossed on the ground. */
    private static final int FOLD = 27;
    private static final int SIZE = 28;

    private static final class Frame {
        private final double[] v = new double[SIZE];

        private Frame copy() {
            Frame frame = new Frame();
            System.arraycopy(v, 0, frame.v, 0, SIZE);
            return frame;
        }

        private Frame set(int at, double... values) {
            System.arraycopy(values, 0, v, at, values.length);
            return this;
        }

        private Frame add(int at, double... values) {
            for (int i = 0; i < values.length; i++) {
                v[at + i] += values[i];
            }
            return this;
        }

        /** Towards these values. */
        private Frame mix(double part, int at, double... values) {
            for (int i = 0; i < values.length; i++) {
                v[at + i] += (values[i] - v[at + i]) * part;
            }
            return this;
        }

        private Frame hips(double z, double y) {
            return set(HIP_Z, z, y);
        }

        private Frame body(double x) {
            return set(BODY, x);
        }

        private Frame arms(double x, double in, double out, double bend, double across) {
            return set(RIGHT_ARM, x, in, out, bend, across).set(LEFT_ARM, x, in, out, bend, across);
        }

        private Frame feet(double z, double y) {
            return set(RIGHT_FOOT, z, y).set(LEFT_FOOT, z, y);
        }

        /** Everything that is a place. */
        private Frame move(double z, double y) {
            return add(HIP_Z, z, y).add(RIGHT_FOOT, z, y).add(LEFT_FOOT, z, y);
        }
    }

    private StancePose() {
    }

    /** How far he is from his place: Z forward and Y up, in pixels. */
    static double[] shift(double risen, Seat seat) {
        double part = NpcPose.smooth(risen);
        return new double[] {seat.sitZ() + (seat.standZ() - seat.sitZ()) * part, seat.sitY() + (seat.standY() - seat.sitY()) * part};
    }

    /** Relative to {@link #shift}. */
    static NpcPose of(Stance stance, Moment now) {
        if (stance == Stance.STAND || now.risen >= 1) {
            return NpcPose.of(now.gesture, now.age, now.clock, now.yaw, now.pitch);
        }
        Frame rest = rest(stance, now).move(now.seat.sitZ(), now.seat.sitY());
        gesture(stance, rest, now);
        Frame frame = now.risen <= 0 ? rest : rise(stance, rest, now);
        double[] shift = shift(now.risen, now.seat);
        return pose(frame.move(-shift[0], -shift[1]), now);
    }

    // ── stances ──────────────────────────────────────────────────

    /** What he does there, relative to where he sits. */
    private static Frame rest(Stance stance, Moment now) {
        double time = now.clock;
        double breath = Math.sin(time * 0.08);
        double done = now.act < 0 ? 0 : Math.clamp(now.done, 0, 1);
        double hold = NpcPose.smooth(Math.min(1, Math.min(done, 1 - done) * 4));
        double[] acts = new double[Stance.ACTS];
        if (now.act >= 0) {
            acts[now.act] = hold;
        }
        Frame frame = new Frame();
        switch (stance) {
            case WALL -> {
                // One sole is on the wall behind him. The first act puts it down and lifts the other one.
                double swap = now.act == 0 ? done : 0;
                double old = 1 - NpcPose.smooth(Math.clamp(swap / 0.42, 0, 1));
                double other = NpcPose.smooth(Math.clamp((swap - 0.58) / 0.42, 0, 1));
                double push = acts[1] * Math.pow(Math.sin(done * Math.PI * 2), 2);
                double back = acts[2];
                frame.hips(-4.2 + 0.5 * push, 11.3).set(BODY, -9 + 0.6 * breath + 12 * push, 0, 1.2 * Math.sin(time * 0.021));
                frame.set(now.swapped ? LEFT_FOOT : RIGHT_FOOT, -10.6 * old, 4.6 * old, 4 * old, 2);
                frame.set(now.swapped ? RIGHT_FOOT : LEFT_FOOT, -10.6 * other, 4.6 * other, 4 * other, 2);
                frame.set(RIGHT_ARM, -38 + breath, 6, 2, 72, 66).set(LEFT_ARM, -22 + breath, 6, 2, 84, 66);
                frame.set(HEAD, 7 - 24 * back - 5 * push, 9 * Math.sin(time * 0.017) * (1 - back), 4 * Math.sin(time * 0.013));
            }
            case EDGE -> {
                double swing = (9 + 13 * acts[2]) * Math.sin(time * (0.1 + 0.02) + (now.act == 2 ? 6 * done : 0));
                double down = acts[0];
                double back = acts[1];
                frame.hips(0, 1).set(BODY, 5 + breath - 25 * back + 13 * down, 0, 1.5 * Math.sin(time * 0.03));
                frame.set(HEAD, 3 + 24 * down - 12 * back, 5 * Math.sin(time * 0.019), 3 * Math.sin(time * 0.023));
                swing(frame, RIGHT_FOOT, swing);
                swing(frame, LEFT_FOOT, -swing * 0.9);
                frame.arms(16 + 24 * back, 0, 9 + 4 * back, 6, 0);
                frame.add(RIGHT_ARM, -2 * breath).add(LEFT_ARM, 2 * breath);
                frame.mix(down, RIGHT_ARM, -28, 4, 4, 34, 18); // the hand is on the knee then
            }
            case GROUND -> {
                double nod = acts[0] * Math.sin(now.done * Math.PI * 6);
                double warm = acts[1];
                double rub = Math.sin(time * 0.8);
                double out = acts[2];
                frame.hips(-6, 1.2).set(BODY, 9 + breath + 7 * warm - 6 * out, 0, 1.5 * Math.sin(time * 0.025));
                frame.set(HEAD, 5 + 7 * Math.max(0, nod) + 10 * warm, 7 * Math.sin(time * 0.016) * (1 - warm), 3);
                frame.set(RIGHT_FOOT, 1.5 + 3.9 * out, out, 5, 1);
                frame.set(LEFT_FOOT, 4.2, 1.2, 26, 0);
                frame.set(RIGHT_ARM, -58 + breath + 24 * out, 0, 3, 14 + 6 * out, 0); // over the knee
                frame.set(LEFT_ARM, 18, 0, 13, 4, 0); // he leans on it
                frame.mix(warm, RIGHT_ARM, -44 + 4 * rub, 12, 0, 62, 26).mix(warm, LEFT_ARM, -44 - 4 * rub, 12, 0, 62, 26);
            }
            case SQUAT -> {
                double draw = acts[0];
                double look = acts[1] * Math.sin(done * Math.PI * 2);
                double hop = acts[2] * Math.abs(Math.sin(done * Math.PI * 4));
                double rock = Math.sin(time * 0.055);
                frame.hips(-4 + 0.6 * rock, 4.4 + 1.6 * hop + 0.2 * breath);
                frame.set(BODY, 25 + 1.5 * rock + 13 * draw - 4 * hop, 10 * look, 0);
                frame.set(HEAD, 2 + 18 * draw, 48 * look, 3 * Math.sin(time * 0.02));
                frame.feet(0, 0).set(RIGHT_FOOT + 2, 24, 5).set(LEFT_FOOT + 2, 24, 5);
                frame.set(RIGHT_ARM, -48 + breath, 0, 10, 16, 14).set(LEFT_ARM, -46 - breath, 0, 10, 18, 14);
                frame.mix(draw, RIGHT_ARM, -46 + 7 * Math.sin(time * 0.23), 8 * Math.cos(time * 0.19), 2 + 9 * Math.cos(time * 0.17), 2, 0);
            }
            case GUARD -> {
                double rock = acts[0] * Math.sin(done * Math.PI * 4);
                double look = acts[1] * Math.sin(done * Math.PI * 2);
                double tall = acts[2];
                frame.hips(0.9 * rock, 11.9 + 0.35 * Math.abs(rock)).set(BODY, -4 + 0.6 * breath + 1.5 * rock - 4 * tall, 11 * look, 0);
                frame.set(HEAD, -1 - 7 * tall, 50 * look, 0);
                frame.feet(0, 0.35 * Math.abs(rock)).set(RIGHT_FOOT + 2, 9, 8).set(LEFT_FOOT + 2, 9, 8);
                behind(frame, tall, breath);
            }
            case CROSSED -> {
                double tap = acts[0] * Math.max(0, Math.sin(done * Math.PI * 14));
                double tilt = acts[1];
                double glance = acts[2] * Math.sin(done * Math.PI * 2);
                double weight = Math.tanh(3 * Math.sin(time * 0.012)); // on the right leg, on the left one
                frame.hips(0, 11.95).set(ASIDE, -0.7 * weight).set(BODY, -3 + 0.6 * breath, 6 * glance, 2.5 * weight);
                frame.set(HEAD, -2 * tilt, 38 * glance, 3 + 11 * tilt);
                frame.set(RIGHT_FOOT, 1 - weight + 0.6 * tap, 1.1 * tap, 8, 4).set(LEFT_FOOT, 1 + weight, 0, 8, 4);
                frame.set(RIGHT_ARM, -40 + breath, 6, 2, 70, 66).set(LEFT_ARM, -24 + breath, 6, 2, 82, 66);
            }
            default -> { // MEDITATE
                double deep = Math.sin(time * 0.045);
                double palms = acts[1];
                double roll = acts[2] * Math.PI * 2 * done;
                frame.hips(-3, 1.4 + 0.12 * deep).set(BODY, 1 + 1.6 * deep - 2 * palms, 0, 0).set(FOLD, 1);
                frame.set(HEAD, 9 - 6 * palms + 8 * acts[2] * Math.cos(roll), 26 * acts[0] * Math.sin(done * Math.PI * 2), 11 * acts[2] * Math.sin(roll));
                frame.feet(1, 0);
                frame.arms(-22 - deep, 0, 17, 34 + 1.5 * deep, -8); // on the knees
                frame.mix(palms, RIGHT_ARM, -34, 4, 6, 92, 43).mix(palms, LEFT_ARM, -34, 4, 6, 92, 43);
            }
        }
        if (now.temper == Temper.NERVOUS) {
            frame.add(HEAD, 0, 9 * Math.tanh(3 * Math.sin(time * 0.06)) * (stance == Stance.MEDITATE ? 0.3 : 1));
            if (stance == Stance.WALL || stance == Stance.GROUND || stance == Stance.GUARD) {
                int foot = stance == Stance.WALL && !now.swapped ? LEFT_FOOT : RIGHT_FOOT;
                frame.add(foot, 0, 0.7 * Math.max(0, Math.sin(time * 0.6)) * (now.act < 0 ? 1 : 0));
            }
        }
        return frame;
    }

    /** A leg that hangs from an edge. */
    private static void swing(Frame frame, int foot, double angle) {
        double turn = Math.toRadians(4 + angle);
        frame.set(foot, SHANK * 0.995 + SHANK * Math.max(-0.02, Math.sin(turn)), 1.4 - SHANK * Math.cos(turn), 3, 1);
    }

    /** One hand holds the other behind the back. */
    private static void behind(Frame frame, double tall, double breath) {
        frame.arms(24 + 4 * tall, 0, 6 + 3 * tall + breath, 0, 0);
        toward(frame, RIGHT_ARM, new Vector3f(0.6f, 1.6f, -4.2f));
        toward(frame, LEFT_ARM, new Vector3f(-0.4f, 2.6f, -3.6f));
    }

    /** Bends the elbow so that the forearm points there. @param hand in pixels from the hips, as the body is turned */
    private static void toward(Frame frame, int arm, Vector3f hand) {
        float side = arm == LEFT_ARM ? 1 : -1;
        org.joml.Quaternionf upper = new org.joml.Quaternionf().rotationZYX((float) Math.toRadians(side * frame.v[arm + 2]),
                (float) Math.toRadians(-side * frame.v[arm + 1]), (float) Math.toRadians(frame.v[arm]));
        Vector3f elbow = upper.transform(new Vector3f(0, -NpcPose.ELBOW, 0)).add(side * 5, 10, 0);
        Vector3f way = upper.invert().transform(new Vector3f(hand).sub(elbow)).normalize();
        frame.v[arm + 3] = Math.toDegrees(Math.acos(Math.clamp(-way.y, -1, 1)));
        frame.v[arm + 4] = -side * Math.toDegrees(Math.atan2(way.x, way.z));
    }

    // ── gestures ─────────────────────────────────────────────────

    /** Whether he does it without getting up. */
    static boolean seated(Gesture gesture) {
        return switch (gesture) {
            case STAND, NOD, GOODBYE, START, SLEEP, LOOK_AROUND, FLINCH, SCOLD, HUFF, GLARE -> true;
            default -> false;
        };
    }

    private static void gesture(Stance stance, Frame frame, Moment now) {
        double done = now.gesture.ticks == 0 ? 1 : Math.clamp(now.age / (double) now.gesture.ticks, 0, 1);
        double hold = NpcPose.smooth(Math.min(1, Math.min(done, 1 - done) * 4));
        switch (now.gesture) {
            case NOD -> frame.add(HEAD, 20 * Math.pow(Math.sin(done * Math.PI * 2), 2));
            case GOODBYE -> frame.mix(hold, LEFT_ARM, -168, 0, -20 + 18 * Math.sin(now.age * 0.55), 7, 0);
            case START -> {
                double fright = Math.min(1, now.age / 3.0) * (1 - NpcPose.smooth(Math.clamp((now.age - 12) / 16.0, 0, 1)));
                double much = stance == Stance.GUARD ? 0.2 : stance == Stance.WALL ? 0 : stance == Stance.MEDITATE ? 0.5 : 1;
                frame.add(BODY, -13 * fright * much).add(HEAD, -9 * fright * Math.max(0.35, much));
                if (stance != Stance.GUARD) { // he does not even move his hands
                    frame.mix(fright * 0.8, RIGHT_ARM, -34, 16, 2, 104, 30).mix(fright * 0.8, LEFT_ARM, -28, 16, 2, 98, 30);
                }
            }
            case FLINCH, SCOLD, HUFF, GLARE -> { // the same for everybody who does not want to get up for that
                double ends = now.gesture.ticks;
                double holds = NpcPose.smooth(Math.clamp(Math.min(now.age / 5.0, (ends - 16 - now.age) / 9.0), 0, 1));
                double rubs = Math.sin(now.age * 0.8) * holds;
                if (stance != Stance.GUARD) {
                    frame.mix(holds, RIGHT_ARM, -54 - 6 * rubs, 42, 0, 68 + 8 * rubs, 30);
                }
                frame.add(BODY, 2 * holds, -7 * holds).add(HEAD, 4 * holds, 7 * holds);
                double shakes = NpcPose.smooth(Math.clamp(Math.min(now.age - 22, ends - 6 - now.age) / 6.0, 0, 1));
                frame.add(HEAD, 0, 12 * Math.sin((now.age - 22) * 0.55) * shakes);
            }
            case LOOK_AROUND -> {
                double turn = hold * Math.sin(done * Math.PI * 2);
                frame.add(BODY, 0, 10 * turn).add(HEAD, 0, 52 * turn);
            }
            case SLEEP -> {
                double deep = NpcPose.smooth(Math.clamp(now.age / 40.0, 0, 1));
                double nap = now.age % 170 / 170.0;
                frame.add(BODY, (stance == Stance.WALL || stance == Stance.GUARD ? 1 : 7) * deep);
                frame.add(HEAD, (22 + 18 * nap * nap) * deep, 0, 6 * deep);
            }
            default -> { }
        }
    }

    // ── getting up ───────────────────────────────────────────────

    /** Goes smoothly through what he does on the way from the stance to his feet. */
    private static Frame rise(Stance stance, Frame rest, Moment now) {
        Seat seat = now.seat;
        double z = seat.sitZ();
        double y = seat.sitY();
        double tz = seat.standZ();
        double ty = seat.standY();
        Frame up = new Frame().hips(tz, ty + HIPS).feet(tz, ty).arms(2, 0, 4, 7, 0);
        switch (stance) {
            case WALL -> {
                Frame push = up.copy().hips(z - 2.2, y + 11.6).body(7).set(HEAD, -3).arms(-14, 2, 8, 40, 30);
                push.set(RIGHT_FOOT, z - 1, y + 0.8).set(LEFT_FOOT, z, y);
                return path(now.risen, new double[] {0, 0.55, 1}, rest, push, up);
            }
            case EDGE -> {
                if (!seat.climbs()) { // he puts his hands beside him and slides down
                    Frame lean = up.copy().hips(z + 1.5, y + 1.4).body(26).set(HEAD, -4).feet(tz, ty).arms(26, 0, 8, 34, 0);
                    Frame down = up.copy().hips(tz - 2, ty + 9.6).body(21).set(HEAD, -4).arms(20, 0, 12, 24, 0);
                    return path(now.risen, new double[] {0, 0.36, 0.7, 1}, rest, lean, down, up);
                }
                Frame lift = up.copy().hips(z - 2, y + 1.2).body(-14).feet(z + 6.5, y + 3.2).arms(38, 0, 12, 10, 0);
                Frame draw = up.copy().hips(z - 7, y + 1.8).body(16).feet(z - 1.6, y + 0.4).arms(24, 0, 14, 10, 0);
                Frame low = squatting(up, (z - 3 + tz) / 2, y / 2 + ty / 2);
                return path(now.risen, new double[] {0, 0.2, 0.42, 0.7, 1}, rest, lift, draw, low, up);
            }
            case SQUAT -> {
                Frame half = up.copy().hips((z + tz) / 2 - 3, y / 2 + ty / 2 + 8).body(31).set(HEAD, -6).feet((z + tz) / 2, y / 2 + ty / 2)
                        .arms(-34, 0, 7, 14, 4).set(RIGHT_FOOT + 2, 14, 3).set(LEFT_FOOT + 2, 14, 3);
                return path(now.risen, new double[] {0, 0.48, 1}, rest, half, up);
            }
            case GROUND, MEDITATE -> {
                Frame lean = up.copy().hips(z - 5, y + 2.4).body(27).set(HEAD, -4).set(LEFT_ARM, 24, 0, 20, 8, 0).set(RIGHT_ARM, -46, 0, 5, 26, 4);
                lean.set(RIGHT_FOOT, z + 1, y).set(LEFT_FOOT, z - 0.5, y + 0.3, 14, 0);
                Frame low = squatting(up, (z + tz) / 2, y / 2 + ty / 2);
                // He dusts himself off, but only when he gets up.
                double dust = now.rising ? Math.sin(now.risen * 62) : 0;
                double much = now.rising ? 1 : 0.4;
                Frame brush = up.copy().hips(tz - 0.7 * much, ty + 11.7).body(17 * much).set(HEAD, 9 * much)
                        .arms(-12 * much, 0, 3, 12, 0).add(RIGHT_ARM, 13 * dust).add(LEFT_ARM, -13 * dust);
                return path(now.risen, new double[] {0, 0.3, 0.52, 0.8, 1}, rest, lean, low, brush, up);
            }
            default -> {
                return path(now.risen, new double[] {0, 1}, rest, up);
            }
        }
    }

    /** Half way up, the hands on the knees. */
    private static Frame squatting(Frame up, double z, double y) {
        return up.copy().hips(z - 3.4, y + 6.6).body(33).set(HEAD, -8).feet(z, y).arms(-40, 0, 6, 16, 4);
    }

    /** A curve through all frames that does not stop at any of them, only at the ends. */
    private static Frame path(double part, double[] times, Frame... frames) {
        int next = 1;
        while (next < times.length - 1 && part > times[next]) {
            next++;
        }
        int last = next - 1;
        double length = times[next] - times[last];
        double t = (part - times[last]) / length;
        double t2 = t * t;
        double t3 = t2 * t;
        Frame frame = new Frame();
        for (int i = 0; i < SIZE; i++) {
            double from = frames[last].v[i];
            double to = frames[next].v[i];
            frame.v[i] = from * (2 * t3 - 3 * t2 + 1) + to * (3 * t2 - 2 * t3)
                    + slope(times, frames, last, i) * length * (t3 - 2 * t2 + t) + slope(times, frames, next, i) * length * (t3 - t2);
        }
        return frame;
    }

    /** Zero where the way turns back, so that nothing goes farther than it has to: a foot not into the ground. */
    private static double slope(double[] times, Frame[] frames, int at, int value) {
        if (at == 0 || at == times.length - 1) {
            return 0;
        }
        double before = (frames[at].v[value] - frames[at - 1].v[value]) / (times[at] - times[at - 1]);
        double after = (frames[at + 1].v[value] - frames[at].v[value]) / (times[at + 1] - times[at]);
        return before * after <= 0 ? 0 : 2 * before * after / (before + after);
    }

    // ── joints ───────────────────────────────────────────────────

    private static NpcPose pose(Frame frame, Moment now) {
        double[] v = frame.v;
        NpcPose pose = new NpcPose();
        // While the legs unfold there must be room for them.
        pose.hips(v[ASIDE], v[HIP_Y] - HIPS + 9 * v[FOLD] * (1 - v[FOLD]), v[HIP_Z]);
        set(pose, Part.BODY, v[BODY], v[BODY + 1], v[BODY + 2]);
        // He looks where he looks, however the body is bent.
        double pitch = Math.clamp(now.pitch - v[BODY] * 0.85 + v[HEAD], -55, 60);
        double turn = Math.clamp(-now.yaw + v[HEAD + 1], -80, 80);
        set(pose, Part.HEAD, pitch, turn, v[HEAD + 2]);
        set(pose, Part.RIGHT_ARM, v[RIGHT_ARM], v[RIGHT_ARM + 1], -v[RIGHT_ARM + 2]);
        set(pose, Part.RIGHT_FOREARM, -v[RIGHT_ARM + 3], v[RIGHT_ARM + 4], 0);
        set(pose, Part.LEFT_ARM, v[LEFT_ARM], -v[LEFT_ARM + 1], v[LEFT_ARM + 2]);
        set(pose, Part.LEFT_FOREARM, -v[LEFT_ARM + 3], -v[LEFT_ARM + 4], 0);
        leg(pose, Part.RIGHT_LEG, Part.RIGHT_SHIN, frame, RIGHT_FOOT, -1);
        leg(pose, Part.LEFT_LEG, Part.LEFT_SHIN, frame, LEFT_FOOT, 1);
        return pose;
    }

    private static void set(NpcPose pose, Part part, double x, double y, double z) {
        float[] joint = pose.of(part);
        joint[0] = (float) x;
        joint[1] = (float) y;
        joint[2] = (float) z;
    }

    /** The knee is always in front. A leg that is too short for the place points there. */
    private static void leg(NpcPose pose, Part thigh, Part shin, Frame frame, int foot, int side) {
        double[] v = frame.v;
        double ahead = v[foot] - v[HIP_Z];
        double down = 0;
        double knee = 0;
        double to = 0;
        double lift = 0;
        for (int i = 0; i < 6; i++) { // a sole that is not level needs more room above the ground
            down = (v[HIP_Y] - v[foot + 1] - lift) / Math.cos(Math.toRadians(v[foot + 3] * (1 - v[FOLD])));
            double far = Math.min(Math.hypot(ahead, down), 2 * SHANK * 0.9999);
            knee = Math.acos(far / (2 * SHANK));
            to = Math.atan2(ahead, down);
            lift = Math.max(0, 2 * Math.abs(Math.sin(to - knee)) - 0.35); // or a straight leg would bend by itself
        }
        double fold = v[FOLD];
        set(pose, thigh, mix(-Math.toDegrees(to + knee), -83, fold), mix(side * v[foot + 2], side * 52, fold), mix(side * v[foot + 3], 0, fold));
        set(pose, shin, mix(Math.toDegrees(2 * knee), 0, fold), 0, mix(0, -side * 112, fold));
    }

    private static double mix(double from, double to, double part) {
        return from + (to - from) * part;
    }
}
