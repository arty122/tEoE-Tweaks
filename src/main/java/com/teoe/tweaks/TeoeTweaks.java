package com.teoe.tweaks;

import com.teoe.tweaks.commands.KitCounterCommand;
import com.teoe.tweaks.modules.BetterStashFinder;
import com.teoe.tweaks.modules.NetherPortalPinner;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.commands.Commands;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TeoeTweaks extends MeteorAddon {
    public static final Logger LOG = LoggerFactory.getLogger(TeoeTweaks.class);
    //? if >=26 {
    /*public static final Category CATEGORY = new Category("tEoE Tweaks", Items.SPYGLASS::getDefaultInstance);
    *///?} else {
    public static final Category CATEGORY = new Category("tEoE Tweaks", Items.SPYGLASS.getDefaultInstance());
    //?}

    @Override
    public void onInitialize() {
        LOG.info("Initializing tEoE Tweaks");

        // Both use the tEoE Map API: without tEoE Map their classes would fail with NoClassDefFoundError
        if (FabricLoader.getInstance().isModLoaded("teoe_map")) {
            Modules.get().add(new BetterStashFinder());
            Modules.get().add(new NetherPortalPinner());
        }

        Commands.add(new KitCounterCommand());
    }

    @Override
    public void onRegisterCategories() {
        Modules.registerCategory(CATEGORY);
    }

    @Override
    public String getPackage() {
        return "com.teoe.tweaks";
    }
}
