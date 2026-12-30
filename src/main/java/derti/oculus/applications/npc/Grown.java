package derti.oculus.applications.npc;

import derti.oculus.applications.npc.NpcPose.Part;
import derti.oculus.applications.npc.NpcPose.Placed;
import java.util.List;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A mushroom on {@link Shadow}: where on which part, in pixels, and how big compared with a block. No game classes. */
record Grown(Part part, Vector3f at, float yaw, float size) {

    /** The first one is on the head. */
    static final List<Grown> ALL = List.of(new Grown(Part.HEAD, new Vector3f(2.4f, 9.6f, -1), 25, 0.3f),
            new Grown(Part.BODY, new Vector3f(-5.5f, 13.6f, 0), -30, 0.26f), new Grown(Part.BODY, new Vector3f(5, 13.2f, -1), 70, 0.19f));

    /** @param body where its parts are */
    Placed place(Map<Part, Placed> body) {
        Placed on = body.get(part);
        return new Placed(on.turn().transform(new Vector3f(at).mul(NpcPose.SCALE / 16)).add(on.at()), new Quaternionf(on.turn()).rotateY((float) Math.toRadians(yaw)));
    }
}
