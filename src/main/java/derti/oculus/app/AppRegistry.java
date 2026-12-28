package derti.oculus.app;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Installed applications by id. Populated once during plugin enable. */
public final class AppRegistry {

    private final Map<String, OculusApp> apps = new LinkedHashMap<>();

    public void register(OculusApp app) {
        String id = app.id().toLowerCase(Locale.ROOT);
        if (apps.containsKey(id)) {
            throw new IllegalStateException("Oculus application '" + id + "' is already registered");
        }
        apps.put(id, app);
    }

    public Optional<OculusApp> find(String id) {
        return Optional.ofNullable(apps.get(id.toLowerCase(Locale.ROOT)));
    }
}
