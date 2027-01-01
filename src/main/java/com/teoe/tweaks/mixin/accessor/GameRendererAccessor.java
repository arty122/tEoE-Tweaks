package com.teoe.tweaks.mixin.accessor;

import net.minecraft.client.gui.render.GuiRenderer;
//? if <26
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.renderer.GameRenderer;
//? if <26.2
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
    @Accessor("guiRenderer")
    GuiRenderer teoe$getGuiRenderer();

    // From 26.1 it is in the public GameRenderState
    //? if <26 {
    @Accessor("guiRenderState")
    GuiRenderState teoe$getGuiState();
    //?}

    //? if <26.2 {
    @Accessor("fogRenderer")
    FogRenderer teoe$getFogRenderer();
    //?}
}
