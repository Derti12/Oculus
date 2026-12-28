package derti.oculus.hud;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.event.player.PlayerResourcePackStatusEvent.Status;
import org.junit.jupiter.api.Test;

class ResourcePackTrackerTest {

    private static final UUID OCULUS = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID OTHER = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Test
    void anyLoadedPackCountsWithoutIdFilter() {
        assertTrue(ResourcePackTracker.loaded(Map.of(OTHER, Status.SUCCESSFULLY_LOADED), Set.of()));
    }

    @Test
    void onlyListedPackCountsWithIdFilter() {
        assertFalse(ResourcePackTracker.loaded(Map.of(OTHER, Status.SUCCESSFULLY_LOADED), Set.of(OCULUS)));
        assertTrue(ResourcePackTracker.loaded(
                Map.of(OTHER, Status.DECLINED, OCULUS, Status.SUCCESSFULLY_LOADED), Set.of(OCULUS)));
    }

    @Test
    void intermediateAndFailedStatusesDoNotCount() {
        for (Status status : new Status[] {Status.ACCEPTED, Status.DOWNLOADED, Status.DECLINED,
                Status.FAILED_DOWNLOAD, Status.INVALID_URL, Status.FAILED_RELOAD}) {
            assertFalse(ResourcePackTracker.loaded(Map.of(OCULUS, status), Set.of()), status.name());
        }
    }

    @Test
    void noStatusesMeansNoPack() {
        assertFalse(ResourcePackTracker.loaded(Map.of(), Set.of()));
    }
}
