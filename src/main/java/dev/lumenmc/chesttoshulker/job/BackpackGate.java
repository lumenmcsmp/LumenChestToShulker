package dev.lumenmc.chesttoshulker.job;

import dev.lumenmc.chesttoshulker.LumenChestToShulker;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;

/**
 * The only door to {@link BackpackBins}. That class touches the LumenBackpacks API, so it is created only after
 * checking the mod is loaded (same trick as LibGate for LumenUI).
 */
final class BackpackGate {
    private BackpackGate() {
    }

    /** The link for this player, or null when the option is off, the mod is missing or its API does not match. */
    static BinLink open(ServerPlayer player, boolean enabled) {
        if (!enabled || !FabricLoader.getInstance().isModLoaded("lumenbackpacks")) return null;
        try {
            return new BackpackBins(player);
        } catch (LinkageError | RuntimeException e) {
            LumenChestToShulker.LOGGER.warn("LumenBackpacks is installed but its API could not be used; skipping backpack shulkers", e);
            return null;
        }
    }
}
