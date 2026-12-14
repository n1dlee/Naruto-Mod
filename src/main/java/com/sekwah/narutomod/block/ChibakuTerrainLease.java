package com.sekwah.narutomod.block;

import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.UUID;

record ChibakuTerrainLease(UUID cast, CompoundTag original, long deadline) {
    static ChibakuTerrainLease capture(UUID cast, BlockState original, long deadline) {
        return new ChibakuTerrainLease(cast, NbtUtils.writeBlockState(original), deadline);
    }

    static @Nullable ChibakuTerrainLease read(CompoundTag tag) {
        return tag.hasUUID("Cast") && tag.contains("Original", Tag.TAG_COMPOUND)
                ? new ChibakuTerrainLease(tag.getUUID("Cast"), tag.getCompound("Original").copy(), tag.getLong("Deadline")) : null;
    }

    void write(CompoundTag tag) {
        tag.putUUID("Cast", this.cast);
        tag.put("Original", this.original.copy());
        tag.putLong("Deadline", this.deadline);
    }

    ChibakuTerrainLease release(UUID owner, long now) {
        return this.cast.equals(owner) && this.deadline > now ? new ChibakuTerrainLease(this.cast, this.original, now) : this;
    }

    boolean due(long now) {
        return now >= this.deadline;
    }

    BlockState state(HolderGetter<Block> blocks) {
        return NbtUtils.readBlockState(blocks, this.original);
    }
}
