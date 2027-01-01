package com.teoe.tweaks.modules;

import com.teoe.map.api.ChunkArea;
import com.teoe.map.api.MapDimension;
import com.teoe.map.api.PinApi;
import com.teoe.map.api.TeoeMapApi;

import meteordevelopment.meteorclient.events.world.ChunkDataEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import com.teoe.tweaks.TeoeTweaks;
import com.teoe.tweaks.teoe.TeoePlugin;
import com.teoe.tweaks.util.Chunks;

/**
 * Marks every Nether chunk containing a nether portal with a tEoE Map pin. Overworld portals are ignored.
 * The pins are saved by tEoE Map across sessions, so a chunk that already has one of our pins is skipped.
 * Requires tEoE Map 3.0.0+: the module is only registered when it is loaded.
 */
public class NetherPortalPinner extends Module {
    // assets/teoe_tweaks/textures/pin/nether_portal.png
    private static final String PORTAL_ICON = "teoe_tweaks:textures/pin/nether_portal.png";

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Boolean> chatNotification = sgGeneral.add(new BoolSetting.Builder()
            .name("chat-notification")
            .description("Also notifies the pinned portals in chat.")
            .defaultValue(false)
            .build());

    private TeoeMapApi api = null;

    public NetherPortalPinner() {
        super(TeoeTweaks.CATEGORY, "NetherPortalPinner", "Adds a tEoE Map pin in every Nether chunk that contains a nether portal.");
    }

    @Override
    public void onActivate() {
        api = TeoePlugin.api();
        if (api == null) {
            error("tEoE Map is not initialized, disabling.");
            toggle();
        }
    }

    @Override
    public void onDeactivate() {
        api = null;
    }

    @EventHandler
    private void onChunkData(ChunkDataEvent event) {
        if (mc.level == null || mc.player == null || api == null) return;
        if (mc.level.dimension() != Level.NETHER) return;

        BlockPos portal = findPortal(event.chunk());
        if (portal == null) return;

        ChunkPos pos = event.chunk().getPos();
        // Before loaded() the pins read from disk may be missing: wait for them so the chunk isn't pinned twice
        api.pins().loaded().thenRun(() -> pin(pos, portal));
    }

    // The first nether portal block of the chunk, or null. Sections without portals are skipped from their palette.
    private BlockPos findPortal(LevelChunk chunk) {
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(state -> state.is(Blocks.NETHER_PORTAL))) continue;

            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        if (!section.getBlockState(x, y, z).is(Blocks.NETHER_PORTAL)) continue;
                        return new BlockPos(chunk.getPos().getMinBlockX() + x, chunk.getSectionYFromSectionIndex(i) * 16 + y,
                                chunk.getPos().getMinBlockZ() + z);
                    }
                }
            }
        }
        return null;
    }

    private void pin(ChunkPos pos, BlockPos portal) {
        if (api == null) return; // disabled while waiting for the pins

        PinApi pins = api.pins();
        MapDimension dim = MapDimension.NETHER;
        try {
            if (pins.in(dim, ChunkArea.around(Chunks.x(pos), Chunks.z(pos), 0)).stream().anyMatch(pins::isMine)) return;
            pins.add(dim, portal.getX(), portal.getZ(), PORTAL_ICON, "Nether portal", 128);
        } catch (IllegalStateException | IllegalArgumentException e) {
            warning("Failed to add the tEoE Map pin: %s", e.getMessage());
            return;
        }
        if (chatNotification.get()) info("Nether portal pinned at (highlight)%d, %d(default).", portal.getX(), portal.getZ());
    }
}
