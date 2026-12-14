package com.sekwah.narutomod.entity.jutsuprojectile;

import com.sekwah.narutomod.entity.NarutoEntities;
import com.sekwah.narutomod.events.ChibakuLanding;
import com.sekwah.narutomod.sounds.NarutoSounds;
import com.sekwah.narutomod.util.ChibakuFormation;
import com.sekwah.narutomod.util.ChibakuDebrisCodec;
import com.sekwah.narutomod.util.ChibakuFormation.Phase;
import com.sekwah.narutomod.util.ChibakuFormation.Profile;
import com.sekwah.narutomod.util.ChibakuFormation.Source;
import com.sekwah.narutomod.util.JutsuAim;
import com.sekwah.narutomod.util.ProjectileAxis;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class ChibakuTenseiEntity extends Entity {
    private static final int SHIFT = 9;
    private static final int MASK = (1 << SHIFT) - 1;
    private static final Phase[] PHASES = Phase.values();
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final EntityDataAccessor<Integer> FRAME = SynchedEntityData.defineId(ChibakuTenseiEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> NPC = SynchedEntityData.defineId(ChibakuTenseiEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<CompoundTag> SOURCES = SynchedEntityData.defineId(ChibakuTenseiEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Float> FINAL_SIZE = SynchedEntityData.defineId(ChibakuTenseiEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> ELAPSED = SynchedEntityData.defineId(ChibakuTenseiEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> GROUND_Y = SynchedEntityData.defineId(ChibakuTenseiEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> INTEGRITY = SynchedEntityData.defineId(ChibakuTenseiEntity.class, EntityDataSerializers.FLOAT);

    private @Nullable UUID owner;
    private @Nullable List<Source> cached;
    private @Nullable CompoundTag legacy;
    private double descent;
    private int missing;
    private double startY;
    private double goalY;
    private @Nullable List<BlockPos> terrain;
    private int terrainCursor;

    public ChibakuTenseiEntity(EntityType<ChibakuTenseiEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public ChibakuTenseiEntity(LivingEntity caster, Vec3 origin) {
        this(NarutoEntities.CHIBAKU_TENSEI.get(), caster.level());
        this.setPos(origin);
        this.startY = origin.y;
        this.owner = caster.getUUID();
        this.entityData.set(NPC, !(caster instanceof Player));
        double anchor = caster instanceof Player ? caster.getY() : origin.y - 3;
        this.entityData.set(GROUND_Y, (float) anchor);
        double target = anchor + this.profile().rise().height();
        this.goalY = caster instanceof Player ? target : Math.min(target,
                caster.level().getMaxBuildHeight() - this.profile().shellRadius() - 1);
    }

    public static boolean launch(Player owner) {
        if (!(owner.level() instanceof ServerLevel level) || owned(owner) != null) {
            return false;
        }
        Vec3 at = ChibakuWorld.origin(owner);
        if (at == null) {
            return false;
        }
        var core = new ChibakuTenseiEntity(owner, at);
        if (!level.addFreshEntity(core)) {
            return false;
        }
        core.tone(level, NarutoSounds.CHIBAKU_SEED.get(), 0.95f);
        return true;
    }

    public static boolean canFormAbove(ServerLevel level, Vec3 origin) { return ChibakuWorld.canFormAbove(level, origin); }

    public static boolean cancel(Player owner) {
        var core = owned(owner);
        if (owner.level() instanceof ServerLevel level && core != null) {
            core.dissolve(level);
            return true;
        }
        return false;
    }

    private static @Nullable ChibakuTenseiEntity owned(Player owner) {
        if (owner.level() instanceof ServerLevel level) {
            for (var core : level.getEntities(NarutoEntities.CHIBAKU_TENSEI.get(), entity ->
                    owner.getUUID().equals(entity.owner) && entity.active())) {
                return core;
            }
        }
        return null;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(FRAME, 0);
        this.entityData.define(NPC, false);
        this.entityData.define(SOURCES, new CompoundTag());
        this.entityData.define(FINAL_SIZE, 0.24f);
        this.entityData.define(ELAPSED, 0);
        this.entityData.define(GROUND_Y, 0f);
        this.entityData.define(INTEGRITY, 1f);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (SOURCES.equals(key)) {
            this.cached = null;
        }
    }

    public Phase phase() { return PHASES[this.entityData.get(FRAME) >> SHIFT]; }

    public int age() { return this.entityData.get(FRAME) & MASK; }

    public int elapsed() { return this.entityData.get(ELAPSED); }

    public double groundY() { return this.entityData.get(GROUND_Y); }

    public float integrity() { return this.entityData.get(INTEGRITY); }

    public Profile profile() { return this.entityData.get(NPC) ? ChibakuFormation.NPC : ChibakuFormation.PLAYER; }

    public double pullRadius(float partial) {
        return ChibakuFormation.fieldRadius(this.profile(), this.elapsed() + partial);
    }

    public double size(double partial) {
        return switch (this.phase()) {
            case LEGACY -> 0.24;
            case RISE, GATHER -> ChibakuFormation.grow(this.elapsed() + partial, this.profile());
            case FALL, IMPACT -> this.profile().shellRadius();
            case DISSOLVE -> this.entityData.get(FINAL_SIZE);
        };
    }

    public List<Source> sources() {
        if (this.cached == null) {
            this.cached = ChibakuDebrisCodec.read(this.entityData.get(SOURCES));
        }
        return this.cached;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        double radius = this.phase() == Phase.IMPACT ? this.profile().shockRange() : this.profile().pullRange();
        return super.getBoundingBoxForCulling().inflate(radius, ChibakuFormation.PLAYER_HEIGHT + 14, radius);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) { return this.phase() != Phase.LEGACY && distance < 144 * 144; }

    @Override
    public boolean isAlive() { return super.isAlive() && this.phase() != Phase.LEGACY; }

    private boolean active() {
        return this.phase() == Phase.RISE || this.phase() == Phase.GATHER || this.phase() == Phase.FALL;
    }

    @Override
    public void tick() {
        super.tick();
        Phase phase = this.phase();
        if (!(this.level() instanceof ServerLevel level) || phase == Phase.LEGACY) {
            return;
        }
        int age = this.age() + 1;
        if (!this.active()) {
            if (age >= ChibakuFormation.SETTLE) {
                ChibakuWorld.restore(level, this);
                this.discard();
            } else {
                frame(phase, age);
            }
            return;
        }
        if (this.owner == null || !(level.getEntity(this.owner) instanceof LivingEntity caster) || !caster.isAlive() || caster.isSpectator()) {
            if (++this.missing > 20) {
                dissolve(level);
            }
            return;
        }
        this.missing = 0;
        this.entityData.set(ELAPSED, this.elapsed() + 1);
        frame(phase, age);
        switch (phase) {
            case RISE -> rise(level, caster, age);
            case GATHER -> gather(level, caster, age);
            case FALL -> fall(level, caster, age);
            default -> { }
        }
    }

    private void rise(ServerLevel level, LivingEntity caster, int age) {
        var rise = this.profile().rise();
        double y = ChibakuFormation.riseY(this.startY, this.goalY, age, rise.ticks());
        Vec3 next = new Vec3(this.getX(), y, this.getZ());
        if (!ChibakuWorld.clearColumn(level, this.position(), next)) {
            dissolve(level);
            return;
        }
        this.moveCore(next);
        this.collect(level, caster, age);
        if ((age & 1) == 0 && age >= 6) pull(level, caster, age);
        if (age >= rise.ticks()) {
            if (!ChibakuWorld.clearShell(level, next, this.profile().shellRadius())) {
                dissolve(level);
                return;
            }
            frame(Phase.GATHER, 0);
            tone(level, NarutoSounds.CHIBAKU_GATHER.get(), 1);
        }
    }

    private void collect(ServerLevel level, LivingEntity caster, int age) {
        if (age < 6 || age % 4 != 0 || this.sources().size() >= ChibakuFormation.MAX_SOURCES) return;
        if (this.terrain == null) {
            Set<BlockPos> used = new HashSet<>();
            for (var source : this.sources()) used.add(source.origin());
            this.terrain = ChibakuWorld.surface(level, this.anchor(), this.profile().pullRange() * .77).stream()
                    .filter(pos -> !used.contains(pos)).toList();
        }
        var updated = new ArrayList<>(this.sources());
        int initial = updated.size();
        int max = Math.min(ChibakuFormation.MAX_SOURCES, initial + 4);
        for (int attempts = 0; attempts < 10 && updated.size() < max && this.terrainCursor < this.terrain.size(); attempts++) {
            var source = ChibakuWorld.lift(level, this, caster, this.terrain.get(this.terrainCursor++));
            if (source != null) updated.add(source);
        }
        if (updated.size() > initial) {
            this.entityData.set(SOURCES, ChibakuDebrisCodec.write(updated));
            if (age == 8) tone(level, NarutoSounds.CHIBAKU_GATHER.get(), .7f);
        }
    }

    Vec3 anchor() {
        return new Vec3(this.getX(), this.groundY(), this.getZ());
    }

    private void gather(ServerLevel level, LivingEntity caster, int age) {
        Profile profile = this.profile();
        if (age >= profile.gatherTicks()) {
            if (caster instanceof Player) dissolve(level);
            else frame(Phase.FALL, 0);
            return;
        }
        if ((age & 1) == 0) {
            pull(level, caster, age);
        }
    }

    private void pull(ServerLevel level, LivingEntity caster, int age) {
        Vec3 center = this.position();
        Vec3 anchor = this.anchor();
        double reach = this.pullRadius(0);
        double shell = this.size(0);
        int affected = 0;
        for (var target : ChibakuWorld.pullCandidates(level, caster, this)) {
            Vec3 at = JutsuAim.center(target);
            if (!ChibakuFormation.inColumn(anchor, center, at, reach, shell) || !visible(level, center, at)) {
                continue;
            }
            Vec3 motion = ChibakuFormation.pull(center, at, target.getDeltaMovement(), shell, target instanceof Player);
            if (target instanceof ServerPlayer player) {
                ChibakuLanding.track(player, player.getY(), 190);
                if (motion.y > .04) ChibakuLanding.sustainLift(player);
            }
            target.setDeltaMovement(motion);
            target.hurtMarked = true;
            if (this.phase() == Phase.GATHER && at.distanceToSqr(center) < shell * shell && age % 12 == 0) {
                target.hurt(this.damageSources().indirectMagic(this, caster), target instanceof Player ? 2f : 3.5f);
            }
            if (++affected == 64) break;
        }
    }

    private void fall(ServerLevel level, LivingEntity caster, int age) {
        this.descent = Math.min(1.6, this.descent + 0.09);
        var next = this.position().subtract(0, this.descent, 0);
        double core = this.size(0);
        Vec3 bottom = next.subtract(0, core, 0);
        if (age > 105 || bottom.y <= level.getMinBuildHeight() || !ChibakuWorld.loaded(level, this.position(), bottom)) {
            dissolve(level);
            return;
        }
        var hit = level.clip(new ClipContext(this.position(), bottom, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (hit.getType() == HitResult.Type.BLOCK) {
            Vec3 at = hit.getLocation();
            this.moveCore(at.add(0, core, 0));
            impact(level, caster, at.add(0, 0.08, 0));
        } else {
            this.moveCore(next);
        }
    }

    private void impact(ServerLevel level, LivingEntity caster, Vec3 center) {
        frame(Phase.IMPACT, 0);
        tone(level, NarutoSounds.CHIBAKU_CRASH.get(), 1.36f);
        Profile profile = this.profile();
        for (var target : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(profile.shockRange()),
                other -> ChibakuWorld.target(level, caster, other))) {
            Vec3 offset = JutsuAim.center(target).subtract(center);
            double distance = offset.length();
            double force = ChibakuFormation.strength(distance, profile.shockRange());
            if (force <= 0 || !visible(level, center, JutsuAim.center(target))) {
                continue;
            }
            double damage = profile.impactDamage() * ChibakuFormation.strength(distance, profile.impactRange());
            if (damage > 0 && !target.hurt(this.damageSources().indirectMagic(this, caster),
                    (float) Math.min(target instanceof Player && caster instanceof Player ? 9 : 45, damage))) {
                continue;
            }
            double limit = caster instanceof Player && target instanceof Player ? 0.72 : 1.21;
            Vec3 away = ProjectileAxis.direction(offset.multiply(1, 0.24, 1), UP);
            target.setDeltaMovement(target.getDeltaMovement().scale(0.66).add(away.scale(force * limit)).add(0, 0.28 * force, 0));
            target.hurtMarked = true;
        }
    }

    boolean visible(ServerLevel level, Vec3 from, Vec3 to) {
        return ChibakuWorld.loaded(level, from, to) && level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    private void dissolve(ServerLevel level) {
        this.entityData.set(FINAL_SIZE, (float) this.size(0));
        frame(Phase.DISSOLVE, 0);
        tone(level, NarutoSounds.CHIBAKU_GATHER.get(), 0.39f);
    }

    private void tone(ServerLevel level, SoundEvent sound, float volume) {
        level.playSound(null, this.getX(), this.getY(), this.getZ(), sound, SoundSource.HOSTILE, volume, 0.92f);
    }

    private void frame(Phase phase, int age) {
        this.entityData.set(FRAME, phase.ordinal() << SHIFT | Mth.clamp(age, 0, MASK));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (!tag.contains("FormationFrame", Tag.TAG_INT)) {
            this.legacy = tag.copy();
            frame(Phase.LEGACY, 0);
            return;
        }
        int raw = tag.getInt("FormationFrame");
        int phase = raw >> SHIFT;
        if (phase < 0 || phase >= PHASES.length) {
            frame(Phase.DISSOLVE, 0);
        } else {
            this.entityData.set(FRAME, raw);
        }
        this.entityData.set(NPC, tag.getBoolean("FormationNpc"));
        this.entityData.set(SOURCES, tag.getCompound("FormationSources").copy());
        this.entityData.set(FINAL_SIZE, Mth.clamp(tag.getFloat("FormationFinalSize"), 0.24f, (float) this.profile().shellRadius()));
        this.entityData.set(ELAPSED, Math.max(0, tag.getInt("FormationElapsed")));
        this.entityData.set(GROUND_Y, tag.getFloat("FormationGroundY"));
        this.startY = tag.getDouble("FormationStartY");
        this.goalY = tag.getDouble("FormationGoalY");
        this.entityData.set(INTEGRITY, tag.contains("FormationHealth") ? Mth.clamp(tag.getFloat("FormationHealth"), 0, 1) : 1);
        if (!tag.contains("FormationGoalY")) frame(Phase.DISSOLVE, ChibakuFormation.SETTLE - 1);
        this.owner = tag.hasUUID("OwnerUUID") ? tag.getUUID("OwnerUUID") : null;
        this.descent = Mth.clamp(tag.getDouble("Descent"), 0, 1.6);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.legacy != null) {
            tag.merge(this.legacy);
            return;
        }
        tag.putInt("FormationFrame", this.entityData.get(FRAME));
        tag.putBoolean("FormationNpc", this.entityData.get(NPC));
        tag.put("FormationSources", this.entityData.get(SOURCES).copy());
        tag.putFloat("FormationFinalSize", this.entityData.get(FINAL_SIZE));
        tag.putDouble("Descent", this.descent);
        tag.putInt("FormationElapsed", this.elapsed());
        tag.putFloat("FormationGroundY", (float) this.groundY());
        tag.putDouble("FormationStartY", this.startY);
        tag.putDouble("FormationGoalY", this.goalY);
        tag.putFloat("FormationHealth", this.integrity());
        if (this.owner != null) {
            tag.putUUID("OwnerUUID", this.owner);
        }
    }

    @Override
    public boolean isPickable() { return this.phase() == Phase.RISE || this.phase() == Phase.GATHER; }

    @Override
    public boolean hurt(DamageSource source, float damage) {
        if (!(this.level() instanceof ServerLevel level) || !this.isPickable() || !Float.isFinite(damage) || damage <= 0
                || !(source.getEntity() instanceof LivingEntity attacker) || attacker.getUUID().equals(this.owner)
                || !(level.getEntity(this.owner) instanceof LivingEntity caster) || !ChibakuWorld.target(level, caster, attacker)) return false;
        this.entityData.set(INTEGRITY, Math.max(0, this.integrity() - damage / 26));
        if (this.integrity() <= 0) dissolve(level);
        return true;
    }

    private void moveCore(Vec3 point) {
        this.setPos(point);
        this.setBoundingBox(new AABB(point, point).inflate(1.05));
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
