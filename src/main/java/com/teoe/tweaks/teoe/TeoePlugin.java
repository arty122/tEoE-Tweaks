package com.teoe.tweaks.teoe;

import com.teoe.map.api.TeoeMapApi;
import com.teoe.map.api.TeoeMapPlugin;

/**
 * Entrypoint "teoe_map": called by tEoE Map once, on the main thread, at the end of its initialization.
 * Only touch this class (and anything importing com.teoe.map.api) after checking
 * FabricLoader.getInstance().isModLoaded("teoe_map"): without tEoE Map it fails with NoClassDefFoundError.
 */
public class TeoePlugin implements TeoeMapPlugin {
    private static TeoeMapApi api;

    @Override
    public void onInitialize(TeoeMapApi api) {
        TeoePlugin.api = api;
    }

    /** The API bound to this mod id ("teoe_tweaks"), or null before tEoE Map has finished initializing. */
    public static TeoeMapApi api() {
        return api;
    }
}
