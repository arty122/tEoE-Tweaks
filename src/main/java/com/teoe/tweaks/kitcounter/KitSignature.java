package com.teoe.tweaks.kitcounter;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * Identity of a kit: the multiset of the stacks inside a shulker box.
 * Slot order, stack splitting, durability and anvil repair cost are ignored;
 * the shulker's own colour and name are never part of it.
 */
public final class KitSignature {
    private final Map<StackKey, Integer> totals;
    private final int hash;

    private KitSignature(Map<StackKey, Integer> totals) {
        this.totals = totals;
        this.hash = totals.hashCode();
    }

    /** Returns null when the shulker is empty. */
    public static KitSignature of(ItemContainerContents container) {
        Map<StackKey, Integer> totals = new HashMap<>();
        //? if >=26 {
        /*for (ItemStack stack : container.nonEmptyItemCopyStream().toList()) {
        *///?} else {
        for (ItemStack stack : container.nonEmptyItems()) {
        //?}
            totals.merge(new StackKey(normalize(stack)), stack.getCount(), Integer::sum);
        }
        return totals.isEmpty() ? null : new KitSignature(Map.copyOf(totals));
    }

    private static ItemStack normalize(ItemStack stack) {
        ItemStack copy = stack.copyWithCount(1);
        if (copy.isDamageableItem()) copy.setDamageValue(0);
        copy.set(DataComponents.REPAIR_COST, 0);
        return copy;
    }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof KitSignature other && hash == other.hash && totals.equals(other.totals));
    }

    @Override
    public int hashCode() {
        return hash;
    }

    private record StackKey(ItemStack stack) {
        @Override
        public boolean equals(Object o) {
            return o instanceof StackKey other && ItemStack.isSameItemSameComponents(stack, other.stack);
        }

        @Override
        public int hashCode() {
            return ItemStack.hashItemAndComponents(stack);
        }
    }
}
