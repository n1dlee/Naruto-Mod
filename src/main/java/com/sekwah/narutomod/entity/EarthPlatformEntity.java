package com.sekwah.narutomod.entity;

import com.sekwah.narutomod.util.FinalChakraGeometry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.List;
import java.util.UUID;

public final class EarthPlatformEntity extends Entity {
    private static final double HEIGHT = .28;
    private static final double LIFT = 1.5;
    private static final double STEP = .25;
    private UUID owner;
    private double floor;
    private boolean descending;
    private int hold;

    public EarthPlatformEntity(EntityType<? extends EarthPlatformEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    public boolean prepare(ServerPlayer caster, Vec3 at) {
        this.floor = at.y - HEIGHT;
        this.owner = caster.getUUID();
        this.setPos(at.x, this.floor, at.z);
        if (!this.free(this.getBoundingBox().move(0, HEIGHT, 0).expandTowards(0, LIFT - HEIGHT, 0))) return false;
        return this.riders().stream().allMatch(actor -> this.free(actor.getBoundingBox().expandTowards(0, LIFT, 0)));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) return;
        if (this.owner == null) {
            this.discard();
            return;
        }
        if (this.hold >= 80 || !(level.getEntity(this.owner) instanceof ServerPlayer player) || !player.isAlive()) {
            this.descending = true;
        }
        double remaining = this.descending ? this.floor - this.getY() : this.floor + LIFT - this.getY();
        if (Math.abs(remaining) < .001) {
            if (this.descending) this.discard();
            else this.hold++;
            return;
        }
        double delta = Math.copySign(Math.min(Math.abs(remaining), STEP), remaining);
        if (!this.advance(delta)) {
            if (this.descending) this.discard();
            else this.descending = true;
        }
    }

    private boolean advance(double delta) {
        var riders = this.riders();
        AABB movedUpper = this.getBoundingBox().move(0, delta, 0);
        double safeMin = Math.max(this.floor + HEIGHT, movedUpper.minY);
        if (movedUpper.maxY > safeMin + .009 && !this.free(new AABB(movedUpper.minX, safeMin, movedUpper.minZ,
                movedUpper.maxX, movedUpper.maxY, movedUpper.maxZ))) return false;
        if (delta > 0 && riders.stream()
                .anyMatch(actor -> !this.free(actor.getBoundingBox().expandTowards(0, delta, 0)))) return false;
        this.setPos(this.getX(), this.getY() + delta, this.getZ());
        for (var rider : riders) {
            if (this.free(rider.getBoundingBox().move(0, delta, 0))) carry(rider, delta);
        }
        return true;
    }

    private boolean free(AABB box) {
        if (!(this.level() instanceof ServerLevel level) || !level.getWorldBorder().isWithinBounds(box)
                || !FinalChakraGeometry.loaded(level, new Vec3(box.minX, box.minY, box.minZ),
                new Vec3(box.maxX, box.maxY, box.maxZ)) || level.containsAnyLiquid(box)) return false;
        return !level.getBlockCollisions(this, box.deflate(.004)).iterator().hasNext();
    }

    private List<LivingEntity> riders() {
        var deck = this.getBoundingBox();
        AABB feet = new AABB(deck.minX, deck.maxY - .18, deck.minZ, deck.maxX, deck.maxY + .23, deck.maxZ);
        return this.level().getEntitiesOfClass(LivingEntity.class, feet, actor -> actor.isAlive() && !actor.isSpectator()
                && !actor.isPassenger() && Math.abs(actor.getY() - deck.maxY) < .23 && actor.getDeltaMovement().y <= .09);
    }

    private static void carry(LivingEntity rider, double dy) {
        double y = rider.getY() + dy;
        if (rider instanceof ServerPlayer player) {
            player.connection.teleport(player.getX(), y, player.getZ(), player.getYRot(), player.getXRot());
        } else {
            rider.setPos(rider.getX(), y, rider.getZ());
        }
        rider.fallDistance = 0;
        rider.setOnGround(true);
    }

    @Override
    public boolean canBeCollidedWith() { return this.isAlive(); }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
