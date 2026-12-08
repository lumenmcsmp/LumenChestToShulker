package dev.lumenmc.chesttoshulker.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads where the inventory window really is (it moves when the recipe book opens). */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
    @Accessor("leftPos")
    int lumenchesttoshulker$leftPos();

    @Accessor("topPos")
    int lumenchesttoshulker$topPos();

    @Accessor("imageHeight")
    int lumenchesttoshulker$imageHeight();
}
