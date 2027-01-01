package com.teoe.tweaks.modules;

import java.io.BufferedWriter;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.teoe.map.api.ChunkClassified;
import com.teoe.map.api.ChunkState;
import com.teoe.map.api.CheckpointApi;
import com.teoe.map.api.MapCheckpoint;
import com.teoe.map.api.MapDimension;
import com.teoe.map.api.Subscription;
import com.teoe.map.api.TeoeMapApi;

import meteordevelopment.meteorclient.events.entity.EntityAddedEvent;
import meteordevelopment.meteorclient.events.world.ChunkDataEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.gui.GuiTheme;
import meteordevelopment.meteorclient.gui.widgets.WWidget;
import meteordevelopment.meteorclient.gui.widgets.containers.WTable;
import meteordevelopment.meteorclient.gui.widgets.pressable.WButton;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.ColorSetting;
import meteordevelopment.meteorclient.settings.EntityTypeListSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.settings.StorageBlockListSetting;
import meteordevelopment.meteorclient.settings.StringSetting;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
//? if >=26.2 {
/*import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
*///?} else {
import net.minecraft.world.entity.EntityType;
//?}
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
//? if >=26.2 {
/*import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
*///?} else {
import net.minecraft.world.level.block.entity.BlockEntityType;
//?}
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import com.teoe.tweaks.TeoeTweaks;
import com.teoe.tweaks.teoe.TeoePlugin;
import com.teoe.tweaks.util.Chunks;

/**
 * Looks for chunks with a large amount of storage blocks or storage minecarts and reports them as stashes
 * only when tEoE Map classified them as old chunks, marking each one with a tEoE Map checkpoint.
 *
 * The minecarts are entities sent after the chunk (and only within the entity tracking range), so a chunk
 * is counted scan-delay ticks after the last storage block chunk or storage minecart showed up in it.
 * tEoE Map may classify a chunk before or after that, so candidates whose saved state is still unknown
 * are kept pending until their classification event arrives or the timeout expires.
 * Stashes within group-distance chunks of each other (also through other stashes) share a single checkpoint.
 * Requires tEoE Map: the module is only registered when it is loaded.
 */
public class BetterStashFinder extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgCheckpoint = settings.createGroup("tEoE Map");
    private final SettingGroup sgWebhook = settings.createGroup("Discord Webhook");

    private final Setting<List<BlockEntityType<?>>> storageBlocks = sgGeneral.add(new StorageBlockListSetting.Builder()
            .name("storage-blocks")
            .description("The storage blocks that count towards a stash.")
            //? if >=26.2 {
            /*.defaultValue(BlockEntityTypes.CHEST, BlockEntityTypes.TRAPPED_CHEST, BlockEntityTypes.BARREL,
                    BlockEntityTypes.SHULKER_BOX, BlockEntityTypes.ENDER_CHEST)
            *///?} else {
            .defaultValue(BlockEntityType.CHEST, BlockEntityType.TRAPPED_CHEST, BlockEntityType.BARREL,
                    BlockEntityType.SHULKER_BOX, BlockEntityType.ENDER_CHEST)
            //?}
            .build());
    private final Setting<Integer> minimumStorageCount = sgGeneral.add(new IntSetting.Builder()
            .name("minimum-storage-count")
            .description("The minimum amount of storage blocks in a chunk to consider it a stash.")
            .defaultValue(15)
            .min(1)
            .sliderRange(1, 100)
            .build());
    private final Setting<Set<EntityType<?>>> storageMinecarts = sgGeneral.add(new EntityTypeListSetting.Builder()
            .name("storage-minecarts")
            .description("The storage minecarts that count towards a stash.")
            //? if >=26.2 {
            /*.defaultValue(EntityTypes.CHEST_MINECART)
            .filter(type -> type == EntityTypes.CHEST_MINECART || type == EntityTypes.HOPPER_MINECART)
            *///?} else {
            .defaultValue(EntityType.CHEST_MINECART)
            .filter(type -> type == EntityType.CHEST_MINECART || type == EntityType.HOPPER_MINECART)
            //?}
            .build());
    private final Setting<Integer> minimumMinecartCount = sgGeneral.add(new IntSetting.Builder()
            .name("minimum-minecart-count")
            .description("The minimum amount of storage minecarts in a chunk to consider it a stash.")
            .defaultValue(10)
            .min(1)
            .sliderRange(1, 100)
            .build());
    private final Setting<Integer> minimumDistance = sgGeneral.add(new IntSetting.Builder()
            .name("minimum-distance")
            .description("The minimum distance from 0, 0 for a chunk to be checked.")
            .defaultValue(0)
            .min(0)
            .sliderMax(100000)
            .build());
    private final Setting<Integer> scanDelay = sgGeneral.add(new IntSetting.Builder()
            .name("scan-delay")
            .description("Ticks to wait after a chunk or a storage minecart arrives before counting, so the minecarts sent right after the chunk are included.")
            .defaultValue(20)
            .min(1)
            .sliderRange(1, 100)
            .build());
    private final Setting<Integer> classificationTimeout = sgGeneral.add(new IntSetting.Builder()
            .name("classification-timeout")
            .description("Ticks to wait for the tEoE Map classification before discarding a candidate.")
            .defaultValue(40)
            .min(1)
            .sliderRange(1, 200)
            .build());
    private final Setting<Boolean> chatNotification = sgGeneral.add(new BoolSetting.Builder()
            .name("chat-notification")
            .description("Also notifies found stashes in chat.")
            .defaultValue(true)
            .build());

    private final Setting<Boolean> addCheckpoint = sgCheckpoint.add(new BoolSetting.Builder()
            .name("add-checkpoint")
            .description("Adds a tEoE Map checkpoint at every stash found.")
            .defaultValue(true)
            .build());
    private final Setting<SettingColor> checkpointColor = sgCheckpoint.add(new ColorSetting.Builder()
            .name("checkpoint-color")
            .description("The color of the stash checkpoints.")
            .defaultValue(new SettingColor(255, 215, 0, 255))
            .visible(addCheckpoint::get)
            .build());
    private final Setting<Boolean> groupCheckpoints = sgCheckpoint.add(new BoolSetting.Builder()
            .name("group-checkpoints")
            .description("Stashes close to each other share a single checkpoint, at the biggest one, replacing the previous ones.")
            .defaultValue(true)
            .visible(addCheckpoint::get)
            .build());
    private final Setting<Integer> groupDistance = sgCheckpoint.add(new IntSetting.Builder()
            .name("group-distance")
            .description("Stashes at most this many chunks apart (also through other stashes) are grouped.")
            .defaultValue(4)
            .min(1)
            .sliderRange(1, 32)
            .visible(() -> addCheckpoint.get() && groupCheckpoints.get())
            .build());

    private final Setting<String> webhookUrl = sgWebhook.add(new StringSetting.Builder()
            .name("webhook-url")
            .description("The Discord webhook URL used to report stashes.")
            .defaultValue("")
            .build());
    private final Setting<String> webhookMention = sgWebhook.add(new StringSetting.Builder()
            .name("mention")
            .description("Text sent with the report, e.g. @everyone or <@USER_ID>. Leave empty for none.")
            .defaultValue("")
            .build());

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private TeoeMapApi api = null;
    private Subscription classifiedSubscription = null;
    // chunks to count -> ticks left before counting, all in the server/dimension dirtyKey
    private final Map<Long, Integer> dirty = new HashMap<>();
    private String dirtyKey = null;
    private final Map<Long, PendingStash> pending = new HashMap<>();
    // server/dimension -> the stashes already reported there, by packed chunk position
    private final Map<String, Map<Long, ReportedStash>> reported = new HashMap<>();

    public BetterStashFinder() {
        super(TeoeTweaks.CATEGORY, "BetterStashFinder",
                "Finds chunks full of storage blocks or storage minecarts, only in tEoE Map old chunks, reports them to a Discord webhook and marks them with a checkpoint.");
    }

    @Override
    public WWidget getWidget(GuiTheme theme) {
        WTable table = theme.table();
        WButton test = table.add(theme.button("Send test message")).expandX().minWidth(100).widget();
        test.action = () -> {
            JsonObject embed = new JsonObject();
            embed.addProperty("title", "BetterStashFinder test");
            embed.addProperty("description", "The webhook is working.");
            embed.addProperty("color", 0xFFD700);
            sendWebhook(embed);
        };
        table.row();
        return table;
    }

    @Override
    public void onActivate() {
        api = TeoePlugin.api();
        if (api == null) {
            error("tEoE Map is not initialized, disabling.");
            toggle();
            return;
        }
        classifiedSubscription = api.chunks().onClassified(this::onClassified);
        if (webhookUrl.get().isBlank()) warning("No webhook URL set, stashes will only be notified in chat.");
    }

    @Override
    public void onDeactivate() {
        if (classifiedSubscription != null) {
            classifiedSubscription.close();
            classifiedSubscription = null;
        }
        api = null;
        dirty.clear();
        dirtyKey = null;
        pending.clear();
        reported.clear();
    }

    @EventHandler
    private void onChunkData(ChunkDataEvent event) {
        if (mc.level == null || mc.player == null || api == null) return;

        // The block storages are already there, but the storage minecarts arrive after the chunk
        if (countStorageBlocks(event.chunk(), new LinkedHashMap<>()) >= minimumStorageCount.get()) markDirty(event.chunk().getPos());
    }

    @EventHandler
    private void onEntityAdded(EntityAddedEvent event) {
        if (mc.level == null || mc.player == null || api == null) return;
        if (storageMinecarts.get().contains(event.entity.getType())) markDirty(event.entity.chunkPosition());
    }

    // Counts the chunk once nothing new has shown up in it for scan-delay ticks
    private void markDirty(ChunkPos pos) {
        if (Math.hypot(pos.getMiddleBlockX(), pos.getMiddleBlockZ()) < minimumDistance.get()) return;

        String key = currentKey();
        if (!key.equals(dirtyKey)) {
            dirty.clear();
            dirtyKey = key;
        }
        if (getReported(key).containsKey(Chunks.key(pos))) return;
        dirty.put(Chunks.key(pos), scanDelay.get());
    }

    private void scan(ChunkPos pos, String key) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        // Unloaded chunk: only its minecarts can still be counted
        LevelChunk chunk = mc.level.getChunkSource().getChunkNow(Chunks.x(pos), Chunks.z(pos));
        int blocks = chunk != null ? countStorageBlocks(chunk, counts) : 0;

        int minecarts = 0;
        AABB box = new AABB(pos.getMinBlockX(), mc.level.getMinY(), pos.getMinBlockZ(),
                pos.getMaxBlockX() + 1, mc.level.getMinY() + mc.level.getHeight(), pos.getMaxBlockZ() + 1);
        for (Entity entity : mc.level.getEntities((Entity) null, box, e -> storageMinecarts.get().contains(e.getType()))) {
            counts.merge(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath(), 1, Integer::sum);
            minecarts++;
        }
        if (blocks < minimumStorageCount.get() && minecarts < minimumMinecartCount.get()) return;

        String dimension = mc.level.dimension().identifier().toString();
        PendingStash stash = new PendingStash(key, serverName(), dimension,
                new MapDimension(dimension), pos, blocks, minecarts, counts);

        // Already classified (now or in a previous visit): the saved state is final
        ChunkState state = savedState(stash);
        if (state != null) resolve(stash, state);
        else pending.put(Chunks.key(pos), stash);
    }

    private int countStorageBlocks(LevelChunk chunk, Map<String, Integer> counts) {
        int total = 0;
        for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
            if (!storageBlocks.get().contains(blockEntity.getType())) continue;
            Identifier id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(blockEntity.getType());
            counts.merge(id != null ? id.getPath() : "unknown", 1, Integer::sum);
            total++;
        }
        return total;
    }

    // Main thread, thousands of calls per second on join: only a map lookup for chunks that aren't candidates
    private void onClassified(ChunkClassified event) {
        if (pending.isEmpty()) return;
        PendingStash stash = pending.get(Chunks.key(event.cx(), event.cz()));
        if (stash == null || !stash.mapDimension.equals(event.dim()) || !stash.key.equals(currentKey())) return;

        pending.remove(Chunks.key(stash.pos));
        // The map keeps the first classification of a chunk: prefer it over the verdict of this arrival
        ChunkState state = savedState(stash);
        resolve(stash, state != null ? state : event.verdict());
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.level == null || mc.player == null || api == null) return;

        String key = currentKey();
        if (!dirty.isEmpty()) {
            if (!key.equals(dirtyKey)) dirty.clear(); // changed server or dimension
            Iterator<Map.Entry<Long, Integer>> dirtyIt = dirty.entrySet().iterator();
            while (dirtyIt.hasNext()) {
                Map.Entry<Long, Integer> entry = dirtyIt.next();
                entry.setValue(entry.getValue() - 1);
                if (entry.getValue() > 0) continue;
                dirtyIt.remove();
                scan(Chunks.fromKey(entry.getKey()), key);
            }
        }

        Iterator<PendingStash> it = pending.values().iterator();
        while (it.hasNext()) {
            PendingStash stash = it.next();
            if (!stash.key.equals(key)) { // changed server or dimension
                it.remove();
                continue;
            }

            ChunkState state = savedState(stash);
            if (state == null) {
                if (++stash.ticksWaited >= classificationTimeout.get()) it.remove();
                continue;
            }

            it.remove();
            resolve(stash, state);
        }
    }

    // The state saved on the tEoE Map map, or null while the chunk isn't classified (or its zone isn't in memory)
    private ChunkState savedState(PendingStash stash) {
        ChunkState state = api.chunks().stateAt(stash.mapDimension, Chunks.x(stash.pos), Chunks.z(stash.pos)).orElse(ChunkState.UNKNOWN);
        return state == ChunkState.UNKNOWN ? null : state;
    }

    private void resolve(PendingStash stash, ChunkState state) {
        String chunkType = switch (state) {
            case OLD -> "Old chunk";
            case SOFT_OLD -> "Soft old chunk (recently loaded)";
            case OLD_GEN -> "Old generation chunk (pre-1.12)";
            default -> null; // NEW, UNKNOWN and states added by future tEoE Map versions
        };
        if (chunkType != null) report(stash, state, chunkType);
    }

    private void report(PendingStash stash, ChunkState state, String chunkType) {
        if (getReported(stash.key).putIfAbsent(Chunks.key(stash.pos), new ReportedStash(stash.pos, stash.blocks, stash.minecarts)) != null) return;
        saveReported(stash, state);

        int x = stash.pos.getMiddleBlockX();
        int z = stash.pos.getMiddleBlockZ();

        if (chatNotification.get()) {
            info("Stash found at (highlight)%d, %d(default): %d storage blocks, %d storage minecarts (%s).",
                    x, z, stash.blocks, stash.minecarts, chunkType);
        }
        if (addCheckpoint.get()) {
            if (groupCheckpoints.get()) {
                // Before loaded() the checkpoints read from disk may be missing and couldn't be replaced
                api.checkpoints().loaded().thenRun(() -> addGroupCheckpoint(stash));
            } else {
                addCheckpoint(stash.mapDimension, x, z, stash.blocks, stash.minecarts, 1);
            }
        }

        StringBuilder breakdown = new StringBuilder();
        for (Map.Entry<String, Integer> entry : stash.counts.entrySet()) {
            breakdown.append(entry.getKey()).append(": ").append(entry.getValue()).append('\n');
        }

        JsonArray fields = new JsonArray();
        fields.add(field("Server", stash.server, true));
        fields.add(field("Dimension", stash.dimension, true));
        fields.add(field("Chunk type", chunkType, true));
        fields.add(field("Coordinates", "X: " + x + " Z: " + z, true));
        fields.add(field("Chunk", Chunks.x(stash.pos) + ", " + Chunks.z(stash.pos), true));
        fields.add(field("Storage blocks", String.valueOf(stash.blocks), true));
        fields.add(field("Storage minecarts", String.valueOf(stash.minecarts), true));
        fields.add(field("Breakdown", breakdown.toString(), false));

        JsonObject embed = new JsonObject();
        embed.addProperty("title", "Stash found");
        embed.addProperty("color", 0xFFD700);
        embed.addProperty("timestamp", Instant.now().toString());
        embed.add("fields", fields);
        sendWebhook(embed);
    }

    private void addCheckpoint(MapDimension dim, int x, int z, int blocks, int minecarts, int stashes) {
        String name = "SE: " + minecarts + " SB: " + blocks + (stashes > 1 ? " (" + stashes + " stashes)" : "");
        try {
            api.checkpoints().add(dim, x, z, name, checkpointColor.get().getPacked());
        } catch (IllegalStateException | IllegalArgumentException e) {
            warning("Failed to add the tEoE Map checkpoint: %s", e.getMessage());
        }
    }

    // Replaces the checkpoints of the stashes grouped with this one by a single checkpoint at the biggest stash
    private void addGroupCheckpoint(PendingStash stash) {
        if (api == null || !stash.key.equals(currentKey())) return; // disabled or left while loading the checkpoints

        List<ReportedStash> group = group(stash.key, stash.pos);
        int distance = groupDistance.get();
        int blocks = 0, minecarts = 0;
        ReportedStash biggest = null;
        for (ReportedStash member : group) {
            blocks += member.blocks;
            minecarts += member.minecarts;
            if (biggest == null || member.blocks + member.minecarts > biggest.blocks + biggest.minecarts) biggest = member;
        }

        // Every checkpoint of this mod is a stash checkpoint: remove the ones of the group (even if moved by the player)
        CheckpointApi checkpoints = api.checkpoints();
        try {
            for (MapCheckpoint checkpoint : checkpoints.in(stash.mapDimension)) {
                if (!checkpoints.isMine(checkpoint)) continue;
                int cx = checkpoint.x() >> 4, cz = checkpoint.z() >> 4;
                if (group.stream().anyMatch(m -> chunkDistance(m.pos, cx, cz) <= distance)) checkpoints.remove(checkpoint.id());
            }
        } catch (IllegalStateException | IllegalArgumentException e) {
            warning("Failed to remove the old tEoE Map checkpoints: %s", e.getMessage());
            return;
        }
        addCheckpoint(stash.mapDimension, biggest.pos.getMiddleBlockX(), biggest.pos.getMiddleBlockZ(), blocks, minecarts, group.size());
    }

    // The reported stashes linked to start by steps of at most group-distance chunks, start included
    private List<ReportedStash> group(String key, ChunkPos start) {
        Map<Long, ReportedStash> all = getReported(key);
        int distance = groupDistance.get();
        List<ReportedStash> group = new ArrayList<>();
        Set<Long> visited = new HashSet<>();
        Deque<ChunkPos> queue = new ArrayDeque<>();
        queue.add(start);
        visited.add(Chunks.key(start));
        while (!queue.isEmpty()) {
            ChunkPos pos = queue.poll();
            ReportedStash member = all.get(Chunks.key(pos));
            if (member != null) group.add(member);
            for (ReportedStash other : all.values()) {
                if (chunkDistance(other.pos, Chunks.x(pos), Chunks.z(pos)) <= distance && visited.add(Chunks.key(other.pos))) queue.add(other.pos);
            }
        }
        return group;
    }

    private static int chunkDistance(ChunkPos pos, int cx, int cz) {
        return Math.max(Math.abs(Chunks.x(pos) - cx), Math.abs(Chunks.z(pos) - cz));
    }

    private void sendWebhook(JsonObject embed) {
        String url = webhookUrl.get().trim();
        if (url.isEmpty()) return;

        JsonArray embeds = new JsonArray();
        embeds.add(embed);
        JsonObject payload = new JsonObject();
        payload.addProperty("username", "BetterStashFinder");
        if (!webhookMention.get().isBlank()) payload.addProperty("content", webhookMention.get().trim());
        payload.add("embeds", embeds);

        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload.toString(), StandardCharsets.UTF_8))
                    .build();
        } catch (IllegalArgumentException e) {
            warning("Invalid webhook URL.");
            return;
        }

        HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString()).whenComplete((response, error) -> {
            if (error != null) {
                TeoeTweaks.LOG.error("BetterStashFinder webhook failed", error);
                mc.execute(() -> warning("Failed to send the webhook: %s", error.getMessage()));
            } else if (response.statusCode() >= 300) {
                TeoeTweaks.LOG.error("BetterStashFinder webhook returned {}: {}", response.statusCode(), response.body());
                mc.execute(() -> warning("Webhook returned HTTP %d.", response.statusCode()));
            }
        });
    }

    private static JsonObject field(String name, String value, boolean inline) {
        JsonObject field = new JsonObject();
        field.addProperty("name", name);
        field.addProperty("value", value == null || value.isBlank() ? "-" : value);
        field.addProperty("inline", inline);
        return field;
    }

    private String currentKey() {
        return serverName() + "/" + mc.level.dimension().identifier().toString().replaceAll("[^a-zA-Z0-9._\\-]", "_");
    }

    // The singleplayer world folder or the server address, safe to use as a folder name
    private String serverName() {
        if (mc.isLocalServer()) {
            Path worldDir = mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).getParent();
            return (worldDir != null && worldDir.getFileName() != null ? worldDir.getFileName().toString() : "singleplayer")
                    .replaceAll("[^a-zA-Z0-9._-]", "_");
        }
        return mc.getCurrentServer() != null
                ? mc.getCurrentServer().ip.replaceAll("[^a-zA-Z0-9._\\-]", "_")
                : "multiplayer";
    }

    private Path getStashFile(String key) {
        return FabricLoader.getInstance().getGameDir()
                .resolve("teoe-tweaks")
                .resolve("BetterStashFinder")
                .resolve(key)
                .resolve("stashes.csv");
    }

    // Loads the stashes already reported in this server/dimension so they aren't sent again and can be grouped
    private Map<Long, ReportedStash> getReported(String key) {
        return reported.computeIfAbsent(key, k -> {
            Map<Long, ReportedStash> stashes = new HashMap<>();
            Path file = getStashFile(k);
            if (!Files.exists(file)) return stashes;
            try {
                for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                    String[] parts = line.split(",");
                    if (parts.length < 2) continue;
                    try {
                        ChunkPos pos = new ChunkPos(Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim()));
                        // Rows of older files may lack the counts (StorageMinecarts was added last)
                        int blocks = parts.length > 5 ? Integer.parseInt(parts[5].trim()) : 0;
                        int minecarts = parts.length > 7 ? Integer.parseInt(parts[7].trim()) : 0;
                        stashes.put(Chunks.key(pos), new ReportedStash(pos, blocks, minecarts));
                    } catch (NumberFormatException ignored) { // header
                    }
                }
            } catch (Exception e) {
                error("Failed to load the reported stashes: %s", e.getMessage());
            }
            return stashes;
        });
    }

    private void saveReported(PendingStash stash, ChunkState state) {
        Path file = getStashFile(stash.key);
        try {
            Files.createDirectories(file.getParent());
            boolean newFile = !Files.exists(file);
            try (BufferedWriter bw = Files.newBufferedWriter(file, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
                if (newFile) {
                    bw.write("ChunkX,ChunkZ,X,Z,Type,StorageBlocks,Time,StorageMinecarts");
                    bw.newLine();
                }
                // StorageMinecarts goes last so the rows appended to older files keep their columns
                bw.write(Chunks.x(stash.pos) + "," + Chunks.z(stash.pos) + "," + stash.pos.getMiddleBlockX() + "," + stash.pos.getMiddleBlockZ()
                        + "," + state + "," + stash.blocks + "," + Instant.now() + "," + stash.minecarts);
                bw.newLine();
            }
        } catch (Exception e) {
            error("Failed to save the stash: %s", e.getMessage());
        }
    }

    private record ReportedStash(ChunkPos pos, int blocks, int minecarts) {
    }

    private static class PendingStash {
        final String key;
        final String server;
        final String dimension;
        final MapDimension mapDimension;
        final ChunkPos pos;
        final int blocks;
        final int minecarts;
        // storage block/minecart id path -> amount
        final Map<String, Integer> counts;
        int ticksWaited = 0;

        PendingStash(String key, String server, String dimension, MapDimension mapDimension, ChunkPos pos, int blocks,
                int minecarts, Map<String, Integer> counts) {
            this.key = key;
            this.server = server;
            this.dimension = dimension;
            this.mapDimension = mapDimension;
            this.pos = pos;
            this.blocks = blocks;
            this.minecarts = minecarts;
            this.counts = counts;
        }
    }
}
