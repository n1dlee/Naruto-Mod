package com.sekwah.narutomod.entity.goal;

import com.sekwah.narutomod.entity.MangekyoBossEntity;
import com.sekwah.narutomod.entity.projectile.FumaShurikenEntity;
import com.sekwah.narutomod.entity.projectile.HidanScytheProjectile;
import com.sekwah.narutomod.entity.projectile.KunaiEntity;
import com.sekwah.narutomod.entity.projectile.NinjaCapsuleEntity;
import com.sekwah.narutomod.entity.projectile.ShurikenEntity;
import com.sekwah.narutomod.item.NarutoItems;
import com.sekwah.narutomod.item.weapons.HidanScytheItem;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

final class BossWeaponThrows {
    private BossWeaponThrows() {}

    static boolean scythe(MangekyoBossEntity boss, LivingEntity target, Consumer<LivingEntity> onCut) {
        if (!(boss.level() instanceof ServerLevel level) || !boss.hasLineOfSight(target)) {
            return false;
        }
        var stack = boss.getMainHandItem();
        if (!stack.is(NarutoItems.HIDAN_SCYTHE.get()) || HidanScytheItem.inFlight(stack, level.getGameTime())) {
            return false;
        }
        Vec3 eye = boss.getEyePosition().add(0, -.19, 0);
        Vec3 aim = target.getBoundingBox().getCenter().subtract(eye).normalize();
        Vec3 start = eye.add(aim.scale(.55));
        if (!FinalChakraGeometry.clear(level, boss, eye, start)) {
            return false;
        }
        var blade = new HidanScytheProjectile(boss, InteractionHand.MAIN_HAND, start, aim);
        blade.onCut(onCut);
        if (!level.addFreshEntity(blade)) {
            return false;
        }
        HidanScytheItem.markThrown(stack, blade);
        boss.swing(InteractionHand.MAIN_HAND, true);
        boss.playSound(SoundEvents.CHAIN_PLACE, 1, .81f);
        return true;
    }

    static boolean tenten(MangekyoBossEntity boss, LivingEntity target, Throw type) {
        if (!(boss.level() instanceof ServerLevel level) || !boss.hasLineOfSight(target)) {
            return false;
        }
        Vec3 aim = target.getBoundingBox().getCenter().subtract(boss.getEyePosition());
        boolean launched = switch (type) {
            case GRENADE -> smoke(level, boss, aim);
            case HEAVY -> arrow(level, new FumaShurikenEntity(level, boss), aim, 1.9f, 5);
            case KNIFE -> arrow(level, new KunaiEntity(level, boss), aim, 2.25f, 2);
            case VOLLEY -> lightFan(level, boss, aim);
        };
        if (launched) {
            boss.swing(InteractionHand.MAIN_HAND, true);
            boss.playSound(SoundEvents.ARROW_SHOOT, .77f, 1.05f);
        }
        return launched;
    }

    private static boolean lightFan(ServerLevel level, MangekyoBossEntity boss, Vec3 aim) {
        boolean launched = false;
        for (int lane = -1; lane <= 1; lane++) {
            launched |= arrow(level, new ShurikenEntity(level, boss), aim.yRot(lane * .15f), 1.72f, 2.4);
        }
        return launched;
    }

    private static boolean smoke(ServerLevel level, MangekyoBossEntity boss, Vec3 aim) {
        var capsule = new NinjaCapsuleEntity(level, boss);
        Vec3 ground = new Vec3(aim.x, -.58, aim.z).normalize();
        capsule.shoot(ground.x, ground.y, ground.z, .83f, .26f);
        return level.addFreshEntity(capsule);
    }

    private static boolean arrow(ServerLevel level, AbstractArrow arrow, Vec3 aim, float speed, double damage) {
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        arrow.setBaseDamage(damage);
        arrow.shoot(aim.x, aim.y, aim.z, speed, .18f);
        return level.addFreshEntity(arrow);
    }

    enum Throw { GRENADE, HEAVY, KNIFE, VOLLEY }
}
