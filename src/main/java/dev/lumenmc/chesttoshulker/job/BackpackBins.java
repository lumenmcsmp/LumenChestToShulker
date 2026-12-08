package dev.lumenmc.chesttoshulker.job;

import dev.lumenmc.backpacks.api.ItemContainerView;
import dev.lumenmc.backpacks.api.ItemContainers;
import dev.lumenmc.chesttoshulker.group.GroupMode;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Shulker boxes inside the player's backpacks (worn first, then carried) as bins. ONLY class that references the
 * LumenBackpacks API; reach it through {@link BackpackGate}.
 *
 * <p>Views are short lived, so they are reopened every tick in {@link #begin()} and shared by all bins of that tick: two
 * shulkers of one backpack are saved through the same view and never overwrite each other. If the player has the
 * backpack open, the API hands out its live menu container, so this and the player's clicks stay in sync. A shulker
 * is addressed by (backpack index, slot); whatever stack is there now wins, like with inventory slots.
 */
final class BackpackBins implements BinLink {
    private final ServerPlayer player;
    private List<ItemContainerView> bags = List.of();

    BackpackBins(ServerPlayer player) {
        this.player = player;
    }

    @Override
    public void begin() {
        bags = ItemContainers.backpacksOf(player);
    }

    @Override
    public List<ShulkerBin> bins(GroupMode mode) {
        List<ShulkerBin> out = new ArrayList<>();
        for (int b = 0; b < bags.size(); b++) {
            ItemContainerView bag = bags.get(b);
            for (int slot = 0; slot < bag.size(); slot++) {
                if (ShulkerBin.isShulker(bag.get(slot))) out.add(new ShulkerBin(new At(b, slot), mode));
            }
        }
        return out;
    }

    private final class At implements ShulkerBin.Backing {
        private final int bag;
        private final int slot;

        At(int bag, int slot) {
            this.bag = bag;
            this.slot = slot;
        }

        @Override
        public ItemStack current() {
            if (bag >= bags.size() || slot >= bags.get(bag).size()) return ItemStack.EMPTY;
            return bags.get(bag).get(slot);
        }

        @Override
        public void saved() {
            bags.get(bag).commit();
        }
    }
}
