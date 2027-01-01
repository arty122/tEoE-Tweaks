package com.teoe.tweaks.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.teoe.tweaks.kitcounter.KitPreviewRenderer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    // From 26.1 right after the GUI pass and not at the tail: there render() still has the GUI lightmap on
    // (useUiLightmap) and hasn't closed the frame of the feature renderer yet, both used to draw the items
    //? if >=26 {
    /*@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;endFrame()V", shift = At.Shift.AFTER))
    *///?} else {
    @Inject(method = "render", at = @At("TAIL"))
    //?}
    private void teoe$renderKitPreviews(DeltaTracker tickCounter, boolean tick, CallbackInfo ci) {
        KitPreviewRenderer.onFrameEnd((GameRenderer) (Object) this);
    }
}
