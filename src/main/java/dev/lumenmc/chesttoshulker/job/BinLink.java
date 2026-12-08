package dev.lumenmc.chesttoshulker.job;

import dev.lumenmc.chesttoshulker.group.GroupMode;

import java.util.List;

/**
 * An extra place that holds shulker boxes besides the inventory slots (today: the player's LumenBackpacks backpack).
 * Pure interface with no mod types, so {@link OrganizeJob} never loads the optional mod's classes.
 */
public interface BinLink {
    /** Called once per tick before anything is read: reopen whatever short-lived views the link needs. */
    void begin();

    /** One bin per shulker box found right now. Call after {@link #begin()}. */
    List<ShulkerBin> bins(GroupMode mode);
}
