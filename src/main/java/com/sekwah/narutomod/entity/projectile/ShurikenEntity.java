package com.sekwah.narutomod.entity.projectile;

import com.sekwah.narutomod.entity.NarutoEntities;
import com.sekwah.narutomod.events.FinalChakraEffects;
import com.sekwah.narutomod.item.NarutoItems;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Phase;
import com.sekwah.narutomod.network.s2c.FinalChakraPacket.Shape;
import com.sekwah.narutomod.sounds.NarutoSounds;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.network.NetworkHooks;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ShurikenEntity extends NoArrowAbstractArrow {

    private int prevRotateTicks = 0;

    private int rotateTicks = 0;

    private int rotOffset = 0;
    private ScarletVolley scarlet;

    public ShurikenEntity(EntityType<? extends ShurikenEntity> type, Level worldIn) {
        super(type, worldIn);
        this.rotateTicks = worldIn.random.nextInt(140);
        this.rotOffset = (worldIn.random.nextInt(100) - 50);
    }

    public ShurikenEntity(Level worldIn, LivingEntity shooter) {
        super(NarutoEntities.SHURIKEN.get(), shooter, worldIn);
    }

    public ShurikenEntity(Level level, double x, double y, double z) {
        super(NarutoEntities.SHURIKEN.get(), x, y, z, level);
    }

    public ShurikenEntity(EntityType<? extends ShurikenEntity> kunaiEntityEntityType, LivingEntity shooter, Level worldIn) {
        super(kunaiEntityEntityType, shooter, worldIn);
    }

    public void applyScarlet(ScarletVolley volley) {
        this.scarlet = volley;
    }

    @Override
    public boolean shouldBeSaved() {
        return this.scarlet == null && super.shouldBeSaved();
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (!super.canHitEntity(entity)) return false;
        return this.scarlet == null || !(entity instanceof LivingEntity target)
                || this.scarlet.mayHit(target.getUUID()) && FinalChakraGeometry.enemy(this.getOwner(), target);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        LivingEntity target = this.scarlet != null && hit.getEntity() instanceof LivingEntity victim ? victim : null;
        float vitality = target == null ? 0 : target.getHealth() + target.getAbsorptionAmount();
        super.onHitEntity(hit);
        if (target != null && vitality > target.getHealth() + target.getAbsorptionAmount()) {
            this.scarlet.mark(target.getUUID());
            target.setSecondsOnFire(2);
        }
    }

    @Override
    public void tick() {
        super.tick();
        this.prevRotateTicks = this.rotateTicks;
        if (!this.inGround) {
            this.rotateTicks += 1;
            if (this.scarlet != null && this.tickCount % 2 == 0 && this.tickCount < 26) {
                var motion = this.getDeltaMovement();
                FinalChakraEffects.emit(this, Phase.SCARLET_TRAIL,
                        new Shape(this.position(), motion.normalize(), (float) Math.min(2.2, motion.length()), 0xFF7023));
            }
        } else if (this.scarlet != null) {
            this.discard();
        }
    }

    @Override
    public void setSoundEvent(SoundEvent pSound) {
        super.setSoundEvent(this.getDefaultHitGroundSoundEvent());
    }

    public int getRotateTicks() {
        return rotateTicks;
    }

    public int getPrevRotateTicks() {
        return prevRotateTicks;
    }

    public int getRotOffset() {
        return rotOffset;
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return NarutoSounds.KUNAI_THUD.get();
    }


    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }


    @Override
    protected ItemStack getPickupItem() {
        return new ItemStack(NarutoItems.SHURIKEN.get());
    }

    public static final class ScarletVolley {
        private final Map<UUID, Integer> contacts = new HashMap<>();

        public boolean mayHit(UUID target) {
            return this.contacts.getOrDefault(target, 0) < 2;
        }

        public void mark(UUID target) {
            this.contacts.merge(target, 1, Integer::sum);
        }
    }
}
