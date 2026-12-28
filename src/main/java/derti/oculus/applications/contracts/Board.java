package derti.oculus.applications.contracts;

import org.bukkit.block.Block;

/** A block with the hologram of the contract board above it. */
public record Board(String world, int x, int y, int z) {

    public static Board of(Block block) {
        return new Board(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
    }
}
