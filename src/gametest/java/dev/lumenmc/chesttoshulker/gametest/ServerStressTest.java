package dev.lumenmc.chesttoshulker.gametest;

import dev.lumenmc.chesttoshulker.LumenChestToShulker;
import dev.lumenmc.chesttoshulker.data.ModConfig;
import dev.lumenmc.chesttoshulker.filter.ItemMatcher;
import dev.lumenmc.chesttoshulker.group.GroupMode;
import dev.lumenmc.chesttoshulker.job.OrganizeJob;
import dev.lumenmc.chesttoshulker.net.ProgressPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Headless dedicated-server stress test (run with {@code ./gradlew runServerTest}).
 * Builds 432 chests, runs the real job through the real tick loop and checks conservation,
 * grouping and tick time. Exits 0 on success, 1 on failure.
 */
public class ServerStressTest implements ModInitializer {
    private static final long MAX_TICK_NANOS = 50_000_000L;

    private enum Stage { WAIT, RUN_1, RUN_2, RUN_3, RUN_4, RUN_5, RUN_6, RUN_7, RUN_8, DONE }

    private final List<String> log = new ArrayList<>();
    private Stage stage = Stage.WAIT;
    private int waitTicks;
    private ServerPlayer player;
    private List<Container> chests;
    private Map<String, Long> before;
    private final AtomicReference<ProgressPayload> last = new AtomicReference<>();
    private long maxJobTick;
    private int jobTicks;
    private long startTick;
    private boolean failed;
    private final List<ItemStack> external = new ArrayList<>();
    private List<BlockPos> positions;

    @Override
    public void onInitialize() {
        if (!Boolean.getBoolean("lumenchesttoshulker.servertest")) return;
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            ModConfig.get().maxRadius = 12;
            ModConfig.get().maxStacksPerTick = 64;
            ModConfig.get().maxMicrosPerTick = 1500;
        });
        ServerTickEvents.START_SERVER_TICK.register(server -> startTick = System.nanoTime());
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
    }

    private void tick(MinecraftServer server) {
        long dt = System.nanoTime() - startTick;
        try {
            switch (stage) {
                case WAIT -> {
                    if (++waitTicks < 40) return;
                    ServerLevel level = server.overworld();
                    BlockPos center = StressSupport.groundCenter(level, 1000, 1000);
                    player = FakePlayer.get(level);
                    player.setPos(center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
                    chests = StressSupport.buildChests(level, center, 12, 3, 42L);
                    log("chests built: " + chests.size());
                    // operator command: set an option, check it applied and was clamped, then put it back
                    var cfg = dev.lumenmc.chesttoshulker.data.ModConfig.get();
                    int oldRadius = cfg.maxRadius;
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "lumenchesttoshulker set maxRadius 20");
                    if (cfg.maxRadius != 20) fail("/lumenchesttoshulker set maxRadius 20 did not apply: " + cfg.maxRadius);
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "lumenchesttoshulker set maxRadius 9999");
                    if (cfg.maxRadius != 48) fail("/lumenchesttoshulker set maxRadius 9999 was not clamped to 48: " + cfg.maxRadius);
                    cfg.maxRadius = oldRadius;
                    dev.lumenmc.chesttoshulker.data.ModConfig.save();
                    stage = Stage.RUN_1;
                    prepareRun(1, 30);
                }
                case RUN_1 -> checkRun(server, dt, 1, Stage.RUN_2);
                case RUN_2 -> checkRun(server, dt, 2, Stage.RUN_3);
                case RUN_3 -> checkRun(server, dt, 3, Stage.RUN_4);
                case RUN_4 -> checkRun(server, dt, 4, Stage.RUN_5);
                case RUN_5 -> checkRun(server, dt, 5, Stage.RUN_6);
                case RUN_6 -> checkRun(server, dt, 6, Stage.RUN_7);
                case RUN_7 -> checkRun(server, dt, 7, Stage.RUN_8);
                case RUN_8 -> checkRun(server, dt, 8, Stage.DONE);
                case DONE -> {}
            }
        } catch (Throwable t) {
            log("EXCEPTION: " + t);
            for (StackTraceElement e : t.getStackTrace()) log("  at " + e);
            failed = true;
            finish();
        }
    }

    private void prepareRun(int run, int shulkers) {
        if (run > 1) refill();
        if (run == 5) { // 2 in the inventory, 20 in the worn backpack (closed)
            StressSupport.giveShulkers(player, 2);
            BackpackStress.setup(player, 20, false);
            player.getInventory().setItem(9, new ItemStack(net.minecraft.world.item.Items.SHULKER_BOX));
            player.getInventory().setItem(10, new ItemStack(net.minecraft.world.item.Items.SHULKER_BOX));
        } else if (run == 6) { // nothing in the inventory, 20 in the worn backpack, backpack OPEN while the job runs
            // a FakePlayer has no connection and cannot open menus: use a detached real ServerPlayer like LumenBackpacks' own test
            ServerPlayer old = player;
            player = BackpackStress.menuPlayer(server(), old);
            BackpackStress.setup(player, 20, true);
        } else if (run == 7) { // 108-slot backpack, 20 shulkers only in hidden rows (slots 60..79), closed, none in the inventory
            BackpackStress.setup(player, 20, false, 60);
        } else if (run == 8) { // same, backpack OPEN (scrolled to the top, so the shulkers are not even visible)
            ServerPlayer old = player;
            player = BackpackStress.menuPlayer(server(), old);
            BackpackStress.setup(player, 20, true, 60);
        } else {
            BackpackStress.setup(player, 0, false);
            dev.lumenmc.backpacks.WornBackpack.set(player, ItemStack.EMPTY);
            StressSupport.giveShulkers(player, shulkers);
        }
        before = StressSupport.count(chests, player);
        last.set(null);
        maxJobTick = 0;
        jobTicks = 0;
        GroupMode mode = run == 3 || run == 6 || run == 8 ? GroupMode.MIXED : GroupMode.PER_ITEM;
        external.clear();
        positions = StressSupport.positions(chests);
        if (run == 4) before = StressSupport.countLive((ServerLevel) player.level(), positions, player, external);
        boolean mix = false;
        log("run " + run + ": mode=" + mode + " shulkers=" + shulkers + " items=" + before.values().stream().mapToLong(l -> l).sum());
        LumenChestToShulker.startJob(player, new OrganizeJob.Options(mode, 12, mix, ItemMatcher.NONE, ItemMatcher.NONE),
                last::set);
    }

    private MinecraftServer server() {
        return player.level().getServer();
    }

    private void refill() {
        // restore chest contents deterministically by rebuilding (same seed, same positions)
        ServerLevel level = (ServerLevel) player.level();
        BlockPos c = player.blockPosition();
        chests = StressSupport.buildChests(level, c, 12, 3, 42L);
    }

    private void checkRun(MinecraftServer server, long tickNanos, int run, Stage next) {
        jobTicks++;
        maxJobTick = Math.max(maxJobTick, tickNanos);
        if (run == 4 && jobTicks == 7 && LumenChestToShulker.hasJob(player.getUUID())) interfere();
        if (LumenChestToShulker.hasJob(player.getUUID())) {
            if (jobTicks > 20 * 120) fail("job did not finish in 2 minutes");
            return;
        }
        ProgressPayload p = last.get();
        Map<String, Long> after = run == 4
                ? StressSupport.countLive((ServerLevel) player.level(), positions, player, external)
                : StressSupport.count(chests, player);
        boolean conserved = before.equals(after);
        log("run " + run + ": state=" + (p == null ? "none" : p.state()) + " moved=" + (p == null ? 0 : p.itemsMoved())
                + " leftover=" + (p == null ? 0 : p.leftover()) + " ticks=" + jobTicks
                + " maxTickMs=" + String.format("%.2f", maxJobTick / 1e6)
                + " chestItemsLeft=" + StressSupport.chestItems(chests) + " conserved=" + conserved
                + " maxTypesPerShulker=" + StressSupport.maxTypesPerShulker(player)
                + (p == null ? "" : " chests=" + p.chests() + " shulkers=" + p.shulkers() + " mixed=" + p.mixed()));
        if (!conserved) fail("run " + run + ": items lost or duplicated\n before=" + before + "\n after=" + after);
        if (maxJobTick > MAX_TICK_NANOS) fail("run " + run + ": tick exceeded 50ms");
        if (p == null) fail("run " + run + ": no progress reported");
        if (StressSupport.chestItems(chests) != 0) {
            java.util.Map<String, Integer> byLayer = new java.util.TreeMap<>();
            for (Container c : chests) {
                if (c instanceof net.minecraft.world.level.block.entity.BlockEntity be && !c.isEmpty()) {
                    BlockPos bp = be.getBlockPos();
                    byLayer.merge("dy=" + (bp.getY() - player.blockPosition().getY()) + " dx>0=" + (bp.getX() > player.blockPosition().getX()) + " dz>0=" + (bp.getZ() > player.blockPosition().getZ()), 1, Integer::sum);
                }
            }
            log("non-empty chests by position: " + byLayer + " player=" + player.blockPosition());
        }
        if (p != null && p.itemsMoved() > 0 && (p.chests() < 1 || p.shulkers() < 1)) fail("run " + run + ": counters empty");
        if (p != null && run <= 2 && p.mixed()) fail("run " + run + ": reported mixed in PER_ITEM mode");
        if (p != null && run == 3 && !p.mixed()) fail("run 3: should report mixed items");
        if (run == 4) {
            log("run 4 (player/world interfered mid-job) conservation=" + conserved);
        }
        if (run == 1) {
            if (p.chests() < 300) fail("run 1: expected chests close to 432, got " + p.chests());
            if (p.state() != ProgressPayload.DONE) fail("run 1 should fit everything, state=" + p.state());
            if (StressSupport.chestItems(chests) != 0) fail("run 1: chests not empty");
            if (StressSupport.maxTypesPerShulker(player) != 1) fail("run 1: shulkers were mixed in PER_ITEM mode");
        }
        if (run == 2) {
            if (p.state() != ProgressPayload.NO_SPACE) fail("run 2 should run out of space, state=" + p.state());
            if (p.shulkers() != 2 || p.leftover() <= 0) fail("run 2: expected 2 shulkers and leftovers");
            if (StressSupport.maxTypesPerShulker(player) != 1) fail("run 2: mixing without mix flag");
        }
        if (run == 5) {
            long inBag = BackpackStress.itemsInShulkers(player);
            log("run 5: items inside backpack shulkers=" + inBag + " maxTypesInBagShulker=" + BackpackStress.maxTypesPerShulker(player));
            if (inBag <= 0) fail("run 5: backpack shulkers were not used");
            if (BackpackStress.maxTypesPerShulker(player) > 1) fail("run 5: a backpack shulker was mixed in PER_ITEM mode");
            if (p.shulkers() < 3) fail("run 5: expected inventory AND backpack shulkers, got " + p.shulkers());
            boolean clutter = BackpackStress.contents(player).stream().anyMatch(x -> x.is(net.minecraft.world.item.Items.IRON_INGOT) && x.getCount() == 5);
            if (!clutter) fail("run 5: the clutter stack inside the backpack changed");
        }
        if (run == 6) {
            long inBag = BackpackStress.itemsInShulkers(player);
            String mismatch = BackpackStress.menuMismatch(player);
            log("run 6: items inside backpack shulkers=" + inBag + " menuMismatch=" + mismatch);
            if (inBag <= 0) fail("run 6: backpack shulkers were not used while the backpack was open");
            if (mismatch != null) fail("run 6: open backpack menu out of sync: " + mismatch);
            player.closeContainer();
        }
        if (run == 7 || run == 8) {
            long inBag = BackpackStress.itemsInShulkers(player);
            log("run " + run + ": items inside hidden-row backpack shulkers=" + inBag + " shulkers=" + p.shulkers());
            if (inBag <= 0) fail("run " + run + ": shulkers in slots >54 were not found/used");
            if (p.shulkers() < 1) fail("run " + run + ": no shulker counted");
            if (run == 7 && BackpackStress.maxTypesPerShulker(player) > 1) fail("run 7: a backpack shulker was mixed in PER_ITEM mode");
            boolean clutter = BackpackStress.contents(player).stream().anyMatch(x -> x.is(net.minecraft.world.item.Items.IRON_INGOT) && x.getCount() == 5);
            if (!clutter) fail("run " + run + ": the clutter stack inside the backpack changed");
            if (run == 8) {
                String mm = BackpackStress.menuMismatch(player), cm = BackpackStress.serverContainerMismatch(player);
                if (mm != null) fail("run 8: open menu out of sync: " + mm);
                if (cm != null) fail("run 8: server container out of sync: " + cm);
                player.closeContainer();
            }
        }
        if (run == 3 && p.state() != ProgressPayload.DONE) fail("run 3 (mixed, 30 shulkers) should fit, state=" + p.state());
        if (failed) {
            finish();
            return;
        }
        if (next == Stage.DONE) {
            finish();
            return;
        }
        stage = next;
        prepareRun(run + 1, run == 1 ? 2 : 30);
    }

    /** Things a player or the world can do while a job runs. None of them may lose or duplicate an item. */
    private void interfere() {
        ServerLevel level = (ServerLevel) player.level();
        int broken = 0;
        for (BlockPos pos : positions) {
            if (broken >= 40) break;
            if (level.getBlockEntity(pos) instanceof Container c && !c.isEmpty()) {
                level.destroyBlock(pos, true); // drops its contents; the stale block entity must not be read again
                broken++;
            }
        }
        var inv = player.getInventory();
        external.add(inv.removeItem(0, 1));           // player takes a shulker out of the inventory
        ItemStack s1 = inv.getItem(1);                // player empties another shulker (e.g. via Easy Shulker Boxes)
        if (s1.has(net.minecraft.core.component.DataComponents.CONTAINER)) {
            ItemStack taken = s1.copy();
            s1.remove(net.minecraft.core.component.DataComponents.CONTAINER);
            external.add(taken);
        }
        ItemStack s2 = inv.getItem(2);                // player adds an item to a third shulker
        if (dev.lumenmc.chesttoshulker.job.ShulkerBin.isShulker(s2)) {
            java.util.List<ItemStack> items = new ArrayList<>(
                    s2.getOrDefault(net.minecraft.core.component.DataComponents.CONTAINER,
                            net.minecraft.world.item.component.ItemContainerContents.EMPTY).itemCopies().toList());
            while (items.size() < 27) items.add(ItemStack.EMPTY);
            int free = -1;
            for (int i = 0; i < items.size() && free < 0; i++) if (items.get(i).isEmpty()) free = i;
            if (free >= 0) { // never overwrite an existing stack: that would be the test destroying items
                items.set(free, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));
                s2.set(net.minecraft.core.component.DataComponents.CONTAINER,
                        net.minecraft.world.item.component.ItemContainerContents.fromItems(items));
                before.merge("minecraft:diamond", 7L, Long::sum);
            }
        }
        log("interference: broke " + broken + " chests, removed 1 shulker, emptied 1, added 7 diamonds to 1");
    }

    private void fail(String msg) {
        failed = true;
        log("FAIL: " + msg);
    }

    private void log(String s) {
        log.add(s);
        System.out.println("[ServerStressTest] " + s);
    }

    private void finish() {
        stage = Stage.DONE;
        log(failed ? "RESULT: FAILED" : "RESULT: PASSED");
        try {
            Path out = FabricLoader.getInstance().getGameDir().resolve("../servertest-result.txt").normalize();
            Files.write(out, log);
        } catch (Exception ignored) {
        }
        System.out.flush();
        Runtime.getRuntime().halt(failed ? 1 : 0);
    }
}
