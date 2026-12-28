package derti.oculus.api;

/**
 * One entry of a list for an editor.
 *
 * @param id   what is stored and given back to Oculus; it does not change between versions
 * @param name for people, in Russian
 */
public record NpcOption(String id, String name) {
}
