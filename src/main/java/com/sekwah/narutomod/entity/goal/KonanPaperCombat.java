package com.sekwah.narutomod.entity.goal;

import com.sekwah.narutomod.entity.MangekyoBossEntity;
import com.sekwah.narutomod.util.PaperTheatre;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

public final class KonanPaperCombat {
    static final DustParticleOptions IVORY = new DustParticleOptions(new Vector3f(.96f, .91f, .82f), .7f);
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final List<Move> ROTATION = List.of(Move.SHURIKEN, Move.BIND, Move.SPEAR, Move.DRIZZLE, Move.SEA);

    private KonanPaperCombat() {}

    public static List<Move> rotation() {
        return ROTATION;
    }

    public enum Move {
        SHURIKEN(25, 15, 23, new Spread(7, 11, 0), .19, 4.5f),
        BIND(30, 10, 27, Spread.SINGLE, 2.3, 4),
        SPEAR(35, 19, 30, Spread.SINGLE, .24, 10),
        DRIZZLE(45, 18, 34, new Spread(9, 15, 5), .25, 8),
        SEA(70, 14, 65, Spread.SINGLE, 5.5, 15);

        final int cost;
        final double range;
        final int recovery;
        final Spread spread;
        final double width;
        final float damage;

        Move(int cost, double range, int recovery, Spread spread, double width, float damage) {
            this.cost = cost;
            this.range = range;
            this.recovery = recovery;
            this.spread = spread;
            this.width = width;
            this.damage = damage;
        }

        public boolean available(double distance, boolean finalPhase, boolean usedSea) {
            return distance <= this.range && (this != SEA || finalPhase && !usedSea)
                    && (this != SPEAR || distance >= 3) && (this != DRIZZLE || distance >= 4);
        }

        boolean zone() {
            return this == SEA || this == BIND;
        }
    }

    public static Vec3 lane(Vec3 aim, Move move, int index) {
        Vec3 forward = aim.normalize();
        Vec3 side = PaperTheatre.side(forward);
        Vec3 up = side.cross(forward);
        var spread = move.spread;
        double fraction = spread.lanes() == 1 ? 0 : 2.0 * index / (spread.lanes() - 1) - 1;
        double angle = Math.toRadians(spread.fan() * fraction);
        double lift = Math.tan(Math.toRadians(spread.elevation() * (1 - Math.abs(fraction)))) * ((index & 1) == 0 ? 1 : -1);
        return forward.scale(Math.cos(angle)).add(side.scale(Math.sin(angle))).add(up.scale(lift)).normalize();
    }

    static List<PaperTheatre.Lane> trajectories(ServerLevel level, MangekyoBossEntity boss, Move move, Vec3 mark) {
        Vec3 start = boss.getEyePosition().subtract(0, .22, 0);
        Vec3 aim = mark.subtract(start);
        if (aim.lengthSqr() < .01) aim = boss.getLookAngle();
        Vec3 wingAxis = PaperTheatre.side(aim.normalize());
        var paths = new ArrayList<PaperTheatre.Lane>();
        for (int i = 0; i < move.spread.lanes(); i++) {
            int index = i - 4;
            Vec3 origin = move == Move.DRIZZLE ? start.add(wingAxis.scale(index * .37))
                    .add(0, .15 + .055 * Math.abs(index), 0) : start;
            if (!level.hasChunkAt(BlockPos.containing(origin)) || clip(level, boss, start, origin).distanceToSqr(origin) > .01) continue;
            Vec3 step = lane(aim, move, i);
            Vec3 end = clip(level, boss, origin, loadedTip(level, origin, step, move.range));
            if (origin.distanceToSqr(end) > .04) paths.add(new PaperTheatre.Lane(origin, end,
                    move == Move.DRIZZLE ? Math.abs(index) * 2 : 0));
        }
        return List.copyOf(paths);
    }

    static List<Vec3> field(MangekyoBossEntity boss, Move move, Vec3 center) {
        var tiles = new ArrayList<Vec3>();
        int extent = (int) Math.ceil(move.width / PaperTheatre.TILE);
        for (int x = -extent; x <= extent; x++) for (int z = -extent; z <= extent; z++) {
            var probe = center.add(x * PaperTheatre.TILE, 0, z * PaperTheatre.TILE);
            if (probe.distanceToSqr(center) > move.width * move.width) continue;
            Vec3 tile = markGround(boss, probe, move);
            if (tile == null || Math.abs(center.y - tile.y) > 1.3) continue;
            var edge = tile.add(0, .17, 0);
            if (clip((ServerLevel) boss.level(), boss, center.add(0, .38, 0), edge).distanceToSqr(edge) < .01) tiles.add(tile);
        }
        return List.copyOf(tiles);
    }

    private static Vec3 loadedTip(ServerLevel level, Vec3 origin, Vec3 aim, double range) {
        Vec3 nearest = origin;
        for (double d = .5; d <= range; d += .5) {
            Vec3 probe = origin.add(aim.scale(d));
            if (!level.hasChunkAt(BlockPos.containing(probe)) || !level.getWorldBorder().isWithinBounds(BlockPos.containing(probe))) break;
            nearest = probe;
        }
        return nearest;
    }

    public static boolean inside(Vec3 mark, Vec3 at, double radius) {
        Vec3 relative = at.subtract(mark);
        return Math.abs(relative.y) <= 1.65 && relative.horizontalDistanceSqr() < radius * radius;
    }

    static boolean targetable(MangekyoBossEntity boss, LivingEntity entity) {
        return entity != boss && (entity == boss.getTarget() || entity instanceof Player) && entity.isAlive()
                && !entity.isSpectator() && !entity.noPhysics && !boss.isAlliedTo(entity)
                && (!(entity instanceof Player player) || !player.isCreative());
    }

    static Vec3 clip(ServerLevel level, MangekyoBossEntity boss, Vec3 start, Vec3 end) {
        return level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss)).getLocation();
    }

    static @Nullable Vec3 markGround(MangekyoBossEntity boss, Vec3 feet, Move move) {
        if (!boss.level().hasChunkAt(BlockPos.containing(feet))) return null;
        var ground = boss.level().clip(new ClipContext(feet.add(0, .45, 0), feet.subtract(0, 2.2, 0),
                ClipContext.Block.COLLIDER, move == Move.SEA ? ClipContext.Fluid.ANY : ClipContext.Fluid.NONE, boss));
        return ground.getType() == HitResult.Type.BLOCK ? ground.getLocation() : null;
    }

    private record Spread(int lanes, double fan, double elevation) {
        private static final Spread SINGLE = new Spread(1, 0, 0);
    }

}
