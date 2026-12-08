package dev.lumenmc.chesttoshulker;

import dev.lumenmc.chesttoshulker.gui.OrganizeScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Only called when LumenUI is installed. Constructing the screen straight from {@link LumenChestToShulkerClient} made the
 * JVM verifier load OrganizeScreen (a LumenUI subclass) while linking that class, which crashed without the library.
 */
final class LibGate {
    private LibGate() {
    }

    static void openPanel(Minecraft client, Screen from) {
        client.setScreenAndShow(new OrganizeScreen(from));
    }
}
