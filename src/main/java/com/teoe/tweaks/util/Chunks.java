package com.teoe.tweaks.util;

import net.minecraft.world.level.ChunkPos;

/** ChunkPos across Minecraft versions: from 26.1 it is a record, with pack/unpack instead of toLong/asLong. */
public final class Chunks {
    private Chunks() {
    }

    public static int x(ChunkPos pos) {
        //? if >=26 {
        /*return pos.x();
        *///?} else {
        return pos.x;
        //?}
    }

    public static int z(ChunkPos pos) {
        //? if >=26 {
        /*return pos.z();
        *///?} else {
        return pos.z;
        //?}
    }

    public static long key(ChunkPos pos) {
        return key(x(pos), z(pos));
    }

    public static long key(int x, int z) {
        //? if >=26 {
        /*return ChunkPos.pack(x, z);
        *///?} else {
        return ChunkPos.asLong(x, z);
        //?}
    }

    public static ChunkPos fromKey(long key) {
        //? if >=26 {
        /*return ChunkPos.unpack(key);
        *///?} else {
        return new ChunkPos(key);
        //?}
    }
}
