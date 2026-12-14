package com.sekwah.narutomod.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.UUID;

public final class ChibakuTerrainBlockEntity extends BlockEntity {
    public static final int UPDATE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private @Nullable ChibakuTerrainLease lease;

    public ChibakuTerrainBlockEntity(BlockPos pos, BlockState state) {
        super(NarutoBlocks.CHIBAKU_TERRAIN_ENTITY.get(), pos, state);
    }

    public void bind(UUID owner, BlockState source, long ends) {
        this.lease = ChibakuTerrainLease.capture(owner, source, ends);
        this.setChanged();
    }

    public void release(ServerLevel server, UUID owner) {
        if (this.lease == null || !this.lease.cast().equals(owner)) return;
        this.lease = this.lease.release(owner, server.getGameTime());
        this.setChanged();
        this.restore(server);
    }

    private void restore(ServerLevel server) {
        if (this.isRemoved() || server.getBlockEntity(this.worldPosition) != this
                || !server.getBlockState(this.worldPosition).is(NarutoBlocks.CHIBAKU_TERRAIN.get())) return;
        if (!server.getEntitiesOfClass(LivingEntity.class, new AABB(this.worldPosition),
                actor -> actor.isAlive() && !actor.isSpectator()).isEmpty()) return;
        var state = this.lease == null ? Blocks.AIR.defaultBlockState() : this.lease.state(server.holderLookup(Registries.BLOCK));
        server.setBlock(this.worldPosition, state, UPDATE_FLAGS);
    }

    static void tick(Level level, BlockPos pos, BlockState state, ChibakuTerrainBlockEntity marker) {
        if (level instanceof ServerLevel server && (marker.lease == null || marker.lease.due(server.getGameTime()))) {
            marker.restore(server);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (this.lease != null) this.lease.write(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.lease = ChibakuTerrainLease.read(tag);
    }
}
