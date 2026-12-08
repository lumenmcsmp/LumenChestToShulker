package dev.lumenmc.chesttoshulker.gametest;

import dev.lumenmc.backpacks.BackpackData;
import dev.lumenmc.backpacks.BackpackLayout;
import dev.lumenmc.backpacks.BackpackMenu;
import dev.lumenmc.backpacks.ModItems;
import dev.lumenmc.backpacks.WornBackpack;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.ArrayList;
import java.util.List;

/** Real LumenBackpacks backpack on the test player (server test only; needs the mod on the classpath). */
final class BackpackStress {
    private BackpackStress() {}

    /** Clears the player, wears a backpack holding {@code boxes} empty shulkers (+ an iron ingot stack) and optionally opens it. */
    static void setup(ServerPlayer p, int boxes, boolean open) {
        p.closeContainer();
        p.getInventory().clearContent();
        ItemStack bag = new ItemStack(ModItems.BACKPACK);
        NonNullList<ItemStack> items = NonNullList.withSize(BackpackLayout.TOTAL, ItemStack.EMPTY);
        for (int i = 0; i < boxes && i < 26; i++) items.set(i, new ItemStack(Items.SHULKER_BOX));
        items.set(Math.min(boxes, 26), new ItemStack(Items.IRON_INGOT, 5)); // clutter that must stay put
        BackpackData.write(bag, items);
        WornBackpack.set(p, bag);
        if (open && !dev.lumenmc.backpacks.BackpackAccess.openWorn(p)) throw new IllegalStateException("could not open the worn backpack");
    }

    /** A real ServerPlayer on a detached connection, standing where {@code at} stands. */
    static ServerPlayer menuPlayer(net.minecraft.server.MinecraftServer server, ServerPlayer at) {
        ServerPlayer sp = new ServerPlayer(server, (net.minecraft.server.level.ServerLevel) at.level(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "BagTester"),
                net.minecraft.server.level.ClientInformation.createDefault());
        new net.minecraft.server.network.ServerGamePacketListenerImpl(server,
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), sp,
                net.minecraft.server.network.CommonListenerCookie.createInitial(sp.getGameProfile(), false));
        sp.setPos(at.getX(), at.getY(), at.getZ());
        return sp;
    }

    static ItemStack worn(ServerPlayer p) {
        return WornBackpack.get(p);
    }

    /** Contents of the worn backpack (its saved component). */
    static List<ItemStack> contents(ServerPlayer p) {
        ItemStack bag = WornBackpack.get(p);
        return bag.isEmpty() ? List.of() : new ArrayList<>(BackpackData.read(bag));
    }

    /** Max distinct item types over the backpack's non-empty shulkers. */
    static int maxTypesPerShulker(ServerPlayer p) {
        int max = 0;
        for (ItemStack s : contents(p)) {
            ItemContainerContents c = s.get(DataComponents.CONTAINER);
            if (c == null) continue;
            max = Math.max(max, (int) c.nonEmptyItemCopyStream().map(ItemStack::getItem).distinct().count());
        }
        return max;
    }

    /** Items sitting in the worn backpack's shulkers. */
    static long itemsInShulkers(ServerPlayer p) {
        long n = 0;
        for (ItemStack s : contents(p)) {
            ItemContainerContents c = s.get(DataComponents.CONTAINER);
            if (c != null) n += c.nonEmptyItemCopyStream().mapToLong(ItemStack::getCount).sum();
        }
        return n;
    }

    /** Menu check: the open backpack's live slots hold exactly what the saved component holds. */
    static String menuMismatch(ServerPlayer p) {
        if (!(p.containerMenu instanceof BackpackMenu m)) return "backpack menu is not open any more";
        List<ItemStack> saved = contents(p);
        for (int i = 0; i < m.storageSlots(); i++) {
            ItemStack live = m.getSlot(i).getItem();
            ItemStack disk = i < saved.size() ? saved.get(i) : ItemStack.EMPTY;
            if (!ItemStack.matches(live, disk)) return "slot " + i + " live=" + live + " saved=" + disk;
        }
        return null;
    }
}
