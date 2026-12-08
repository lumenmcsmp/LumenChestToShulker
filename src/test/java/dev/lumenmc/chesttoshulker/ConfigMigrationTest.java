package dev.lumenmc.chesttoshulker;

import static org.junit.jupiter.api.Assertions.*;

import dev.lumenmc.chesttoshulker.data.ModConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigMigrationTest {
    @Test
    void copiesOldFilesOnceAndKeepsTheOldOnes(@TempDir Path root) throws Exception {
        Path old = Files.createDirectories(root.resolve("chesttoshulker"));
        Files.writeString(old.resolve("config.json"), "{\"maxRadius\":12}");
        Files.writeString(old.resolve("client.json"), "{\"radius\":5}");

        ModConfig.migrateOldConfig(root);

        Path nw = root.resolve("lumenchesttoshulker");
        assertEquals("{\"maxRadius\":12}", Files.readString(nw.resolve("config.json")));
        assertEquals("{\"radius\":5}", Files.readString(nw.resolve("client.json")));
        assertTrue(Files.exists(old.resolve("config.json")));

        Files.writeString(nw.resolve("config.json"), "{\"maxRadius\":30}");
        ModConfig.migrateOldConfig(root);
        assertEquals("{\"maxRadius\":30}", Files.readString(nw.resolve("config.json")));
    }

    @Test
    void noOldFolderIsANoOp(@TempDir Path root) throws Exception {
        ModConfig.migrateOldConfig(root);
        assertFalse(Files.exists(root.resolve("lumenchesttoshulker")));
    }
}
