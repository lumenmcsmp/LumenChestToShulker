package dev.lumenmc.chesttoshulker.job;

import dev.lumenmc.backpacks.BackpackData;
import dev.lumenmc.backpacks.BackpackLayout;
import dev.lumenmc.backpacks.BackpackSize;
import dev.lumenmc.backpacks.api.ItemContainerView;
import dev.lumenmc.backpacks.api.ItemContainers;
import dev.lumenmc.chesttoshulker.LumenChestToShulker;
import dev.lumenmc.chesttoshulker.group.GroupMode;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
    /** Per bag, shulkers as they will be after this tick's accepted inserts (by slot): they count before being written back. */
    private final Map<Integer, Map<Integer, ItemStack>> pending = new HashMap<>();
    /** Per bag, the power and tool items: they weigh too, and the view does not show them. */
    private final Map<Integer, List<ItemStack>> special = new HashMap<>();
    /** False once the installed LumenBackpacks turns out to have no size limit (older than 0.4.2). */
    private boolean capped = true;

    BackpackBins(ServerPlayer player) {
        this.player = player;
    }

    @Override
    public void begin() {
        bags = ItemContainers.backpacksOf(player);
        pending.clear();
        special.clear();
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

        @Override
        public boolean fits(ItemStack after) {
            if (!capped) return true;
            try {
                ItemContainerView view = bags.get(bag);
                Map<Integer, ItemStack> planned = pending.computeIfAbsent(bag, k -> new HashMap<>());
                List<ItemStack> contents = new ArrayList<>();
                for (int i = 0; i < view.size(); i++) contents.add(planned.getOrDefault(i, view.get(i)));
                contents.addAll(special.computeIfAbsent(bag, k -> {
                    List<ItemStack> all = BackpackData.read(view.owner());
                    return List.of(all.get(BackpackLayout.POWER_SLOT), all.get(BackpackLayout.TOOL_SLOT));
                }));
                if (!BackpackSize.fits(contents, slot, after)) return false;
                planned.put(slot, after);
                return true;
            } catch (LinkageError e) {
                capped = false;
                LumenChestToShulker.LOGGER.warn("The installed LumenBackpacks has no backpack size limit (0.4.2 added it); not checking it", e);
                return true;
            }
        }
    }
}
