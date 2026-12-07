package dev.leivur.chesttoshulker;

import dev.leivur.chesttoshulker.gui.OrganizeScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Only called when LeivurUI is installed. Constructing the screen straight from {@link ChestToShulkerClient} made the
 * JVM verifier load OrganizeScreen (a LeivurUI subclass) while linking that class, which crashed without the library.
 */
final class LibGate {
    private LibGate() {
    }

    static void openPanel(Minecraft client, Screen from) {
        client.setScreenAndShow(new OrganizeScreen(from));
    }
}
