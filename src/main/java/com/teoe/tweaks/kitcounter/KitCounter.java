package com.teoe.tweaks.kitcounter;

import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.events.entity.player.InteractBlockEvent;
import meteordevelopment.meteorclient.events.game.GameLeftEvent;
import meteordevelopment.meteorclient.events.packets.InventoryEvent;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.utils.player.ChatUtils;
import meteordevelopment.meteorclient.utils.player.Rotations;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import com.teoe.tweaks.TeoeTweaks;

import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;

import static meteordevelopment.meteorclient.MeteorClient.mc;

/**
 * State and event handling behind {@code .kitCounter}. Everything lives in memory only:
 * leaving the world throws the scan (and the exclusions) away.
 */
public final class KitCounter {
    public enum Mode { AUTO, MANUAL }

    private static final String PREFIX = "KitCounter";
    private static final int OPEN_TIMEOUT_TICKS = 40;
    private static final int DELAY_BETWEEN_CHESTS_TICKS = 4;
    private static final int MANUAL_INTERACT_VALID_TICKS = 40;
    private static final int EXCLUDE_DEBOUNCE_TICKS = 10;

    private static final Color SCANNED_SIDES = new Color(0, 255, 0, 25), SCANNED_LINES = new Color(0, 255, 0, 200);
    private static final Color EXCLUDED_SIDES = new Color(255, 0, 0, 40), EXCLUDED_LINES = new Color(255, 0, 0, 220);
    private static final Color SKIPPED_SIDES = new Color(255, 200, 0, 30), SKIPPED_LINES = new Color(255, 200, 0, 220);

    private static KitCounter instance;

    private Mode mode;
    private boolean excluding;
    private boolean paused;
    private boolean reporting;

    /** Keyed by the canonical position of a chest (the lower of the two halves for double chests). */
    private final Map<BlockPos, List<ShulkerRecord>> scanned = new HashMap<>();
    private final Set<BlockPos> skipped = new HashSet<>();
    private final Set<BlockPos> excluded = new LinkedHashSet<>();

    private BlockPos openingChest;
    private int openTimeout;
    private int cooldown;

    private BlockPos manualChest;
    private int manualChestAge;

    private BlockPos lastToggled;
    private int lastToggleAge;

    private KitCounter() {
        MeteorClient.EVENT_BUS.subscribe(this);
    }

    public static KitCounter get() {
        if (instance == null) instance = new KitCounter();
        return instance;
    }

    // Commands

    public void start(Mode newMode) {
        if (reporting) {
            error("A report is being generated, wait for it to finish.");
            return;
        }
        if (mode == newMode) {
            warning("The scan is already running in %s mode.", modeName(newMode));
            return;
        }

        boolean switching = mode != null;
        abortOpening();
        mode = newMode;
        paused = false;

        if (switching) info("Switched to %s mode, the results collected so far are kept.", modeName(newMode));
        else if (newMode == Mode.AUTO) info("Automatic scan started: the chests within reach will be opened and scanned.");
        else info("Manual scan started: open the chests yourself.");

        if (excluding) info("Exclusion mode is on: the scan will start after exclude stop.");
    }

    public void stop() {
        if (mode == null) {
            error("No scan is running.");
            return;
        }

        Map<KitSignature, KitReport.Entry> kits = aggregate();
        int chests = scanned.size();
        int skippedCount = skipped.size();

        abortOpening();
        mode = null;
        paused = false;
        scanned.clear();
        skipped.clear();

        info("Scan finished: %d chests scanned, %d skipped.", chests, skippedCount);
        if (kits.isEmpty()) {
            warning("No kits found, no report generated.");
            return;
        }

        List<KitReport.Entry> entries = new ArrayList<>(kits.values());
        entries.sort(Comparator.comparingInt(KitReport.Entry::count).reversed());
        generateReport(entries, chests);
    }

    public void pause() {
        if (paused) {
            warning("Already paused.");
            return;
        }
        if (mode == null && !excluding) {
            error("Nothing to pause.");
            return;
        }
        abortOpening();
        paused = true;
        info("Paused. Use resume to continue.");
    }

    public void resume() {
        if (!paused) {
            error("Not paused.");
            return;
        }
        paused = false;
        info("Resumed.");
    }

    public void excludeStart() {
        if (excluding) {
            warning("Exclusion mode is already on.");
            return;
        }
        abortOpening();
        excluding = true;
        lastToggled = null;
        info("Exclusion mode: right-click a chest to exclude it, right-click it again to include it.");
        if (mode != null) info("The scan is suspended until exclude stop.");
    }

    public void excludeStop() {
        if (!excluding) {
            error("Exclusion mode is not on.");
            return;
        }
        excluding = false;
        info("Exclusion mode ended, %d chests excluded.", excluded.size());
        if (mode != null && !paused) info("Scan resumed in %s mode.", modeName(mode));
    }

    public void excludeList() {
        if (excluded.isEmpty()) {
            info("No chests excluded.");
            return;
        }
        info("Excluded chests (%d):", excluded.size());
        for (BlockPos pos : excluded) info(" - %d, %d, %d", pos.getX(), pos.getY(), pos.getZ());
    }

    public void status() {
        if (mode == null && !excluding) {
            info("Inactive. Excluded chests: %d.", excluded.size());
            return;
        }
        String state = mode == null ? "exclusion only" : modeName(mode) + " mode";
        if (excluding && mode != null) state += ", exclusion on";
        if (paused) state += ", paused";
        info("Status: %s.", state);
        if (mode != null) {
            int kits = scanned.values().stream().mapToInt(list -> list.stream().mapToInt(ShulkerRecord::count).sum()).sum();
            info("Chests scanned: %d, kits counted: %d, skipped: %d.", scanned.size(), kits, skipped.size());
        }
        info("Excluded chests: %d.", excluded.size());
    }

    // Events

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (manualChest != null && ++manualChestAge > MANUAL_INTERACT_VALID_TICKS) manualChest = null;
        if (lastToggled != null) lastToggleAge++;

        if (!isScanning() || mode != Mode.AUTO || mc.player == null || mc.level == null) return;

        if (openingChest != null) {
            if (--openTimeout <= 0) {
                warning("The chest at %s did not open, skipped.", coords(openingChest));
                skipped.add(openingChest);
                abortOpening();
                cooldown = DELAY_BETWEEN_CHESTS_TICKS;
            }
            return;
        }

        if (cooldown > 0) {
            cooldown--;
            return;
        }
        //? if >=26.2 {
        /*if (mc.gui.screen() != null || mc.player.isShiftKeyDown()) return;
        *///?} else {
        if (mc.screen != null || mc.player.isShiftKeyDown()) return;
        //?}

        BlockPos target = findNextChest();
        if (target != null) open(target);
    }

    @EventHandler
    private void onInventory(InventoryEvent event) {
        if (mc.player == null || mc.level == null || !isScanning()) return;

        AbstractContainerMenu handler = mc.player.containerMenu;
        if (!(handler instanceof ChestMenu container) || event.packet.containerId() != handler.containerId) return;

        if (mode == Mode.AUTO && openingChest != null) {
            record(openingChest, container);
            openingChest = null;
            mc.player.closeContainer();
            cooldown = DELAY_BETWEEN_CHESTS_TICKS;
        } else if (mode == Mode.MANUAL && manualChest != null) {
            record(manualChest, container);
            manualChest = null;
        }
    }

    @EventHandler
    private void onInteractBlock(InteractBlockEvent event) {
        if (mc.level == null || paused) return;
        BlockPos chest = canonical(event.result.getBlockPos());

        if (excluding) {
            if (chest == null) return;
            event.cancel();
            // Holding right-click repeats the interaction every few ticks; only the first one toggles.
            boolean repeat = chest.equals(lastToggled) && lastToggleAge <= EXCLUDE_DEBOUNCE_TICKS;
            lastToggled = chest;
            lastToggleAge = 0;
            if (!repeat) toggleExcluded(chest);
            return;
        }

        if (mode == Mode.MANUAL) {
            manualChest = chest != null && !excluded.contains(chest) ? chest : null;
            manualChestAge = 0;
            if (chest != null && excluded.contains(chest)) info("The chest at %s is excluded, it won't be counted.", coords(chest));
        }
    }

    @EventHandler
    private void onRender3D(Render3DEvent event) {
        if ((mode == null && !excluding) || mc.level == null) return;

        if (mode != null) {
            for (BlockPos pos : scanned.keySet()) drawChest(event, pos, SCANNED_SIDES, SCANNED_LINES);
            for (BlockPos pos : skipped) drawChest(event, pos, SKIPPED_SIDES, SKIPPED_LINES);
        }
        for (BlockPos pos : excluded) drawChest(event, pos, EXCLUDED_SIDES, EXCLUDED_LINES);
    }

    @EventHandler
    private void onGameLeft(GameLeftEvent event) {
        boolean wasActive = mode != null || excluding || !excluded.isEmpty();
        mode = null;
        excluding = false;
        paused = false;
        scanned.clear();
        skipped.clear();
        excluded.clear();
        openingChest = null;
        manualChest = null;
        lastToggled = null;
        if (wasActive) TeoeTweaks.LOG.info("KitCounter: left the world, scan discarded.");
    }

    // Scanning

    private boolean isScanning() {
        return mode != null && !excluding && !paused;
    }

    private BlockPos findNextChest() {
        double reach = mc.player.blockInteractionRange();
        int r = (int) Math.ceil(reach) + 1;
        BlockPos center = mc.player.blockPosition();
        Vec3 eye = mc.player.getEyePosition();

        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;

        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r + 1, r))) {
            if (!(mc.level.getBlockState(pos).getBlock() instanceof ChestBlock)) continue;
            if (!mc.player.isWithinBlockInteractionRange(pos, 0)) continue;

            BlockPos chest = canonical(pos);
            if (chest == null || scanned.containsKey(chest) || excluded.contains(chest) || skipped.contains(chest)) continue;

            double dist = eye.distanceToSqr(Vec3.atCenterOf(pos));
            if (dist < bestDist) {
                bestDist = dist;
                best = pos.immutable();
            }
        }
        return best;
    }

    private void open(BlockPos pos) {
        BlockPos chest = canonical(pos);
        if (isBlocked(pos)) {
            warning("The chest at %s is blocked (block or cat on top), skipped.", coords(chest));
            skipped.add(chest);
            return;
        }

        Vec3 center = Vec3.atCenterOf(pos);
        Direction side = Direction.getApproximateNearest(mc.player.getEyePosition().subtract(center));
        Vec3 hitVec = center.add(side.getStepX() * 0.5, side.getStepY() * 0.5, side.getStepZ() * 0.5);

        openingChest = chest;
        openTimeout = OPEN_TIMEOUT_TICKS;

        Rotations.rotate(Rotations.getYaw(hitVec), Rotations.getPitch(hitVec), 50, () -> {
            if (!chest.equals(openingChest) || mc.gameMode == null || mc.player == null) return;
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(hitVec, side, pos, false));
            mc.player.swing(InteractionHand.MAIN_HAND);
        });
    }

    private void abortOpening() {
        if (openingChest == null) return;
        openingChest = null;
        if (mc.player != null && mc.player.containerMenu instanceof ChestMenu) {
            mc.player.closeContainer();
        }
    }

    private boolean isBlocked(BlockPos pos) {
        if (ChestBlock.isChestBlockedAt(mc.level, pos)) return true;
        BlockPos other = otherHalf(pos);
        return other != null && ChestBlock.isChestBlockedAt(mc.level, other);
    }

    private void record(BlockPos chest, ChestMenu container) {
        List<ShulkerRecord> records = new ArrayList<>();
        int kits = 0;

        int size = container.getRowCount() * 9;
        for (int i = 0; i < size; i++) {
            ItemStack stack = container.getSlot(i).getItem();
            if (!(Block.byItem(stack.getItem()) instanceof ShulkerBoxBlock)) continue;

            ItemContainerContents contents = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
            KitSignature signature = KitSignature.of(contents);
            if (signature == null) continue;

            NonNullList<ItemStack> layout = NonNullList.withSize(27, ItemStack.EMPTY);
            contents.copyInto(layout);

            Component customName = stack.get(DataComponents.CUSTOM_NAME);
            records.add(new ShulkerRecord(signature, customName == null ? null : customName.getString(), List.copyOf(layout), stack.getCount()));
            kits += stack.getCount();
        }

        // Re-opening a chest replaces its previous result instead of counting it twice.
        scanned.put(chest, records);
        skipped.remove(chest);
        info("Chest at %s: %d kits.", coords(chest), kits);
    }

    private void toggleExcluded(BlockPos chest) {
        if (excluded.remove(chest)) {
            info("Chest at %s included again.", coords(chest));
        } else {
            excluded.add(chest);
            boolean hadResults = scanned.remove(chest) != null;
            skipped.remove(chest);
            info("Chest at %s excluded%s.", coords(chest), hadResults ? ", its kits were removed from the count" : "");
        }
    }

    // Chest geometry

    /** Both halves of a double chest map to the same position; null when the block is not a chest. */
    private BlockPos canonical(BlockPos pos) {
        BlockState state = mc.level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChestBlock)) return null;
        BlockPos other = otherHalf(pos);
        if (other == null) return pos.immutable();
        return pos.asLong() < other.asLong() ? pos.immutable() : other.immutable();
    }

    private BlockPos otherHalf(BlockPos pos) {
        BlockState state = mc.level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChestBlock) || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) return null;
        return pos.relative(ChestBlock.getConnectedDirection(state)).immutable();
    }

    private void drawChest(Render3DEvent event, BlockPos pos, Color sides, Color lines) {
        AABB box = new AABB(pos);
        BlockPos other = otherHalf(pos);
        if (other != null) box = box.minmax(new AABB(other));
        event.renderer.box(box, sides, lines, ShapeMode.Both, 0);
    }

    // Report

    private Map<KitSignature, KitReport.Entry> aggregate() {
        Map<KitSignature, List<ShulkerRecord>> byKit = new LinkedHashMap<>();
        for (List<ShulkerRecord> records : scanned.values()) {
            for (ShulkerRecord record : records) byKit.computeIfAbsent(record.signature(), k -> new ArrayList<>()).add(record);
        }

        Map<KitSignature, KitReport.Entry> kits = new LinkedHashMap<>();
        byKit.forEach((signature, records) -> {
            Map<String, Integer> names = new LinkedHashMap<>();
            int count = 0;
            for (ShulkerRecord record : records) {
                names.merge(record.name() == null ? "" : record.name(), record.count(), Integer::sum);
                count += record.count();
            }
            String topName = Collections.max(names.entrySet(), Map.Entry.comparingByValue()).getKey();
            kits.put(signature, new KitReport.Entry(records.getFirst().layout(), topName.isEmpty() ? null : topName, count));
        });
        return kits;
    }

    private void generateReport(List<KitReport.Entry> entries, int chests) {
        reporting = true;
        info("Generating the previews of %d kits...", entries.size());

        List<CompletableFuture<byte[]>> previews = new ArrayList<>();
        for (KitReport.Entry entry : entries) {
            previews.add(KitPreviewRenderer.request(entry.layout()).exceptionally(t -> null));
        }

        CompletableFuture.allOf(previews.toArray(new CompletableFuture[0]))
            .thenApplyAsync(v -> {
                List<byte[]> images = previews.stream().map(CompletableFuture::join).toList();
                try {
                    return KitReport.write(entries, images, chests);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            })
            .whenComplete((path, failure) -> mc.execute(() -> {
                reporting = false;
                if (failure != null) {
                    TeoeTweaks.LOG.error("KitCounter: report generation failed", failure);
                    error("Report generation failed: %s", failure.getMessage());
                } else {
                    reportReady(path, entries);
                }
            }));
    }

    private void reportReady(Path path, List<KitReport.Entry> entries) {
        int total = entries.stream().mapToInt(KitReport.Entry::count).sum();
        info("Report saved: %d kits of %d types.", total, entries.size());
        info("%s", path.toAbsolutePath());
    }

    // Chat (client-side only, never sent to the server)

    private static void info(String message, Object... args) {
        ChatUtils.infoPrefix(PREFIX, message, args);
    }

    private static void warning(String message, Object... args) {
        ChatUtils.warningPrefix(PREFIX, message, args);
    }

    private static void error(String message, Object... args) {
        ChatUtils.errorPrefix(PREFIX, message, args);
    }

    private static String coords(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }

    private static String modeName(Mode mode) {
        return mode == Mode.AUTO ? "auto" : "manual";
    }

    private record ShulkerRecord(KitSignature signature, String name, List<ItemStack> layout, int count) {
    }
}
