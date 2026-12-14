package com.sekwah.narutomod.entity.goal;

import com.sekwah.narutomod.entity.TailedBeastEntity;
import com.sekwah.narutomod.entity.jutsuprojectile.BijuSignatureProjectile;
import com.sekwah.narutomod.entity.jutsuprojectile.BijuSignatureProjectile.Style;
import com.sekwah.narutomod.util.BijuChargePath;
import com.sekwah.narutomod.util.BijuArc;
import com.sekwah.narutomod.util.BijuSignaturePose;
import com.sekwah.narutomod.util.FinalChakraGeometry;
import com.sekwah.narutomod.util.NarutoParticles;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;

final class TailedBeastSignature {
    enum Move {
        AIR_BULLET(BijuSignaturePose.WIND_GATHER, 24, 0, 22, 500),
        SHELL_ROLL(BijuSignaturePose.SHELL_TUCK, 24, 21, 27, 550),
        BLUE_FLAME(BijuSignaturePose.FLAME_GATHER, 20, 0, 19, 450),
        STEAM_RAM(BijuSignaturePose.STEAM_GATHER, 22, 16, 27, 600),
        LAVA_THROW(BijuSignaturePose.LAVA_GATHER, 30, 0, 24, 650),
        ACID_LOB(BijuSignaturePose.ACID_GATHER, 23, 0, 21, 480),
        SCALE_DIVE(BijuSignaturePose.SCALES_GATHER, 27, 18, 25, 560),
        TENTACLE_SWEEP(BijuSignaturePose.TENTACLE_GATHER, 29, 22, 29, 700),
        FOX_ROAR(BijuSignaturePose.FOX_GATHER, 30, 23, 28, 650);

        private final BijuSignaturePose tell;
        private final int windup;
        private final int travel;
        private final int recovery;
        private final int cost;

        Move(BijuSignaturePose tell, int windup, int travel, int recovery, int cost) {
            this.tell = tell;
            this.windup = windup;
            this.travel = travel;
            this.recovery = recovery;
            this.cost = cost;
        }
    }

    private enum Stage { WINDUP, TRAVEL, RECOVERY }

    private static final DustParticleOptions WIND = dust(.91f, .75f, .46f);
    private static final DustParticleOptions WATER = dust(.25f, .65f, .86f);
    private static final DustParticleOptions FIRE = dust(.22f, .63f, 1f);
    private static final DustParticleOptions STEAM = dust(.88f, .90f, .96f);
    private static final DustParticleOptions LAVA = dust(1f, .31f, .11f);
    private static final DustParticleOptions ACID = dust(.66f, .87f, .32f);

    private final TailedBeastEntity beast;
    private final Set<Integer> struck = new HashSet<>();
    private Move move;
    private Stage stage;
    private Vec3 focus = Vec3.ZERO;
    private Vec3 direction = Vec3.ZERO;
    private double diveSlope;
    private float yaw;
    private int tick;
    private int rollAge;

    TailedBeastSignature(TailedBeastEntity beast) {
        this.beast = beast;
    }

    boolean active() {
        return move != null;
    }

    boolean start(Move selected, LivingEntity target) {
        Vec3 delta = target.position().subtract(beast.position());
        if (delta.horizontalDistanceSqr() < .04 || !beast.reserveChakra(selected.cost)) {
            return false;
        }
        move = selected;
        focus = switch (selected) {
            case LAVA_THROW, ACID_LOB, SCALE_DIVE -> target.position();
            default -> target.getBoundingBox().getCenter();
        };
        direction = new Vec3(delta.x, 0, delta.z).normalize();
        diveSlope = Mth.clamp(delta.y / delta.horizontalDistance(), -.8, .12);
        yaw = (float) Math.toDegrees(Mth.atan2(-direction.x, direction.z));
        stage = Stage.WINDUP;
        tick = 0;
        rollAge = 0;
        struck.clear();
        if (selected == Move.SCALE_DIVE) {
            beast.setNoGravity(true);
            beast.setDeltaMovement(Vec3.ZERO);
        }
        face();
        beast.setSignaturePose(move.tell, 0, 0);
        beast.playSound(switch (move) {
            case AIR_BULLET -> SoundEvents.ENDER_DRAGON_FLAP;
            case SHELL_ROLL -> SoundEvents.TURTLE_HURT;
            case BLUE_FLAME -> SoundEvents.BLAZE_AMBIENT;
            case STEAM_RAM -> SoundEvents.LAVA_EXTINGUISH;
            case LAVA_THROW -> SoundEvents.BASALT_BREAK;
            case ACID_LOB -> SoundEvents.SLIME_SQUISH;
            case SCALE_DIVE -> SoundEvents.BEE_LOOP_AGGRESSIVE;
            case TENTACLE_SWEEP, FOX_ROAR -> SoundEvents.RAVAGER_ROAR;
        }, 2.2f, .68f);
        return true;
    }

    void tick() {
        if (!(beast.level() instanceof ServerLevel level) || move == null) {
            return;
        }
        face();
        switch (stage) {
            case WINDUP -> charge(level);
            case TRAVEL -> {
                if (move == Move.TENTACLE_SWEEP || move == Move.FOX_ROAR) {
                    wave(level);
                } else {
                    travel(level);
                }
            }
            case RECOVERY -> {
                stopHorizontalMovement();
                beast.setSignaturePose(recoveryPose(), tick++, rollAge);
                if (tick >= move.recovery) {
                    stop();
                }
            }
        }
    }

    void stop() {
        if (move != null) {
            if (move == Move.SCALE_DIVE) {
                beast.setNoGravity(false);
            }
            beast.finishChakra(false);
            beast.setSignaturePose(BijuSignaturePose.IDLE, 0, 0);
            move = null;
            struck.clear();
        }
    }

    private void face() {
        beast.setYRot(yaw);
        beast.setYHeadRot(yaw);
        beast.setYBodyRot(yaw);
        beast.getNavigation().stop();
    }

    private void stopHorizontalMovement() {
        beast.setDeltaMovement(0, beast.getDeltaMovement().y, 0);
    }

    private void charge(ServerLevel level) {
        stopHorizontalMovement();
        beast.setSignaturePose(move.tell, tick++, 0);
        if (tick % 4 == 0) {
            telegraph(level);
        }
        if (tick >= move.windup) {
            release(level);
        }
    }

    private void telegraph(ServerLevel level) {
        switch (move) {
            case SHELL_ROLL, STEAM_RAM -> telegraphLane(level);
            case LAVA_THROW -> BijuSignatureArea.warnBoulders(level, focus, direction);
            case SCALE_DIVE -> BijuSignatureArea.warnDive(level, focus);
            case TENTACLE_SWEEP -> NarutoParticles.spawnRing(level, beast.position().add(0, .1, 0),
                    3 + tick * .32, 24, STEAM);
            case FOX_ROAR -> BijuSignatureArea.roarArc(level, beast, beast.position().add(0, .22, 0),
                    direction, 4 + tick * .4, 24);
            case AIR_BULLET, BLUE_FLAME, ACID_LOB -> {
                DustParticleOptions motes = switch (move) {
                    case AIR_BULLET -> WIND;
                    case BLUE_FLAME -> FIRE;
                    default -> ACID;
                };
                NarutoParticles.spawnRing(level, mouth(), 1.5 - .9 * tick / move.windup, 12, motes);
            }
        }
    }

    private void release(ServerLevel level) {
        if (move.travel > 0) {
            beast.finishChakra(true);
            beast.playSound(switch (move) {
                case SHELL_ROLL -> SoundEvents.GENERIC_SPLASH;
                case SCALE_DIVE -> SoundEvents.ENDER_DRAGON_FLAP;
                case TENTACLE_SWEEP -> SoundEvents.PLAYER_ATTACK_SWEEP;
                case FOX_ROAR -> beast.getVariant().getRoar();
                default -> SoundEvents.RAVAGER_ROAR;
            }, 2.4f, .68f);
            stage = Stage.TRAVEL;
            tick = 0;
            return;
        }
        Vec3 from = mouth();
        boolean released = FinalChakraGeometry.clear(level, beast, beast.getEyePosition(), from)
                && shootProjectiles(level, from);
        beast.finishChakra(released);
        if (released) {
            beast.playSound(switch (move) {
                case AIR_BULLET -> SoundEvents.ENDER_DRAGON_FLAP;
                case ACID_LOB -> SoundEvents.SLIME_ATTACK;
                default -> SoundEvents.BLAZE_SHOOT;
            }, 2.4f, .88f);
        }
        recover();
    }

    private boolean shootProjectiles(ServerLevel level, Vec3 from) {
        return switch (move) {
            case AIR_BULLET -> shoot(level, from, focus, Style.WIND, 1.15f);
            case BLUE_FLAME -> shoot(level, from, focus, Style.BLUE_FIRE, 1.15f);
            case ACID_LOB -> shoot(level, from, focus, Style.CORROSIVE, .82f);
            case LAVA_THROW -> {
                boolean fired = false;
                for (Vec3 mark : BijuSignatureArea.boulderMarks(focus, direction)) {
                    fired |= shoot(level, from, mark, Style.MOLTEN, .80f);
                }
                if (fired) {
                    NarutoParticles.spawnBurst(level, from, 23, 1.0, LAVA);
                }
                yield fired;
            }
            default -> false;
        };
    }

    private boolean shoot(ServerLevel level, Vec3 from, Vec3 mark, Style style, float scale) {
        Vec3 aim = style.gravity() > 0 ? BijuArc.velocity(from, mark, style.gravity()) : mark.subtract(from).normalize();
        return aim.lengthSqr() > .04 && FinalChakraGeometry.clear(level, beast, from, from.add(aim.normalize().scale(.8)))
                && level.addFreshEntity(new BijuSignatureProjectile(beast, from, aim, style, damage(scale)));
    }

    private void wave(ServerLevel level) {
        stopHorizontalMovement();
        boolean roar = move == Move.FOX_ROAR;
        BijuSignatureArea.wave(level, beast, struck, tick, move.travel, damage(roar ? .63f : 1.35f),
                roar ? direction : Vec3.ZERO);
        beast.setSignaturePose(roar ? BijuSignaturePose.FOX_ROAR : BijuSignaturePose.TENTACLE_WAVE, tick++, 0);
        if (tick >= move.travel) {
            recover();
        }
    }

    private void telegraphLane(ServerLevel level) {
        Vec3 origin = beast.position().add(0, .16, 0);
        Vec3 requested = origin.add(direction.scale(move == Move.SHELL_ROLL ? 17 : 16));
        if (!FinalChakraGeometry.loaded(level, origin, requested)) {
            return;
        }
        Vec3 end = level.clip(new ClipContext(origin, requested, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, beast)).getLocation();
        Vec3 edge = new Vec3(-direction.z, 0, direction.x).scale(beast.getBbWidth() * .4);
        var dust = move == Move.SHELL_ROLL ? WATER : STEAM;
        NarutoParticles.spawnBolt(level, origin.add(edge), end.add(edge), 3, .12, dust);
        NarutoParticles.spawnBolt(level, origin.subtract(edge), end.subtract(edge), 3, .12, dust);
    }

    private void travel(ServerLevel level) {
        boolean shell = move == Move.SHELL_ROLL;
        boolean dive = move == Move.SCALE_DIVE;
        double speed = BijuChargePath.speed(tick, move.travel, shell ? .9 : dive ? 1.25 : 1.12);
        Vec3 from = beast.position();
        Vec3 advance = direction.scale(speed).add(0, dive ? speed * diveSlope : beast.isInWater() ? 0 : -.12, 0);
        AABB scope = beast.getBoundingBox().expandTowards(advance);
        if (!FinalChakraGeometry.loaded(level, new Vec3(scope.minX, scope.minY, scope.minZ),
                new Vec3(scope.maxX, scope.maxY, scope.maxZ))) {
            recover();
            return;
        }
        stopHorizontalMovement();
        beast.move(MoverType.SELF, advance);
        Vec3 to = beast.position();
        strike(level, from, to, shell);
        beast.setSignaturePose(shell ? BijuSignaturePose.SHELL_ROLL
                : dive ? BijuSignaturePose.WING_DIVE : BijuSignaturePose.HORN_CHARGE, tick++, 0);
        if (shell) {
            rollAge = tick;
        }
        if (tick % 2 == 0) {
            level.sendParticles(shell ? ParticleTypes.SPLASH
                            : dive ? ParticleTypes.FALLING_SPORE_BLOSSOM : ParticleTypes.CLOUD, from.x, from.y + .55, from.z,
                    14, beast.getBbWidth() * .34, .18, beast.getBbWidth() * .34, .07);
        }
        if (from.subtract(to).horizontalDistanceSqr() < speed * speed * .49 || beast.horizontalCollision
                || (dive && beast.verticalCollision) || tick >= move.travel) {
            recover();
        }
    }

    private void strike(ServerLevel level, Vec3 from, Vec3 to, boolean shell) {
        double width = beast.getBbWidth() * .46;
        double height = Math.min(beast.getBbHeight(), shell ? 3.2 : 3.8);
        var scope = new AABB(from, to).inflate(width + 1, height, width + 1);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, scope, beast::canHitWithSignature)) {
            if (struck.contains(victim.getId())
                    || !BijuChargePath.contacts(from, to, victim.getBoundingBox(), width, height)) {
                continue;
            }
            Vec3 contact = FinalChakraGeometry.nearest(victim.getBoundingBox(), to.add(0, 1, 0));
            if (FinalChakraGeometry.clear(level, beast, to.add(0, 1, 0), contact)
                    && struck.add(victim.getId())
                    && victim.hurt(beast.damageSources().mobAttack(beast), damage(shell ? 1.3f : 1.45f))) {
                victim.knockback(shell ? .85 : 1.2, -direction.x, -direction.z);
                victim.hurtMarked = true;
                if (move == Move.SCALE_DIVE) {
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 26), beast);
                }
            }
        }
    }

    private void recover() {
        stage = Stage.RECOVERY;
        tick = 0;
        if (move == Move.SCALE_DIVE) {
            beast.setNoGravity(false);
        }
        stopHorizontalMovement();
        beast.setSignaturePose(recoveryPose(), 0, rollAge);
    }

    private BijuSignaturePose recoveryPose() {
        return rollAge > 0 ? BijuSignaturePose.SHELL_SETTLE : BijuSignaturePose.RECOVER;
    }
    private Vec3 mouth() {
        return beast.bijuMouth();
    }

    private float damage(float scale) {
        return (float) beast.getAttributeValue(Attributes.ATTACK_DAMAGE) * scale;
    }

    private static DustParticleOptions dust(float r, float g, float b) {
        return new DustParticleOptions(new Vector3f(r, g, b), 1.2f);
    }
}
