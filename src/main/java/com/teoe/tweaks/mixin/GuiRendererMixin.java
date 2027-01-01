package com.teoe.tweaks.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.teoe.tweaks.kitcounter.KitPreviewRenderer;

@Mixin(GuiRenderer.class)
public class GuiRendererMixin {
    //? if >=26.2 {
    /*@ModifyExpressionValue(method = "draw", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;mainRenderTarget()Lcom/mojang/blaze3d/pipeline/RenderTarget;"))
    *///?} else {
    @ModifyExpressionValue(method = "draw", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getMainRenderTarget()Lcom/mojang/blaze3d/pipeline/RenderTarget;"))
    //?}
    private RenderTarget teoe$redirectKitPreviewTarget(RenderTarget original) {
        return KitPreviewRenderer.target != null ? KitPreviewRenderer.target : original;
    }
}
