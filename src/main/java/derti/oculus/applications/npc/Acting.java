package derti.oculus.applications.npc;

import static derti.oculus.applications.npc.NpcPose.Gesture.*;
import static derti.oculus.applications.npc.TalkCamera.Shot.CLOSE;
import static derti.oculus.applications.npc.TalkCamera.Shot.FACE;
import static derti.oculus.applications.npc.TalkCamera.Shot.NPC;
import static derti.oculus.applications.npc.TalkCamera.Shot.SHOULDER;
import static derti.oculus.applications.npc.TalkCamera.Shot.WIDE;

import derti.oculus.applications.npc.NpcPose.Gesture;
import derti.oculus.applications.npc.TalkCamera.Shot;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How every line is played: from where it is seen and what his hands do. The
 * words are in the config; whoever adds lines there gets the last way of playing of the same id.
 */
record Acting(Shot shot, Gesture gesture) {

    private static final Map<String, List<Acting>> LINES = new HashMap<>();
    private static final Acting USUAL = new Acting(WIDE, TALK);
    private static final Acting DOUBT = new Acting(CLOSE, NERVOUS);

    static {
        play("greeting", of(WIDE, OPEN), of(NPC, PEER), of(NPC, CHEST), of(SHOULDER, TALK));
        play("greeting-undecided", of(WIDE, OPEN), of(NPC, CHEST));
        play("greeting-known", of(WIDE, PEER), of(NPC, TALK));
        play("greeting-back", of(WIDE, SHRUG), of(WIDE, OPEN));
        play("greeting-again", of(WIDE, OPEN), of(WIDE, PEER), of(WIDE, OPEN), of(WIDE, TALK));
        play("greeting-long", of(WIDE, OPEN), of(CLOSE, PEER));
        play("greeting-patient", of(WIDE, TALK), of(NPC, POINT));
        play("greeting-infected", of(WIDE, POINT), of(CLOSE, PEER));
        play("wake", of(WIDE, START));
        play("who", of(NPC, CHEST), of(CLOSE, HUSH), of(WIDE, SHRUG));
        play("harm", of(NPC, LAUGH), of(SHOULDER, TALK), of(NPC, CHEST));
        play("harm-2", of(WIDE, CROSSED), of(CLOSE, NERVOUS));
        play("harm-3", of(CLOSE, HUSH), of(NPC, TURN), of(CLOSE, NERVOUS));
        play("harm-4", of(SHOULDER, CROSSED), of(CLOSE, CONFIDE), of(NPC, TURN), of(CLOSE, NERVOUS));
        play("harm-5", of(NPC, TURN), of(WIDE, CROSSED), of(CLOSE, CONFIDE));
        play("install", of(WIDE, WORK), of(NPC, WORK));
        play("installed", of(FACE, TALK));
        play("already", of(NPC, LAUGH));
        play("overgrown", of(CLOSE, PEER), of(NPC, NERVOUS), of(WIDE, SHRUG));
        play("cure-offer", of(WIDE, TALK), of(NPC, SHRUG), of(SHOULDER, CHEST));
        play("cure-work", of(WIDE, WORK), of(NPC, WORK));
        play("cured", of(FACE, TALK));
        play("healthy", of(NPC, THINK));
        play("poor", of(NPC, SHRUG));
        play("fined", of(NPC, CROSSED));
        play("no-bank", of(NPC, SHRUG));
        play("deal-item", of(NPC, PEER));
        play("deal-money", of(NPC, REFUSE));
        play("deal-full", of(NPC, SHRUG));
        play("deal-empty", of(NPC, SHRUG));
        play("upgrade-offer", of(NPC, POINT), of(FACE, TALK));
        play("upgrade-work", of(WIDE, WORK), of(NPC, WORK));
        play("upgraded", of(FACE, TALK));
        play("designed", of(FACE, TALK));
        play("purge-work", of(WIDE, WORK), of(NPC, WORK));
        play("purged", of(FACE, TALK));
        play("diagnose", of(NPC, PEER));
        play("diagnose-look", of(CLOSE, PEER));
        play("diagnose-clean", of(NPC, SHRUG), of(WIDE, TALK));
        play("diagnose-implant", of(NPC, NOD), of(WIDE, OPEN));
        play("diagnose-virus", of(CLOSE, PEER), of(WIDE, POINT));
        play("found-fight", of(CLOSE, PEER), of(NPC, CHEST), of(WIDE, POINT));
        play("found-early", of(CLOSE, PEER), of(NPC, CHEST));
        play("diagnose-late", of(CLOSE, NERVOUS), of(NPC, REFUSE));
        play("diagnose-late-scorn", of(CLOSE, PEER), of(NPC, CROSSED));
        play("diagnose-calm", of(NPC, THINK), of(WIDE, TALK));
        play("offer-both", of(WIDE, OPEN), of(NPC, POINT), of(FACE, TALK));
        play("offer-cut", of(NPC, TALK), of(FACE, TALK));
        play("left-alone", of(WIDE, SHRUG));
        play("greeting-glitch", of(WIDE, POINT), of(CLOSE, PEER));
        play("about-gerbi", of(NPC, CROSSED), of(WIDE, TALK), of(CLOSE, REFUSE));
        play("about-merchant", of(NPC, CROSSED), of(CLOSE, TALK), of(NPC, REFUSE));
        play("about-amelie", of(NPC, CROSSED), of(WIDE, SCRATCH), of(CLOSE, HUSH));
        play("about-amelie-after", of(NPC, SCRATCH), of(CLOSE, CHEST), of(WIDE, SHRUG));
        play("about-amelie-scorn", of(NPC, CROSSED), of(CLOSE, REFUSE));
        play("amelie-news", of(CLOSE, THINK), of(NPC, HANDS), of(CLOSE, CONFIDE));
        play("tincture-offer", of(CLOSE, CONFIDE), of(NPC, POINT), of(WIDE, SHRUG));
        play("tincture-offer-scorn", of(NPC, TURN), of(WIDE, SHRUG));
        play("tincture-sold", of(NPC, POINT), of(FACE, TALK));
        play("greeting-scorn", of(WIDE, CROSSED), of(CLOSE, PEER), of(NPC, REFUSE));
        play("who-scorn", of(NPC, REFUSE), of(WIDE, TURN));
        play("harm-scorn", of(NPC, LAUGH), of(CLOSE, CROSSED));
        play("declined-scorn", of(WIDE, SHRUG));
        play("bye-scorn", of(WIDE, TURN));
        play("upgrade-poor", of(NPC, REFUSE));
        play("greeting-removed", of(CLOSE, PEER));
        play("removal-offer", of(NPC, STAND), of(CLOSE, PEER));
        play("removal-finds", of(NPC, OPEN), of(WIDE, STAND));
        play("removal-work", of(WIDE, WORK), of(NPC, WORK));
        play("removed", of(CLOSE, STAND), of(NPC, CROSSED));
        play("removal-none", of(NPC, CROSSED));
        play("removal-poor", of(NPC, REFUSE));
        play("removal-closed", of(NPC, SHRUG));
        play("removal-declined", of(NPC, SHRUG));
        play("declined", of(WIDE, SHRUG));
        play("bye", of(WIDE, WAVE));
    }

    private static void play(String id, Acting... lines) {
        LINES.put(id, List.of(lines));
    }

    private static Acting of(Shot shot, Gesture gesture) {
        return new Acting(shot, gesture);
    }

    /** @param moves without it the camera only knows the shot of both and the player's face */
    static Acting of(String id, int line, boolean moves) {
        List<Acting> known = LINES.getOrDefault(id, List.of(id.startsWith("harm") ? DOUBT : USUAL));
        Acting acting = known.get(Math.min(line, known.size() - 1));
        return moves || acting.shot == FACE ? acting : new Acting(WIDE, acting.gesture);
    }
}
