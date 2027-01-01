package com.teoe.tweaks.commands;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import meteordevelopment.meteorclient.commands.Command;
//? if >=26 {
/*import net.minecraft.client.multiplayer.ClientSuggestionProvider;
*///?} else {
import net.minecraft.commands.SharedSuggestionProvider;
//?}
import com.teoe.tweaks.kitcounter.KitCounter;

/**
 * Counts and classifies the shulker kits stored in chests. Kits are grouped by content only;
 * {@code stop} writes an HTML report with a preview, the most common name and the quantity of each kit.
 */
public class KitCounterCommand extends Command {

    public KitCounterCommand() {
        super("kitCounter", "Counts and classifies the shulker kits stored in chests.", "kc");
    }

    @Override
    //? if >=26 {
    /*public void build(LiteralArgumentBuilder<ClientSuggestionProvider> builder) {
    *///?} else {
    public void build(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
    //?}
        builder.executes(ctx -> run(() -> KitCounter.get().status()));

        builder.then(literal("start")
            .then(literal("auto").executes(ctx -> run(() -> KitCounter.get().start(KitCounter.Mode.AUTO))))
            .then(literal("manual").executes(ctx -> run(() -> KitCounter.get().start(KitCounter.Mode.MANUAL)))));

        builder.then(literal("stop").executes(ctx -> run(() -> KitCounter.get().stop())));
        builder.then(literal("pause").executes(ctx -> run(() -> KitCounter.get().pause())));
        builder.then(literal("resume").executes(ctx -> run(() -> KitCounter.get().resume())));

        builder.then(literal("exclude")
            .then(literal("list").executes(ctx -> run(() -> KitCounter.get().excludeList())))
            .then(literal("start").executes(ctx -> run(() -> KitCounter.get().excludeStart())))
            .then(literal("stop").executes(ctx -> run(() -> KitCounter.get().excludeStop()))));
    }

    private int run(Runnable action) {
        action.run();
        return SINGLE_SUCCESS;
    }
}
