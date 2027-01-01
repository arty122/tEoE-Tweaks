package com.teoe.tweaks.kitcounter;

//? if >=26.2 {
/*import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
*///?}
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import net.minecraft.client.Minecraft;
//? if >=26 {
/*import net.minecraft.client.gui.GuiGraphicsExtractor;
*///?} else {
import net.minecraft.client.gui.GuiGraphics;
//?}
import net.minecraft.client.gui.render.GuiRenderer;
//? if >=26 {
/*import net.minecraft.client.renderer.state.gui.GuiRenderState;
*///?} else {
import net.minecraft.client.gui.render.state.GuiRenderState;
//?}
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderPipelines;
//? if <26.2
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
//? if >=26.2
//import org.joml.Vector4f;
import com.teoe.tweaks.TeoeTweaks;
import com.teoe.tweaks.mixin.accessor.GameRendererAccessor;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Draws a shulker's 27 slots with the vanilla GUI renderer into an offscreen framebuffer
 * and reads the pixels back as a PNG. One preview per frame, driven from
 * {@link GameRenderer#render} after the GUI pass, so the player never sees it.
 */
public final class KitPreviewRenderer {
    /** Panel size in GUI units: shulker_box.png top rim, 3 slot rows, bottom rim. */
    public static final int WIDTH = 176;
    public static final int HEIGHT = 68;

    private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/gui/container/shulker_box.png");
    private static final Deque<Job> QUEUE = new ArrayDeque<>();

    /** Non-null while a preview is being drawn; GuiRendererMixin redirects the GUI pass here. */
    public static RenderTarget target;

    private static TextureTarget framebuffer;
    private static int pendingReadbacks;

    private KitPreviewRenderer() {
    }

    /** Must be called on the render thread. The future completes with PNG bytes. */
    public static CompletableFuture<byte[]> request(List<ItemStack> slots) {
        CompletableFuture<byte[]> future = new CompletableFuture<>();
        QUEUE.add(new Job(slots, future));
        return future;
    }

    public static void onFrameEnd(GameRenderer gameRenderer) {
        if (QUEUE.isEmpty()) {
            if (framebuffer != null && pendingReadbacks == 0) {
                framebuffer.destroyBuffers();
                framebuffer = null;
            }
            return;
        }

        Job job = QUEUE.poll();
        try {
            render(gameRenderer, job);
        } catch (Throwable t) {
            target = null;
            TeoeTweaks.LOG.error("KitCounter: preview rendering failed", t);
            job.future.completeExceptionally(t);
        }
    }

    private static void render(GameRenderer gameRenderer, Job job) {
        Minecraft mc = Minecraft.getInstance();
        Window window = mc.getWindow();
        int fbWidth = window.getWidth();
        int fbHeight = window.getHeight();

        if (framebuffer == null) {
            //? if >=26.2 {
            /*framebuffer = new TextureTarget("KitPreview", fbWidth, fbHeight, true, GpuFormat.RGBA8_UNORM);
            *///?} else {
            framebuffer = new TextureTarget("KitPreview", fbWidth, fbHeight, true);
            //?}
        } else if (framebuffer.width != fbWidth || framebuffer.height != fbHeight) {
            framebuffer.resize(fbWidth, fbHeight);
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        //? if >=26.2 {
        /*// The depth buffer is reversed from 26.2: the far plane is 0
        encoder.clearColorAndDepthTextures(framebuffer.getColorTexture(), new Vector4f(0), framebuffer.getDepthTexture(), 0.0);
        *///?} else {
        encoder.clearColorAndDepthTextures(framebuffer.getColorTexture(), 0, framebuffer.getDepthTexture(), 1.0);
        //?}

        GameRendererAccessor accessor = (GameRendererAccessor) gameRenderer;
        //? if >=26.2 {
        /*GuiRenderState state = gameRenderer.gameRenderState().guiRenderState;
        *///?} else if >=26 {
        /*GuiRenderState state = gameRenderer.getGameRenderState().guiRenderState;
        *///?} else {
        GuiRenderState state = accessor.teoe$getGuiState();
        //?}
        GuiRenderer guiRenderer = accessor.teoe$getGuiRenderer();

        state.reset();
        //? if >=26 {
        /*drawPanel(new GuiGraphicsExtractor(mc, state, 0, 0), job.slots, mc);
        *///?} else {
        drawPanel(new GuiGraphics(mc, state, 0, 0), job.slots, mc);
        //?}

        target = framebuffer;
        try {
            //? if >=26.2 {
            /*guiRenderer.render();
            *///?} else {
            guiRenderer.render(accessor.teoe$getFogRenderer().getBuffer(FogRenderer.FogMode.NONE));
            //?}
            //? if >=26 {
            /*guiRenderer.endFrame();
            *///?} else {
            guiRenderer.incrementFrameNumber();
            //?}
        } finally {
            target = null;
        }

        int scale = window.getGuiScale();
        readBack(encoder, Math.min(WIDTH * scale, fbWidth), Math.min(HEIGHT * scale, fbHeight), job.future);
    }

    //? if >=26 {
    /*private static void drawPanel(GuiGraphicsExtractor context, List<ItemStack> slots, Minecraft mc) {
    *///?} else {
    private static void drawPanel(GuiGraphics context, List<ItemStack> slots, Minecraft mc) {
    //?}
        context.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, 0, 0, 0, 0, WIDTH, 7, 256, 256);
        context.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, 0, 7, 0, 17, WIDTH, 54, 256, 256);
        context.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, 0, 61, 0, 160, WIDTH, 7, 256, 256);

        for (int i = 0; i < slots.size() && i < 27; i++) {
            ItemStack stack = slots.get(i);
            if (stack.isEmpty()) continue;
            int x = 8 + (i % 9) * 18;
            int y = 8 + (i / 9) * 18;
            //? if >=26 {
            /*context.item(stack, x, y);
            context.itemDecorations(mc.font, stack, x, y);
            *///?} else {
            context.renderItem(stack, x, y);
            context.renderItemDecorations(mc.font, stack, x, y);
            //?}
        }
    }

    /** Same readback as Screenshot, but keeps alpha and crops to the panel. */
    private static void readBack(CommandEncoder encoder, int width, int height, CompletableFuture<byte[]> future) {
        GpuTexture texture = framebuffer.getColorTexture();
        int texWidth = texture.getWidth(0);
        int texHeight = texture.getHeight(0);
        //? if >=26.2 {
        /*int pixelSize = texture.getFormat().blockSize();
        *///?} else {
        int pixelSize = texture.getFormat().pixelSize();
        //?}

        GpuBuffer buffer = RenderSystem.getDevice().createBuffer(() -> "KitPreview readback",
            GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, (long) texWidth * texHeight * pixelSize);

        pendingReadbacks++;
        encoder.copyTextureToBuffer(texture, buffer, 0, () -> {
            //? if >=26.2 {
            /*try (GpuBufferSlice.MappedView view = buffer.map(true, false)) {
            *///?} else {
            try (GpuBuffer.MappedView view = encoder.mapBuffer(buffer, true, false)) {
            //?}
                ByteBuffer data = view.data();
                BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < height; y++) {
                    int row = texHeight - 1 - y; // GL rows are bottom-up
                    for (int x = 0; x < width; x++) {
                        image.setRGB(x, y, abgrToArgb(data.getInt((x + row * texWidth) * pixelSize)));
                    }
                }
                future.complete(encodePng(image));
            } catch (Throwable t) {
                TeoeTweaks.LOG.error("KitCounter: preview readback failed", t);
                future.completeExceptionally(t);
            } finally {
                buffer.close();
                pendingReadbacks--;
            }
        }, 0);
    }

    private static int abgrToArgb(int abgr) {
        return (abgr & 0xFF00FF00) | ((abgr & 0xFF) << 16) | ((abgr >>> 16) & 0xFF);
    }

    private static byte[] encodePng(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    /** Fails queued previews, e.g. when leaving the world. */
    public static void cancelAll() {
        Job job;
        while ((job = QUEUE.poll()) != null) job.future.cancel(false);
    }

    private record Job(List<ItemStack> slots, CompletableFuture<byte[]> future) {
    }
}
