package dev.lumenmc.chesttoshulker.filter;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * Items other mods build on a vanilla base, recognised by {@code minecraft:custom_data} only (no dependency on those mods):
 * LumenBackpacks backpacks and power items, LumenMirror mirrors and place markers.
 */
public final class SpecialItems {
    private SpecialItems() {}

    private static CompoundTag data(ItemStack s) {
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return d == null ? null : d.copyTag();
    }

    /** A backpack, or a container item or bundle with one somewhere inside: never goes into a shulker. */
    public static boolean carriesBackpack(ItemStack s) {
        CompoundTag t = data(s);
        return t != null && t.getStringOr("lumenbackpacks", "").equals("backpack")
                || s.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().anyMatch(SpecialItems::carriesBackpack)
                || s.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).itemCopies().anyMatch(SpecialItems::carriesBackpack);
    }

    /** The own type of a mirror, marker or power item (e.g. {@code lumenmirror=magic_mirror}), or null for ordinary stacks. */
    public static String ownType(ItemStack s) {
        CompoundTag t = data(s);
        if (t == null) return null;
        if (t.contains("lumenmirror")) return "lumenmirror=" + t.getStringOr("lumenmirror", "");
        String kind = t.getStringOr("lumenbackpacks", "");
        return kind.startsWith("power_") ? "lumenbackpacks=" + kind : null;
    }

    public static boolean isOwnType(ItemStack s) {
        return ownType(s) != null;
    }
}
