package com.sekwah.narutomod.entity.jutsuprojectile;

import com.sekwah.narutomod.NarutoMod;
import com.sekwah.narutomod.block.ChibakuTerrainBlockEntity;
import com.sekwah.narutomod.block.NarutoBlocks;
import com.sekwah.narutomod.util.ChibakuFormation;
import com.sekwah.narutomod.util.ChibakuFormation.Source;
import com.sekwah.narutomod.util.Faction;
import com.sekwah.narutomod.util.JutsuAim;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.ForgeEventFactory;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

final class ChibakuWorld {
    private static final TagKey<Block> TERRAIN = TagKey.create(Registries.BLOCK, new ResourceLocation(NarutoMod.MOD_ID, "chibaku_terrain"));
    private static final double GOLDEN = Math.PI * (3 - Math.sqrt(5));

    private ChibakuWorld() {
    }

    static List<LivingEntity> pullCandidates(ServerLevel level, LivingEntity caster, ChibakuTenseiEntity core) {
        Vec3 center = core.position();
        Vec3 anchor = core.anchor();
        double reach = core.pullRadius(0);
        var bounds = new AABB(center.x - reach, anchor.y - 4, center.z - reach,
                center.x + reach, Math.max(center.y + core.size(0) + 2, anchor.y + 2), center.z + reach);
        var candidates = level.getEntitiesOfClass(LivingEntity.class, bounds, other -> target(level, caster, other));
        candidates.sort(Comparator.comparingDouble(entity -> entity.distanceToSqr(anchor)));
        return candidates;
    }

    static @Nullable Vec3 origin(Player owner) {
        if (!(owner.level() instanceof ServerLevel level) || !owner.isAlive() || owner.isSpectator() || owner.noPhysics) {
            return null;
        }
        Vec3 start = owner.position().add(0, ChibakuFormation.ORIGIN_LIFT, 0);
        Vec3 top = owner.position().add(0, ChibakuFormation.PLAYER_HEIGHT, 0);
        if (!level.mayInteract(owner, BlockPos.containing(start)) || !clearColumn(level, start, top)
                || !clearShell(level, top, ChibakuFormation.PLAYER.shellRadius())) {
            return null;
        }
        return start;
    }

    static boolean clearColumn(ServerLevel level, Vec3 from, Vec3 to) {
        AABB column = new AABB(from, to).inflate(.41);
        return loaded(level, column) && level.getWorldBorder().isWithinBounds(column)
                && !level.getBlockCollisions(null, column).iterator().hasNext();
    }

    static boolean canFormAbove(ServerLevel level, Vec3 origin) {
        var profile = ChibakuFormation.NPC;
        double apex = origin.y - 3 + profile.rise().height();
        if (apex + profile.shellRadius() >= level.getMaxBuildHeight()) return false;
        var top = new Vec3(origin.x, apex, origin.z);
        return clearColumn(level, origin, top) && clearShell(level, top, profile.shellRadius());
    }

    static boolean clearShell(ServerLevel level, Vec3 top, double radius) {
        AABB box = new AABB(top, top).inflate(radius);
        return loaded(level, box) && level.getWorldBorder().isWithinBounds(box)
                && !level.getBlockCollisions(null, box).iterator().hasNext();
    }

    static List<BlockPos> surface(ServerLevel level, Vec3 anchor, double reach) {
        var used = new HashSet<BlockPos>();
        var result = new ArrayList<BlockPos>();
        int attempts = ChibakuFormation.MAX_SOURCES * 3;
        for (int i = 0; i < attempts; i++) {
            double theta = i * GOLDEN;
            int sample = i % 3 * ChibakuFormation.MAX_SOURCES + i / 3;
            double distance = 1.7 + (reach - 1.7) * Math.pow(sample / (double) attempts, 1.16);
            BlockPos column = BlockPos.containing(anchor.add(Math.cos(theta) * distance, 0, Math.sin(theta) * distance));
            if (!level.hasChunkAt(column) || !level.getWorldBorder().isWithinBounds(column)) {
                continue;
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()) - 1;
            var source = new BlockPos(column.getX(), y, column.getZ());
            if (Math.abs(y + 1 - anchor.y) <= 13 && used.add(source) && eligible(level, source)) result.add(source);
        }
        return List.copyOf(result);
    }

    static @Nullable Source lift(ServerLevel level, ChibakuTenseiEntity core, LivingEntity caster, BlockPos pos) {
        if (!eligible(level, pos)) return null;
        if (!core.visible(level, Vec3.atCenterOf(pos).add(0, .54, 0), core.position())) return null;
        var state = level.getBlockState(pos);
        boolean visualOnly = !(caster instanceof Player) && !ForgeEventFactory.getMobGriefingEvent(level, caster);
        if (!visualOnly && !allowed(level, caster, pos)) return null;
        if (level.getBlockState(pos) != state || !eligible(level, pos)) return null;
        int color = state.getMapColor(level, pos).col;
        if (!visualOnly && !reserve(level, pos, state, core)) return null;
        return new Source(pos, color, Block.getId(state), core.elapsed(), !visualOnly);
    }

    private static boolean eligible(ServerLevel level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !level.hasChunksAt(pos.offset(-1, 0, -1), pos.offset(1, 1, 1))) return false;
        var state = level.getBlockState(pos);
        if (!state.is(TERRAIN) || state.hasBlockEntity() || !state.getFluidState().isEmpty()
                || !level.getBlockState(pos.above()).isAir()) return false;
        for (Direction side : Direction.values()) {
            if (!level.getFluidState(pos.relative(side)).isEmpty()) return false;
        }
        return true;
    }

    private static boolean allowed(ServerLevel level, LivingEntity owner, BlockPos pos) {
        if (owner instanceof ServerPlayer player) {
            return level.mayInteract(player, pos) && ForgeHooks.onBlockBreakEvent(level, player.gameMode.getGameModeForPlayer(), player, pos) >= 0;
        }
        return ForgeHooks.canEntityDestroy(level, pos, owner);
    }

    private static boolean reserve(ServerLevel level, BlockPos pos, BlockState original, ChibakuTenseiEntity core) {
        var marker = NarutoBlocks.CHIBAKU_TERRAIN.get().defaultBlockState();
        int flags = ChibakuTerrainBlockEntity.UPDATE_FLAGS;
        if (!level.setBlock(pos, marker, flags)) return false;
        if (level.getBlockEntity(pos) instanceof ChibakuTerrainBlockEntity lease) {
            lease.bind(core.getUUID(), original, level.getGameTime() + ChibakuFormation.LEASE_TICKS);
            return true;
        }
        if (level.getBlockState(pos) == marker) level.setBlock(pos, original, flags);
        return false;
    }

    static void restore(ServerLevel level, ChibakuTenseiEntity core) {
        for (var source : core.sources()) {
            if (source.displaced() && level.hasChunkAt(source.origin())
                    && level.getBlockEntity(source.origin()) instanceof ChibakuTerrainBlockEntity marker) {
                marker.release(level, core.getUUID());
            }
        }
    }

    static boolean target(ServerLevel level, LivingEntity owner, LivingEntity target) {
        if (owner instanceof Player caster) {
            return JutsuAim.attackable(caster, target)
                    && (!(target instanceof Player) || level.getServer().isPvpAllowed())
                    && level.mayInteract(caster, target.blockPosition());
        }
        return target != owner && target.isAlive() && !target.isSpectator() && !target.noPhysics
                && !owner.isAlliedTo(target) && !Faction.sameSide(owner, target);
    }

    static boolean loaded(ServerLevel level, Vec3 from, Vec3 to) {
        return loaded(level, new AABB(from, to));
    }

    private static boolean loaded(ServerLevel level, AABB box) {
        var min = BlockPos.containing(box.minX, box.minY, box.minZ);
        var max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
        return !level.isOutsideBuildHeight(min) && !level.isOutsideBuildHeight(max) && level.hasChunksAt(min, max);
    }
}
