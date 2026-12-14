package com.sekwah.narutomod.entity.goal;

import com.sekwah.narutomod.NarutoMod;
import com.sekwah.narutomod.entity.MangekyoBossEntity;
import com.sekwah.narutomod.entity.goal.KonanPaperCombat.Move;
import com.sekwah.narutomod.network.PacketHandler;
import com.sekwah.narutomod.network.s2c.KonanPaperPacket;
import com.sekwah.narutomod.network.s2c.KonanPaperPacket.Stage;
import com.sekwah.narutomod.util.JutsuAim;
import com.sekwah.narutomod.util.PaperTheatre;
import com.sekwah.narutomod.util.PaperTheatre.Beat;
import com.sekwah.narutomod.util.PaperTheatre.Lane;
import com.sekwah.narutomod.util.WaterDragonFlight;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NarutoMod.MOD_ID)
public final class KonanPaperTimeline {
    private static final Map<ServerLevel, List<Active>> RUNNING = new WeakHashMap<>();
    private static int sequence;

    private KonanPaperTimeline() {}

    record Cast(int id, Move move, Vec3 mark, Vec3 axis, List<Vec3> tiles) {
        Stage stage(int subject, Vec3 at) { return new Stage(subject, at, this.axis, (float) this.move.width); }
    }

    static @Nullable Cast plan(MangekyoBossEntity boss, Move move, Vec3 target) {
        Vec3 mark = move.zone() ? KonanPaperCombat.markGround(boss, target, move) : target;
        if (mark == null) return null;
        List<Vec3> tiles = move.zone() ? KonanPaperCombat.field(boss, move, mark) : List.of();
        if (move.zone() && tiles.isEmpty()) return null;
        Vec3 axis = PaperTheatre.flat(mark.subtract(boss.position()));
        return new Cast(++sequence, move, mark, axis, tiles);
    }

    static void warn(MangekyoBossEntity boss, Cast cast) {
        Beat beat = switch (cast.move) {
            case SHURIKEN -> Beat.FOLD;
            case SPEAR -> Beat.SPEAR_FOLD;
            case DRIZZLE -> Beat.RAIN_FOLD;
            case BIND -> Beat.BIND_WARN;
            case SEA -> Beat.SEA_WARN;
        };
        if (boss.level() instanceof ServerLevel level) {
            Vec3 center = cast.move.zone() ? cast.mark : boss.getEyePosition();
            send(level, cast, beat, cast.stage(boss.getId(), center), List.of());
        }
    }

    static void cancel(MangekyoBossEntity boss, Cast cast) {
        if (boss.level() instanceof ServerLevel level) send(level, cast, Beat.CANCEL, cast.stage(boss.getId(), cast.mark), List.of());
    }

    static boolean release(MangekyoBossEntity boss, Cast cast) {
        if (!(boss.level() instanceof ServerLevel level) || !level.hasChunkAt(BlockPos.containing(cast.mark))) return false;
        Beat beat = switch (cast.move) {
            case SHURIKEN -> Beat.STAR;
            case SPEAR -> Beat.LANCE;
            case DRIZZLE -> Beat.RAIN;
            case BIND -> Beat.BIND;
            case SEA -> Beat.SEA;
        };
        List<Lane> paths = beat.flies() ? KonanPaperCombat.trajectories(level, boss, cast.move, cast.mark) : List.of();
        if (beat.flies() && paths.isEmpty()) return false;
        var active = new Active(boss, cast, beat, paths, level.getGameTime());
        RUNNING.computeIfAbsent(level, key -> new ArrayList<>()).add(active);
        if (beat == Beat.RAIN) boss.setCastPose(MangekyoBossEntity.CastPose.PAPER_WINGS);
        send(level, cast, beat, cast.stage(boss.getId(), cast.move.zone() ? cast.mark : boss.getEyePosition()), paths);
        level.playSound(null, boss.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.HOSTILE,
                beat == Beat.SEA ? 1.15f : .92f, beat == Beat.SEA ? .64f : 1.18f);
        return true;
    }

    @SubscribeEvent
    public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        var casts = RUNNING.get(level);
        if (casts == null) return;
        casts.removeIf(cast -> {
            if (cast.advance(level)) return false;
            cast.finish();
            return true;
        });
        if (casts.isEmpty()) RUNNING.remove(level);
    }

    private static void send(ServerLevel level, Cast cast, Beat beat, Stage stage, List<Lane> paths) {
        boolean field = beat == Beat.BIND || beat == Beat.SEA || beat == Beat.BIND_WARN || beat == Beat.SEA_WARN;
        var packet = new KonanPaperPacket(level.dimension().location(), cast.id, level.getGameTime(), beat, stage,
                paths, field ? cast.tiles : List.of());
        PacketHandler.sendNear(packet, level, stage.center(), 60);
    }

    private static final class Active {
        private final MangekyoBossEntity boss;
        private final Cast cast;
        private final Beat beat;
        private final List<Lane> paths;
        private final long start;
        private final BitSet spent = new BitSet(PaperTheatre.MAX_LANES);
        private final Set<UUID> wounded = new HashSet<>();

        private Active(MangekyoBossEntity boss, Cast cast, Beat beat, List<Lane> paths, long start) {
            this.boss = boss;
            this.cast = cast;
            this.beat = beat;
            this.paths = paths;
            this.start = start;
        }

        boolean advance(ServerLevel level) {
            if (this.boss.isRemoved() || !this.boss.isAlive()) {
                cancel(this.boss, this.cast);
                return false;
            }
            int age = (int) (level.getGameTime() - this.start);
            if (age <= 0) return true;
            if (this.beat == Beat.RAIN && age <= 8) floatBriefly(this.boss);
            if (this.beat.flies()) this.flight(level, age);
            else if (this.beat == Beat.BIND && age == 5) this.pulse(level, 0);
            else if (this.beat == Beat.SEA && age >= PaperTheatre.SEA_FIRST && age <= PaperTheatre.seaIgnition(3)
                    && (age - PaperTheatre.SEA_FIRST) % PaperTheatre.SEA_INTERVAL == 0) {
                this.pulse(level, (age - PaperTheatre.SEA_FIRST) / PaperTheatre.SEA_INTERVAL);
            }
            return age < this.beat.duration() && (!this.beat.flies() || this.spent.cardinality() < this.paths.size());
        }

        private void finish() {
            if (this.beat == Beat.RAIN && this.boss.getCastPose() == MangekyoBossEntity.CastPose.PAPER_WINGS) {
                this.boss.setCastPose(MangekyoBossEntity.CastPose.NONE);
            }
        }

        private void flight(ServerLevel level, int age) {
            for (int i = 0; i < this.paths.size(); i++) {
                Lane lane = this.paths.get(i);
                if (this.spent.get(i) || age <= lane.delay()) continue;
                Vec3 from = lane.at(this.beat, age - 1);
                Vec3 next = lane.at(this.beat, age);
                if (!level.hasChunkAt(BlockPos.containing(next))) {
                    this.impact(level, i, from);
                    continue;
                }
                Vec3 stop = KonanPaperCombat.clip(level, this.boss, from, next);
                if (this.hitLane(level, new Segment(i, from, stop))) continue;
                if (stop.distanceToSqr(next) > .0001 || lane.progress(this.beat, age) >= 1) this.impact(level, i, stop);
            }
        }

        private boolean hitLane(ServerLevel level, Segment segment) {
            double width = this.cast.move.width;
            var candidates = level.getEntitiesOfClass(LivingEntity.class, new AABB(segment.from, segment.to).inflate(width),
                    entity -> KonanPaperCombat.targetable(this.boss, entity));
            var hits = candidates.stream().map(target -> new Contact(target, WaterDragonFlight.sweep(
                            segment.from, segment.to, target.getBoundingBox(), width)))
                    .filter(hit -> hit.point != null)
                    .sorted(Comparator.comparingDouble(hit -> hit.point.fraction())).toList();
            for (var hit : hits) {
                Vec3 at = hit.point.center();
                Vec3 body = JutsuAim.center(hit.target);
                if (KonanPaperCombat.clip(level, this.boss, at, body).distanceToSqr(body) > .01) continue;
                if (this.wounded.add(hit.target.getUUID())) {
                    hit.target.hurt(this.boss.damageSources().mobAttack(this.boss), this.cast.move.damage);
                    if (this.beat == Beat.LANCE) send(level, this.cast, Beat.BURST, this.cast.stage(-1, at), List.of());
                }
                if (this.beat != Beat.LANCE) {
                    this.impact(level, segment.index, at);
                    return true;
                }
            }
            return false;
        }

        private void impact(ServerLevel level, int lane, Vec3 at) {
            this.spent.set(lane);
            send(level, this.cast, Beat.BURST, this.cast.stage(lane, at), List.of());
        }

        private void pulse(ServerLevel level, int section) {
            double width = this.cast.move.width;
            var center = this.cast.mark;
            if (this.beat == Beat.SEA) level.playSound(null, BlockPos.containing(center), SoundEvents.GENERIC_EXPLODE,
                    SoundSource.HOSTILE, .85f, 1.06f + section * .07f);
            for (var target : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(width, 2, width),
                    entity -> KonanPaperCombat.targetable(this.boss, entity))) this.touch(level, target, section);
        }

        private void touch(ServerLevel level, LivingEntity target, int section) {
            Vec3 feet = target.position();
            double width = this.cast.move.width;
            if (this.wounded.contains(target.getUUID()) || !KonanPaperCombat.inside(this.cast.mark, feet, width)) return;
            Vec3 tile = this.cast.tiles.stream().min(Comparator.comparingDouble(at -> at.distanceToSqr(feet))).orElse(this.cast.mark);
            if (tile.subtract(feet).horizontalDistanceSqr() > PaperTheatre.TILE * PaperTheatre.TILE * .62) return;
            if (this.beat == Beat.SEA && PaperTheatre.seaBeat(this.cast.mark, tile, this.cast.axis, width) != section) return;
            Vec3 body = JutsuAim.center(target);
            if (KonanPaperCombat.clip(level, this.boss, tile.add(0, .25, 0), body).distanceToSqr(body) > .01) return;
            this.wounded.add(target.getUUID());
            if (target.hurt(this.boss.damageSources().mobAttack(this.boss), this.cast.move.damage) && this.beat == Beat.BIND) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, PaperTheatre.WRAP_TICKS, 1, false, false));
                send(level, this.cast, Beat.WRAP, this.cast.stage(target.getId(), feet), List.of());
            }
        }
    }

    static void floatBriefly(MangekyoBossEntity boss) {
        double vertical = boss.getDeltaMovement().y;
        double lift = Math.max(vertical, .080);
        if (boss.level().noCollision(boss, boss.getBoundingBox().move(0, lift + .035, 0))) {
            boss.setDeltaMovement(0, lift, 0);
        }
    }

    private record Contact(LivingEntity target, WaterDragonFlight.Contact point) {}
    private record Segment(int index, Vec3 from, Vec3 to) {}
}
