package com.sekwah.narutomod.entity;

import com.sekwah.narutomod.entity.goal.BossJutsuGoal;
import com.sekwah.narutomod.events.FinalChakraEffects;
import com.sekwah.narutomod.util.SusanooForm;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

/**
 * An S-rank Mangekyo wielder roaming the world — Itachi, Sasuke, Madara, Shisui or
 * Obito, told apart by a variant byte (see {@link MangekyoBossVariant}).
 *
 * Unlike the player, a boss has no ninja capability, so its chakra reserve is a plain
 * field on the entity: it regenerates slowly and gates how often the AI can throw a
 * technique. Its Susanoo is likewise entity-local state, synced as a byte so
 * MangekyoBossRenderer can draw the shell in that wielder's canon colour.
 *
 * Killing one hands its Mangekyo to the killer — see PlayerEvents.onMangekyoBossKill.
 */
public class MangekyoBossEntity extends PathfinderMob implements Enemy {
    private BossJutsuGoal jutsuGoal;

    private static final EntityDataAccessor<Byte> VARIANT =
            SynchedEntityData.defineId(MangekyoBossEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> SUSANOO_STAGE =
            SynchedEntityData.defineId(MangekyoBossEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Long> SUSANOO_RISE =
            SynchedEntityData.defineId(MangekyoBossEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Byte> SUSANOO_INTEGRITY =
            SynchedEntityData.defineId(MangekyoBossEntity.class, EntityDataSerializers.BYTE);
    /**
     * Whether the boss is currently gathering a technique, and how heavy that technique is.
     *
     * Synced because the whole point of a wind-up is that somebody else can see it. The
     * particles the goal spawns already travel, but particles alone read as weather - a boss
     * that plants its feet and raises its hands is the part a player recognises in the second
     * before the jutsu lands.
     *
     * Held as a {@link CastPose} ordinal rather than as the wind-up itself, so the renderer can
     * tell a held stare from a gathered strike without knowing what a boss Telegraph is.
     */
    private static final EntityDataAccessor<Byte> CAST_POSE =
            SynchedEntityData.defineId(MangekyoBossEntity.class, EntityDataSerializers.BYTE);

    /**
     * Shell integrity by stage. Matched to the player's own table so the same fight reads the
     * same from either side of it - what a Kage can break, a Kage-tier boss can also lose.
     */
    /** Three minutes without a shell after it breaks, same as the player pays. */
    private int susanooBrokenPhase = -1;
    private int phaseGuardTicks;
    private boolean signatureSpent;
    private float paperWings;
    private float lastPaperWings;
    private long nextJutsuTick;
    private final BossKuramaPressure kuramaPressure = new BossKuramaPressure();

    private float susanooDurability = 0f;
    private int susanooBrokenTicks = 0;

    public float getSusanooDurability() {
        return this.susanooDurability;
    }

    public void setSusanooDurability(float durability) {
        this.susanooDurability = Math.max(0f, durability);
        this.syncShellIntegrity();
    }

    private void syncShellIntegrity() {
        this.entityData.set(SUSANOO_INTEGRITY, (byte) Math.round(100
                * net.minecraft.util.Mth.clamp(this.susanooDurability / Math.max(1f, this.getSusanooMaxDurability()), 0, 1)));
    }

    public float getSusanooVisualIntegrity() {
        return this.entityData.get(SUSANOO_INTEGRITY) / 100f;
    }

    public int getSusanooStageAge() {
        return (int) Math.max(0, Math.min(20, this.level().getGameTime() - this.entityData.get(SUSANOO_RISE)));
    }

    public float getSusanooMaxDurability() {
        return SusanooForm.fromId(this.getSusanooStage()).integrity();
    }

    public boolean isSusanooBroken() {
        return !BossPhaseRules.shellCanRise(this.phase, this.susanooBrokenPhase, this.susanooBrokenTicks);
    }

    /** Drops the armour and starts the window the fight is actually decided in. */
    private void shatterSusanoo() {
        this.setSusanooStage(0);
        this.susanooBrokenTicks = BossPhaseRules.SHELL_BREAK_TICKS;
        this.susanooBrokenPhase = this.phase;
    }

    private void onSusanooStruck(DamageSource source, boolean shattering) {
        float max = Math.max(1f, this.getSusanooMaxDurability());
        var variant = this.getVariant();
        int tint = FinalChakraEffects.rgb(variant.susanooRed(), variant.susanooGreen(), variant.susanooBlue());
        FinalChakraEffects.shellImpact(this, source, this.getSusanooStage(), tint, this.susanooDurability / max, shattering);
    }

    /** How tall the Complete Body stands. Shared with every renderer that draws a final form. */
    private static final float COMPLETE_BODY_HEIGHT = com.sekwah.narutomod.util.GiantForm.HEIGHT_BLOCKS;
    /**
     * Clear blocks needed overhead before the giant can rise.
     *
     * Without this the boss would try to grow to thirteen blocks inside a cave and spend the
     * rest of the fight embedded in stone. Checked only on the way in - once it is standing,
     * walking under an overhang must not shrink it back, or it would flicker between forms.
     */
    private static final int COMPLETE_BODY_HEADROOM = com.sekwah.narutomod.util.GiantForm.HEADROOM;
    /** Standing army ceiling for a boss's Shadow Clones. */
    private static final int MAX_BOSS_CLONES = 8;
    private static final float BOSS_CLONE_HEALTH = 24f;
    /** A clone hits for a fraction of its summoner - dangerous in a group, not alone. */
    private static final float BOSS_CLONE_DAMAGE_SHARE = 0.55f;

    /** Ticks between crush pulses once the giant is up. */
    private static final int CRUSH_INTERVAL = 10;
    private static final double CRUSH_RADIUS = 7.0;

    // Obito's reactive Kamui window - see absorbWithKamui.
    private static final float KAMUI_PHASE_COST = 30f;
    private static final int KAMUI_PHASE_TICKS = 22;
    private static final int KAMUI_PHASE_COOLDOWN = 90;
    private static final float KAMUI_PHASE_CHANCE = 0.45f;

    /**
     * Hashirama's regeneration, fired once each time he drops past a threshold.
     *
     * He is the only boss with 420 health and no Susanoo, which made "the strongest shinobi
     * who ever lived" the easiest of the heavyweights: Madara's shell turns 320 health into
     * roughly 717 effective, while Hashirama's 420 was simply 420. Rather than inflate his
     * health bar, he gets the thing he was actually famous for - he does not stay wounded.
     * Three guaranteed heals bring him to about 700 effective, level with his rival.
     */
    private static final float[] SENJU_HEAL_THRESHOLDS = {0.50f, 0.30f, 0.15f};
    private static final float SENJU_HEAL_FRACTION = 0.22f;

    /**
     * How many times this wielder has been knocked down and got back up.
     *
     * Separate from the stage byte because the two can disagree: the phase advances the
     * moment a killing blow is absorbed, while the form waits for enough headroom to stand
     * up in. Not synced - only the server decides when a phase ends, and the stage byte is
     * what the client actually needs.
     */
    private int phase = 0;

    /**
     * Max health per phase, as a multiple of the variant's own figure.
     *
     * Each phase is a full bar rather than a slice of one. The old ladder derived the stage
     * from the health fraction, which meant the last form was entered at twelve percent -
     * so the most interesting thing a boss could do was the thing you got two swings of.
     * Gaara reached Shukaku with twenty health left. Now knocking him down is what triggers
     * the transformation, and the transformation comes with a bigger bar than the last one.
     */
    private static final float[] PHASE_MAX_HEALTH = {1.0f, 1.2f, 1.5f, 2.0f, 3.0f};

    private final BossChakraReserve chakra = new BossChakraReserve(chakraCapacity(MangekyoBossVariant.ITACHI),
            BossChakraReserve.NINJA_CAST_FLOOR);
    private boolean naturalEncounter;
    private boolean spawnAdmissionPending;
    private int highestAnnouncedStage;
    private float suspendedShellFraction = 1f;
    private int phaseTicks = 0;
    private int phaseCooldown = 0;
    private int senjuHealsUsed = 0;
    /** Kakashi opens his Mangekyo partway through; before that he cannot phase. */
    private boolean kamuiUnlocked = false;

    /** True while this wielder is standing as its thirteen-block final form. */
    public boolean isGiant() {
        return SusanooForm.perfect(this.getSusanooStage()) && this.getVariant().hasGiantForm();
    }

    /** Set once a player actually trades blows, so a fight in progress can't despawn. */
    private boolean engagedByPlayer = false;

    public MangekyoBossEntity(EntityType<MangekyoBossEntity> entityType, Level level) {
        super(entityType, level);
        this.xpReward = 120;
        NinjaMobMovement.enableWaterWalking(this);
    }

    /**
     * Always outlined. A boss that spawns naturally somewhere in a 128-block radius is
     * effectively impossible to find in wooded or hilly terrain, and the sighting message
     * is worthless without something to home in on. Overriding this instead of using
     * setGlowingTag keeps it true on both sides with no sync or NBT round-trip.
     */
    @Override
    public boolean isCurrentlyGlowing() {
        return true;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(VARIANT, (byte) 0);
        this.entityData.define(SUSANOO_STAGE, (byte) 0);
        this.entityData.define(SUSANOO_RISE, 0L);
        this.entityData.define(SUSANOO_INTEGRITY, (byte) 0);
        this.entityData.define(CAST_POSE, (byte) 0);
    }

    /**
     * Which wind-up the boss is holding, or {@link CastPose#NONE} between techniques.
     *
     * Deliberately not persisted: a boss that unloads mid-charge has lost the cast anyway, and
     * loading one back in already braced for a technique it will never throw would leave it
     * stuck in the pose.
     */
    public CastPose getCastPose() {
        byte raw = this.entityData.get(CAST_POSE);
        CastPose[] poses = CastPose.values();
        return raw > 0 && raw < poses.length ? poses[raw] : CastPose.NONE;
    }

    public void setCastPose(CastPose pose) {
        this.entityData.set(CAST_POSE, (byte) pose.ordinal());
    }

    /** The shapes a gathering technique makes, as far as the renderer needs to care. */
    public enum CastPose {
        /** Nothing gathering; the boss animates normally. */
        NONE,
        /** Held eye contact - one hand up, the stare doing the work. */
        STARE,
        /** Fixed on someone - both hands out, reaching. */
        REACH,
        /** Gathered overhead, about to come down. */
        GATHER,
        PAPER_WINGS
    }

    public boolean isFinalCombatPhase() {
        return this.phase + 1 >= this.getVariant().phaseCount();
    }

    public boolean signatureSpent() {
        return this.signatureSpent;
    }

    public void spendSignature() {
        this.signatureSpent = true;
    }

    public float paperWingSpread(float partialTick) {
        return net.minecraft.util.Mth.lerp(partialTick, this.lastPaperWings, this.paperWings);
    }

    /**
     * The stage byte changes the entity's size, and the client has to be told so.
     *
     * Dimensions are computed locally on each side, not synced - so without this the server
     * would know the giant is thirteen blocks tall while the client still thought it was two.
     * Every attack you aimed at the avatar's chest would ray-trace through empty air and
     * miss, which is the exact failure this whole change exists to avoid.
     */
    @Override
    public void onSyncedDataUpdated(net.minecraft.network.syncher.EntityDataAccessor<?> key) {
        if (SUSANOO_STAGE.equals(key)) {
            this.refreshDimensions();
        }
        super.onSyncedDataUpdated(key);
    }

    public byte getVariantId() {
        return this.entityData.get(VARIANT);
    }

    public MangekyoBossVariant getVariant() {
        return MangekyoBossVariant.byId(this.getVariantId());
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable(this.getVariant().translationKey());
    }

    /**
     * Applies a wielder's identity: variant byte, their own health/damage/speed, and the
     * display name. Call right after creating the entity and before adding it to the level.
     */
    public void applyVariant(MangekyoBossVariant variant) {
        this.entityData.set(VARIANT, (byte) variant.ordinal());
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(variant.maxHealth());
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(variant.attackDamage());
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(variant.movementSpeed());
        this.setHealth(variant.maxHealth());
        this.chakra.reset(chakraCapacity(variant));
        this.setCustomName(Component.translatable(variant.translationKey()));
        this.equipSignatureWeapon(variant);
    }

    /**
     * Puts the wielder's own weapon in their hand. Vanilla applies the item's attack-damage
     * modifier to any mob holding it, so this is a real combat change as well as a visual
     * one — Madara's fan and Zabuza's cleaver add on top of the variant's base damage.
     *
     * The drop chance is deliberately low but non-zero: killing Zabuza and walking away with
     * Kubikiribocho is a memorable outcome, and it should stay rare enough to feel like one.
     */
    private void equipSignatureWeapon(MangekyoBossVariant variant) {
        var weapon = variant.weapon();
        if (weapon == null) {
            this.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                    net.minecraft.world.item.ItemStack.EMPTY);
            return;
        }
        this.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                new net.minecraft.world.item.ItemStack(weapon.get()));
        this.setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, signatureWeaponDropChance(variant));
    }

    private static float signatureWeaponDropChance(MangekyoBossVariant variant) {
        return switch (variant) {
            case HIDAN, SASUKE, TENTEN, TEMARI, KISAME, ZABUZA, NAGATO -> 0;
            default -> .10f;
        };
    }

    private void migrateSignatureWeapon() {
        var held = this.getMainHandItem();
        var variant = this.getVariant();
        if (variant == MangekyoBossVariant.HIDAN && (held.isEmpty()
                || held.is(com.sekwah.narutomod.item.NarutoItems.KABUTOWARI.get()))
                || variant == MangekyoBossVariant.SASUKE && (held.isEmpty()
                || held.is(com.sekwah.narutomod.item.NarutoItems.KUSANAGI.get()))
                || variant == MangekyoBossVariant.NAGATO && held.isEmpty()) {
            this.equipSignatureWeapon(variant);
        } else if (variant.weapon() != null && held.is(variant.weapon().get())) {
            this.setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, signatureWeaponDropChance(variant));
        }
    }

    public int getSusanooStage() {
        return this.entityData.get(SUSANOO_STAGE);
    }

    /**
     * @return true only when the stage actually changed. Callers must not run stage-entry
     *         effects on a false: during the shatter lockout this refuses every request, and
     *         a caller that fired its effects anyway did so twenty times a second for three
     *         minutes - summons replenished, healing reapplied, particles poured out.
     */
    public boolean setSusanooStage(int stage) {
        int clamped = this.getVariant().hasSusanoo() ? SusanooForm.limit(stage, this.getVariant() == MangekyoBossVariant.ITACHI).id()
                : Math.min(Math.max(stage, 0), 4);
        // A shattered shell stays down for its full lockout; the boss cannot simply put
        // another one up on the next phase transition.
        if (clamped > 0 && this.getVariant().hasSusanoo() && this.isSusanooBroken()) {
            return false;
        }
        int previousStage = this.getSusanooStage();
        if (clamped == previousStage) {
            return false;
        }

        // Both of these are read BEFORE the new stage is written. Reading them afterwards
        // made "previous" mean "current", so raising the first shell computed a fraction of
        // 0/220 and every boss manifested a Susanoo with zero integrity - the defensive phase
        // existed on screen and absorbed nothing.
        float previousMax = SusanooForm.fromId(previousStage).integrity();
        float fraction = previousStage <= 0 || previousMax <= 0f
                ? 1f                                    // raising a shell: it starts whole
                : this.susanooDurability / previousMax; // between shells: carry the damage

        this.entityData.set(SUSANOO_STAGE, (byte) clamped);
        this.entityData.set(SUSANOO_RISE, this.level().getGameTime());
        this.susanooDurability = this.getSusanooMaxDurability()
                * net.minecraft.util.Mth.clamp(fraction, 0f, 1f);
        this.syncShellIntegrity();
        // Stage 4 is the only one that changes the entity's actual size, but refreshing
        // unconditionally keeps the box correct when a boss is restored from NBT mid-fight.
        this.refreshDimensions();
        return true;
    }

    /**
     * Complete Body is a thirteen-block avatar, so the hitbox has to become one too.
     *
     * Leaving the box at human size was the reason bosses were capped at stage 3 in the
     * first place: you would swing at the giant's leg and connect with nothing, because the
     * only thing you could actually hit was the man standing between its feet. Growing the
     * box means the silhouette you can see is the silhouette you can hit.
     */
    @Override
    public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
        net.minecraft.world.entity.EntityDimensions base = super.getDimensions(pose);
        if (this.isGiant() && base.height > 0.01f) {
            if (this.getVariant().hasSusanoo()) {
                return net.minecraft.world.entity.EntityDimensions.scalable(
                        com.sekwah.narutomod.util.GiantForm.SUSANOO_WIDTH, COMPLETE_BODY_HEIGHT);
            }
            return base.scale(COMPLETE_BODY_HEIGHT / base.height);
        }
        return base;
    }

    /**
     * A hitbox that size will clip terrain constantly. The wielder is sealed inside a shell
     * of chakra, so being pressed against a hillside is not what kills them.
     */
    @Override
    public boolean isInWall() {
        return !this.isGiant() && super.isInWall();
    }

    /** Nothing staggers the Complete Body, same rule the player's stage 4 plays by. */
    @Override
    public void knockback(double strength, double x, double z) {
        if (this.isGiant()) {
            return;
        }
        super.knockback(strength, x, z);
    }

    private static int chakraCapacity(MangekyoBossVariant variant) {
        return 200 + 12 * BossSpawnProgression.minimumRank(variant);
    }

    public boolean canUseChakra(float amount) {
        return this.chakra.canSpend(amount);
    }

    public boolean isChakraExhausted() {
        return this.chakra.exhausted();
    }

    public boolean useChakra(float amount) {
        if (!this.chakra.spend(amount)) {
            return false;
        }
        if (isChakraExhausted()) {
            BossExhaustionFeedback.emit(this);
        }
        return true;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.jutsuGoal = new BossJutsuGoal(this);
        this.goalSelector.addGoal(1, this.jutsuGoal);
        // Above the melee chase and holding the same MOVE flag, so it can genuinely pull the
        // boss back out to throwing distance instead of being overruled by it every tick.
        this.goalSelector.addGoal(2, new com.sekwah.narutomod.entity.goal.BossRepositionGoal(this));
        // Between the stand-off and the chase: closing a gap is a bound, not a jog.
        this.goalSelector.addGoal(2,
                new com.sekwah.narutomod.entity.goal.NinjaLeapGoal(this, 1.25D, 0.6D));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.15D, true));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7D));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0F));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                target -> !naturalEncounter || BossSpawnProgression.rank(target)
                        >= BossSpawnProgression.minimumRank(getVariant())));
    }

    public static AttributeSupplier.Builder createAttributes() {
        // Overwritten per wielder in applyVariant — these are the shared baseline.
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 260.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.32D)
                .add(Attributes.ATTACK_DAMAGE, 12.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8D)
                .add(Attributes.FOLLOW_RANGE, 40.0D);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            if (this.getVariant() == MangekyoBossVariant.KONAN) {
                this.lastPaperWings = this.paperWings;
                this.paperWings = net.minecraft.util.Mth.clamp(this.paperWings
                        + (this.getCastPose() == CastPose.PAPER_WINGS ? .19f : -.12f), 0, 1);
            }
            return;
        }
        NinjaMobMovement.tickWaterWalk(this);
        // The lockout runs down whether or not a shell is up - it is the wait imposed by the
        // last one breaking, and it is the window the fight is won in.
        if (this.susanooBrokenTicks > 0) {
            this.susanooBrokenTicks--;
        }
        if (this.phaseGuardTicks > 0) this.phaseGuardTicks--;
        this.chakra.tick(isFighting());
        if (this.phaseTicks > 0) {
            this.phaseTicks--;
            if (this.phaseTicks == 0) {
                this.kamuiSignal(com.sekwah.narutomod.util.KamuiPhaseWindow.Stage.SEALED);
            } else if (this.phaseTicks % 4 == 0) {
                this.kamuiSignal(com.sekwah.narutomod.util.KamuiPhaseWindow.Stage.PHASED);
            }
        }
        if (this.phaseCooldown > 0) {
            this.phaseCooldown--;
        }
        if (this.getVariant() == MangekyoBossVariant.HASHIRAMA) {
            this.tickSenjuRegeneration();
        }
        // The shell rises as the fight turns against them, exactly like a player's Susanoo
        // ramping with the power meter - here it tracks missing health instead. The Uchiha
        // grow a Susanoo, Naruto grows the fox; the missing-nin have neither and fight flat.
        if (!this.getVariant().transforms()) {
            return;
        }
        this.tickTransformation();
    }

    private boolean isFighting() {
        return this.getTarget() != null && this.getTarget().isAlive();
    }

    private void suspendChakraForm() {
        if (this.getSusanooStage() == 0) {
            return;
        }
        this.suspendedShellFraction = this.getSusanooDurability() / this.getSusanooMaxDurability();
        this.setSusanooStage(0);
        if (this.getVariant().hasKuramaCloak()) {
            this.removeEffect(net.minecraft.world.effect.MobEffects.REGENERATION);
        }
    }

    /**
     * The escalation ladder every transforming boss shares.
     *
     * The stage byte was written for Susanoo, but it is really just "how far into the fight
     * is this wielder" - so Naruto rides the same four steps with the fox instead of the
     * shell, and the giant at the end reuses the Complete Body machinery wholesale. Keeping
     * one field means the hitbox growth, the NBT, the client refresh and the render layers
     * all stay in step instead of being reimplemented per character.
     */
    private void tickTransformation() {
        if (this.getVariant().hasSusanoo()) {
            this.tickSusanooTransformation();
            return;
        }
        if (this.getVariant().hasKuramaCloak()) {
            this.tickKuramaTransformation();
            return;
        }
        // The phase is what the fight has actually done to this wielder; the stage is the form
        // being shown. They are the same number except when there is no headroom for the
        // giant, where the phase runs ahead until the sky opens up.
        int stage = this.phase;
        int current = this.getSusanooStage();
        boolean chakraForm = this.getVariant().hasSandCloak();
        if (chakraForm && (!isFighting() || isChakraExhausted()
                || current > 0 && this.tickCount % 20 == 0 && !useChakra(3 + 2 * current))) {
            suspendChakraForm();
            return;
        }
        // Only the transition INTO the giant is gated on space. Once it is standing, walking
        // under a ledge must not fold it back down - that would flicker the hitbox every
        // few ticks and make the fight unreadable.
        if (stage >= 4 && current < 4 && this.getVariant().hasGiantForm()
                && !hasRoomForCompleteBody()) {
            stage = 3;
        }
        // Gated on the transition ACTUALLY happening. A wanted stage the setter refuses -
        // which is every tick of a three-minute shatter lockout - used to run the entry
        // effects anyway, twenty times a second: Naruto and the puppeteers replenished their
        // summons, Kakuzu healed, and thirty particles a tick poured out of a boss that had
        // just lost its shell. It made losing the Susanoo a reward.
        int entryCost = 20 + 8 * stage;
        boolean canChange = !chakraForm || stage < current || this.susanooBrokenTicks == 0 && stage > current
                && canUseChakra(BossChakraReserve.NINJA_CAST_FLOOR + entryCost) && useChakra(entryCost);
        if (stage != current && canChange && this.setSusanooStage(stage)) {
            if (chakraForm && current == 0 && stage > 0) {
                this.setSusanooDurability(this.getSusanooMaxDurability() * this.suspendedShellFraction);
                this.suspendedShellFraction = 1f;
            }
            if (stage > 0 && this.level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        this.getX(), this.getY() + this.getBbHeight() * 0.6, this.getZ(),
                        30, 0.6, 0.9, 0.6, 0.03);
            }
        }
        if (this.getSusanooStage() == stage && stage > this.highestAnnouncedStage
                && (chakraForm || useChakra(entryCost))) {
            this.highestAnnouncedStage = stage;
            this.onStageEntered(stage);
        }

        if (this.isGiant() && this.tickCount % CRUSH_INTERVAL == 0 && useChakra(4)) {
            crushUnderfoot();
        }
    }

    private void tickKuramaTransformation() {
        int current = this.getSusanooStage();
        int next = this.kuramaPressure.tick(this.phase, current, this.isFighting(), this::hasRoomForCompleteBody);
        if (current == next || !this.setSusanooStage(next)) return;
        this.updateKuramaBuffs(next);
        if (next > this.highestAnnouncedStage) {
            this.highestAnnouncedStage = next;
            this.onStageEntered(next);
        }
    }

    private void updateKuramaBuffs(int stage) {
        this.removeEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST);
        this.removeEffect(net.minecraft.world.effect.MobEffects.REGENERATION);
        this.removeEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED);
        this.removeEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE);
        if (stage > 0) {
            this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 99999, (stage - 1) / 2, false, false));
            this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, 99999, stage - 1, false, false));
            this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 99999, Math.min(stage - 1, 2), false, false));
        }
        if (stage >= 3) {
            this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.REGENERATION, 99999, 1, false, false));
        }
    }

    private void tickSusanooTransformation() {
        var current = SusanooForm.fromId(this.getSusanooStage());
        if (!isFighting() || isChakraExhausted() || current != SusanooForm.NONE && this.tickCount % 20 == 0
                && !useChakra(3 + 2 * current.combatTier())) {
            suspendChakraForm();
            return;
        }
        var target = SusanooForm.forBossPhase(this.phase, this.getVariant() == MangekyoBossVariant.ITACHI);
        if (current != target && (current == SusanooForm.NONE || this.getSusanooStageAge() >= 14)) {
            advanceSusanoo(current, target);
        }
        if (this.getSusanooStage() == target.id() && this.phase > this.highestAnnouncedStage) {
            this.highestAnnouncedStage = this.phase;
            this.onStageEntered(this.phase);
        }
    }

    private void advanceSusanoo(SusanooForm current, SusanooForm target) {
        var next = current.stepToward(target);
        if (next.ordinal() > current.ordinal()) {
            if (this.isSusanooBroken() || next == SusanooForm.PERFECT && !hasRoomForCompleteBody()) return;
            if (current == SusanooForm.NONE && this.susanooBrokenPhase >= 0) {
                next = target.stepToward(SusanooForm.NONE);
            }
            int entry = next == target ? 20 + 8 * this.phase : current == SusanooForm.NONE ? 12 : 0;
            if (entry > 0 && (!canUseChakra(BossChakraReserve.NINJA_CAST_FLOOR + entry) || !useChakra(entry))) return;
        }
        if (setSusanooStage(next.id()) && current == SusanooForm.NONE && next != SusanooForm.NONE) {
            this.setSusanooDurability(this.getSusanooMaxDurability() * this.suspendedShellFraction);
            this.suspendedShellFraction = 1;
            this.susanooBrokenPhase = -1;
        }
    }

    private boolean absorbWithKamui(DamageSource source) {
        if (this.getVariant() != MangekyoBossVariant.OBITO || source.isCreativePlayer()
                || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
                || (source.getEntity() == null && !source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE))) {
            return false;
        }
        return this.isKamuiPhased() || (this.random.nextFloat() <= KAMUI_PHASE_CHANCE && this.beginKamuiPhase());
    }

    public boolean isKamuiPhased() {
        return this.phaseTicks > 0 && this.getVariant() == MangekyoBossVariant.OBITO;
    }

    public boolean beginKamuiPhase() {
        if (!(this.level() instanceof ServerLevel level) || this.getVariant() != MangekyoBossVariant.OBITO
                || this.phaseCooldown > 0 || this.phaseTicks > 0 || !this.useChakra(KAMUI_PHASE_COST)) {
            return false;
        }
        this.phaseTicks = KAMUI_PHASE_TICKS;
        this.phaseCooldown = KAMUI_PHASE_COOLDOWN;
        this.kamuiSignal(com.sekwah.narutomod.util.KamuiPhaseWindow.Stage.PHASED);
        level.playSound(null, this.blockPosition(), com.sekwah.narutomod.sounds.NarutoSounds.KAMUI_FOLD.get(),
                net.minecraft.sounds.SoundSource.HOSTILE, 0.78f, 0.89f);
        return true;
    }

    private void kamuiSignal(com.sekwah.narutomod.util.KamuiPhaseWindow.Stage stage) {
        if (this.level() instanceof ServerLevel level) {
            var packet = new com.sekwah.narutomod.network.s2c.KamuiPhasePacket(level.dimension().location(),
                    this.getId(), stage, KAMUI_PHASE_TICKS - this.phaseTicks, this.position(), net.minecraft.world.phys.Vec3.ZERO);
            com.sekwah.narutomod.network.PacketHandler.sendNear(packet, level, this.position(), 40);
        }
    }

    /**
     * Heals Hashirama once per threshold crossed. Guaranteed rather than rolled: an ability
     * that only sometimes fires is not what made him unkillable, and leaving it to chance is
     * what left him softer than Madara despite the bigger health bar.
     */
    private void tickSenjuRegeneration() {
        if (this.senjuHealsUsed >= SENJU_HEAL_THRESHOLDS.length) {
            return;
        }
        float fraction = this.getHealth() / this.getMaxHealth();
        if (fraction > SENJU_HEAL_THRESHOLDS[this.senjuHealsUsed] || !this.useChakra(55)) {
            return;
        }
        this.senjuHealsUsed++;
        this.heal(this.getMaxHealth() * SENJU_HEAL_FRACTION);
        this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                net.minecraft.world.effect.MobEffects.REGENERATION, 6 * 20, 1, false, true));
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.COMPOSTER,
                    this.getX(), this.getY() + this.getBbHeight() * 0.5, this.getZ(),
                    50, 0.6, 1.0, 0.6, 0.05);
            serverLevel.playSound(null, this.blockPosition(),
                    net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE,
                    net.minecraft.sounds.SoundSource.HOSTILE, 1.6f, 1.3f);
        }
    }

    private boolean hasRoomForCompleteBody() {
        if (this.getVariant().hasSusanoo()) {
            return com.sekwah.narutomod.util.GiantForm.canRaiseSusanoo(this);
        }
        net.minecraft.core.BlockPos base = this.blockPosition();
        for (int dy = 2; dy <= COMPLETE_BODY_HEADROOM; dy++) {
            if (!this.level().getBlockState(base.above(dy)).isAir()) {
                return false;
            }
        }
        return true;
    }

    /**
     * At this size the wielder's own reach is irrelevant - the avatar itself is the weapon,
     * and anything standing in its footprint gets stamped on. Mirrors the crush aura the
     * player's Complete Body uses, for the same reason: a giant that can only hit what a
     * man could reach does not read as a giant.
     */
    /** A shadow clone or a puppet this wielder put on the field. */
    public boolean isOwnSummon(net.minecraft.world.entity.LivingEntity candidate) {
        java.util.UUID self = this.getUUID();
        if (candidate instanceof ShadowCloneEntity clone) {
            return clone.getOwnerUUID().map(self::equals).orElse(false);
        }
        if (candidate instanceof PuppetEntity puppet) {
            return puppet.getOwnerUUID().map(self::equals).orElse(false);
        }
        return false;
    }

    private void crushUnderfoot() {
        net.minecraft.world.phys.AABB footprint = new net.minecraft.world.phys.AABB(
                this.getX() - CRUSH_RADIUS, this.getY() - 1, this.getZ() - CRUSH_RADIUS,
                this.getX() + CRUSH_RADIUS, this.getY() + 4, this.getZ() + CRUSH_RADIUS);
        float damage = this.getVariant().attackDamage() * 1.6f;
        for (net.minecraft.world.entity.LivingEntity caught : this.level().getEntitiesOfClass(
                net.minecraft.world.entity.LivingEntity.class, footprint,
                // Not its own summons: a Naruto in the Kurama avatar was stamping on the very
                // clones his escalation had just put on the field.
                entity -> entity != this && entity.isAlive() && !this.isOwnSummon(entity))) {
            caught.hurt(this.damageSources().mobAttack(this), damage);
            net.minecraft.world.phys.Vec3 push = caught.position().subtract(this.position())
                    .normalize().scale(1.1).add(0, 0.45, 0);
            caught.setDeltaMovement(caught.getDeltaMovement().add(push));
            caught.hurtMarked = true;
        }
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.EXPLOSION,
                    this.getX(), this.getY() + 0.2, this.getZ(), 3, CRUSH_RADIUS * 0.5, 0.2,
                    CRUSH_RADIUS * 0.5, 0.0);
        }
    }

    /**
     * Everything that happens the moment a wielder steps up a stage: the buffs that make the
     * new form mean something, the announcement, and for Naruto the clones that come with it.
     *
     * Buffs are transient effects rather than permanent attribute edits so that a boss which
     * somehow drops back a stage does not keep them, and so a relog cannot stack them twice.
     */
    private void onStageEntered(int stage) {
        if (stage <= 0) {
            return;
        }
        MangekyoBossVariant variant = this.getVariant();

        // The baseline every wielder gets: a little faster and a little harder to put down
        // each time the fight turns. Deliberately mild - it is the floor under the signature
        // escalation below, not a replacement for it. Transient rather than an attribute edit
        // so a relog cannot stack two copies.
        if (!variant.hasKuramaCloak()) {
            this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 99999, (stage - 1) / 2, false, false));
        }
        if (!variant.hasSusanoo() && !variant.hasKuramaCloak()) {
            // Susanoo carriers already have the damage sponge; giving them this on top would
            // double-count the same idea.
            this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 99999,
                    Math.min(stage - 1, 2), false, false));
        }

        applySignatureEscalation(variant, stage);
        announceStage(variant, stage);
    }

    /**
     * What reaching a new stage actually means for this particular wielder.
     *
     * Each of these is the thing the character reaches for when they start losing, so the
     * fight has the same shape as the one in the show: a first gear that works, and then
     * something worse when it stops working.
     */
    private void applySignatureEscalation(MangekyoBossVariant variant, int stage) {
        int amplifier = stage - 1;
        switch (variant) {
            case NARUTO -> this.summonShadowClones(stage + 1);
            // Sage Mode: senjutsu makes every strike land like a tree falling.
            case HASHIRAMA -> this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, 99999, amplifier, false, false));
            // Kakashi opens the Mangekyo late, and from then on he phases like Obito.
            case KAKASHI -> {
                if (stage >= 3) {
                    this.kamuiUnlocked = true;
                }
                this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 99999, amplifier, false, false));
            }
            // The Byakugan does not make her stronger, it makes her impossible to miss with.
            case HINATA -> this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, 99999, amplifier, false, false));
            // Shikamaru buys time rather than power - he gets harder to corner.
            case SHIKAMARU -> this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 99999, amplifier, false, false));
            // Samehada feeds him: the longer it goes, the faster he comes back.
            case KISAME -> this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.REGENERATION, 99999, Math.min(amplifier, 2), false, false));
            // Silent Killing: the mist thickens and he stops being visible in it.
            case ZABUZA -> {
                if (stage >= 3) {
                    this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.INVISIBILITY, 99999, 0, false, false));
                }
                this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, 99999, amplifier, false, false));
            }
            // Hidan's ritual runs on his own blood - the worse it goes for him, the worse
            // it goes for you.
            case HIDAN -> this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, 99999, stage, false, false));
            // Sasori does not fight with his hands. Each stage he reaches into the collection
            // and puts another puppet on the field - Karasu, then Sanshouo, then the Third
            // Kazekage, and finally the Hundred, which is where he stops being a person in
            // the fight at all. Without this he was a man throwing senbon, which is the one
            // thing the character is not.
            case SASORI -> this.summonPuppet(PuppetVariant.forSasoriStage(stage));
            // Kankuro fights the same way his teacher does, with a smaller collection.
            case KANKURO -> this.summonPuppet(stage >= 3
                    ? PuppetVariant.HUNDRED : PuppetVariant.KARASU);
            /*
             * Might Guy opens a gate each time he is pushed, and the last one is the one that
             * kills him. Speed and damage climb far past anything else on the roster, and the
             * wither is the cost - a Guy left alone long enough at stage 4 burns himself out,
             * which is exactly how the technique is supposed to end.
             */
            case MIGHT_GUY -> {
                this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, 99999, stage, false, false));
                this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 99999, stage, false, false));
                if (stage >= 4) {
                    this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.WITHER, 99999, 0, false, false));
                }
            }
            /*
             * Kakuzu has five hearts, so he does not stay dead the way other people do: every
             * step down the ladder puts one back. It is not regeneration - it is a lump of
             * health returning at the moment you thought you had him.
             */
            case KAKUZU -> {
                this.heal(this.getMaxHealth() * 0.18f);
                this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, 99999, amplifier, false, false));
            }
            // A medic's stored chakra: she comes back from further down than she should.
            case SAKURA -> {
                this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, 99999, amplifier, false, false));
                if (stage >= 3) {
                    this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.REGENERATION, 99999, 0, false, false));
                }
            }
            // Haku does not get stronger, he gets harder to touch.
            case HAKU -> this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 99999, stage, false, false));
            // There is always another Zetsu. Being hurt is how they multiply.
            case WHITE_ZETSU -> this.summonShadowClones(stage);
            // More sand leaves the gourd every time he is pushed, so the shield thickens
            // (see blockedBySand) and the sand starts carrying him instead of the ground.
            case GAARA -> {
                this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, 99999, amplifier, false, false));
                if (stage >= 2) {
                    // Sand Levitation: he stops walking anywhere he does not want to.
                    this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.SLOW_FALLING, 99999, 0, false, false));
                    this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.JUMP, 99999, 2, false, false));
                }
            }
            default -> this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, 99999, amplifier, false, false));
        }
    }

    /** Announces the final form; the earlier steps speak for themselves through the buffs. */
    private void announceStage(MangekyoBossVariant variant, int stage) {
        if (stage < 4 || !(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        boolean kurama = variant.hasKuramaCloak();
        boolean sand = variant.hasSandCloak();
        String key = kurama ? "mangekyo.boss.kuramaavatar"
                : sand ? "mangekyo.boss.shukaku"
                : variant == MangekyoBossVariant.ITACHI ? "mangekyo.boss.armoredsusanoo"
                : variant.hasSusanoo() ? "mangekyo.boss.completebody"
                : "mangekyo.boss.finalform";
        serverLevel.playSound(null, this.blockPosition(),
                kurama || sand ? net.minecraft.sounds.SoundEvents.ENDER_DRAGON_GROWL
                        : net.minecraft.sounds.SoundEvents.WITHER_SPAWN,
                net.minecraft.sounds.SoundSource.HOSTILE, 3.0f, kurama ? 0.5f : sand ? 0.8f : 0.6f);
        Component message = Component.translatable(key,
                        Component.translatable(variant.translationKey())
                                .withStyle(net.minecraft.ChatFormatting.RED))
                .withStyle(net.minecraft.ChatFormatting.DARK_RED);
        for (net.minecraft.server.level.ServerPlayer player : serverLevel.players()) {
            if (player.blockPosition().closerThan(this.blockPosition(), 80)) {
                player.displayClientMessage(message, false);
            }
        }
    }

    /**
     * Real Shadow Clones, as separate entities you can cut down one at a time.
     *
     * The rotation's clone flurry is a damage pattern with particles - fine as a flourish,
     * useless as the technique Naruto is actually known for, because there is nothing there
     * to fight. These are the entity, hostile to players, scaled off their summoner so they
     * stay a threat without being a second boss each.
     */
    public void summonShadowClones(int count) {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        // Hard ceiling: a jinchuriki who has escalated three times must not leave a standing
        // army behind, and the clone entity has no cap of its own.
        int spawning = Math.min(count, this.shadowCloneRoom(serverLevel));

        for (int i = 0; i < spawning; i++) {
            double angle = (Math.PI * 2 * i) / Math.max(1, spawning) + this.random.nextDouble();
            ShadowCloneEntity clone = new ShadowCloneEntity(
                    com.sekwah.narutomod.entity.NarutoEntities.SHADOW_CLONE.get(), serverLevel);
            clone.moveTo(this.getX() + Math.cos(angle) * 2.5, this.getY(),
                    this.getZ() + Math.sin(angle) * 2.5, this.getYRot(), 0);
            clone.setOwner(this);
            // A boss is not a Player, so the renderer's getPlayerByUUID lookup can never find
            // it and every one of these came out wearing Steve. Hand the clone the wielder's
            // own skin instead.
            clone.setBossVariant(this.getVariant());
            clone.makeHostileToPlayers(BOSS_CLONE_HEALTH,
                    this.getVariant().attackDamage() * BOSS_CLONE_DAMAGE_SHARE);
            serverLevel.addFreshEntity(clone);
            serverLevel.sendParticles(ParticleTypes.CLOUD,
                    clone.getX(), clone.getY() + 1.0, clone.getZ(), 20, 0.4, 0.6, 0.4, 0.02);
        }
        if (spawning > 0) {
            serverLevel.playSound(null, this.blockPosition(),
                    net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_STRONG,
                    net.minecraft.sounds.SoundSource.HOSTILE, 1.6f, 1.2f);
        }
    }

    public boolean hasShadowCloneRoom() {
        return this.level() instanceof ServerLevel world && this.shadowCloneRoom(world) > 0;
    }

    private int shadowCloneRoom(ServerLevel world) {
        int existing = world.getEntities(NarutoEntities.SHADOW_CLONE.get(),
                clone -> clone.isAlive() && clone.getOwnerUUID().map(this.getUUID()::equals).orElse(false)).size();
        return Math.max(0, MAX_BOSS_CLONES - existing);
    }

    /** Standing limit on a puppeteer's collection, for the same reason clones have one. */
    private static final int MAX_BOSS_PUPPETS = 7;

    /**
     * Puts one of Sasori's puppets on the field, on his strings.
     *
     * The Hundred arrive in fours because that is the whole idea of them; everything else is
     * a single piece. Capped like the clones are - a fight that runs long must not leave a
     * standing army behind it.
     */
    public void summonPuppet(PuppetVariant variant) {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        int spawning = Math.min(variant.summonCount(), this.puppetRoom(serverLevel));

        for (int i = 0; i < spawning; i++) {
            double angle = (Math.PI * 2 * i) / Math.max(1, spawning) + this.random.nextDouble();
            double reach = 2.5 + variant.getWidth();
            PuppetEntity puppet = new PuppetEntity(
                    com.sekwah.narutomod.entity.NarutoEntities.PUPPET.get(), serverLevel);
            puppet.moveTo(this.getX() + Math.cos(angle) * reach, this.getY(),
                    this.getZ() + Math.sin(angle) * reach, this.getYRot(), 0);
            puppet.setOwner(this);
            // Order matters: setVariant rewrites max health, so the top-up comes after it.
            puppet.setVariant(variant);
            puppet.setHealth(puppet.getMaxHealth());
            puppet.setCustomName(Component.literal(variant.getDisplayName()));
            serverLevel.addFreshEntity(puppet);
            serverLevel.sendParticles(ParticleTypes.CLOUD,
                    puppet.getX(), puppet.getY() + 1.0, puppet.getZ(), 24, 0.5, 0.7, 0.5, 0.02);
        }
        if (spawning > 0) {
            serverLevel.playSound(null, this.blockPosition(),
                    net.minecraft.sounds.SoundEvents.WOOD_PLACE,
                    net.minecraft.sounds.SoundSource.HOSTILE, 1.8f, 0.7f);
        }
    }

    public boolean hasPuppetRoom() {
        return this.level() instanceof ServerLevel world && this.puppetRoom(world) > 0;
    }

    private int puppetRoom(ServerLevel world) {
        int existing = world.getEntities(NarutoEntities.PUPPET.get(),
                puppet -> puppet.isAlive() && puppet.getOwnerUUID().map(this.getUUID()::equals).orElse(false)).size();
        return Math.max(0, MAX_BOSS_PUPPETS - existing);
    }

    /**
     * Picks which wielder this is and announces the sighting. Runs for natural spawns, so
     * the boss now arrives through the ordinary mob-spawning pipeline (rare weight in the
     * biome modifier) instead of a bespoke timer.
     */
    @javax.annotation.Nullable
    @Override
    public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(
            net.minecraft.world.level.ServerLevelAccessor level,
            net.minecraft.world.DifficultyInstance difficulty,
            net.minecraft.world.entity.MobSpawnType reason,
            @javax.annotation.Nullable net.minecraft.world.entity.SpawnGroupData data,
            @javax.annotation.Nullable CompoundTag tag) {
        this.naturalEncounter = BossSpawnProgression.isAmbient(reason);
        var variantRoll = this.naturalEncounter
                ? BossSpawnProgression.rollNinja(level.getRandom(), BossSpawnProgression.nearbyRank(
                        level, this.blockPosition(), BossSpawnProgression.FIRST_NINJA_RANK))
                : java.util.Optional.of(MangekyoBossVariant.weightedRandom(level.getRandom()));
        if (variantRoll.isEmpty()) {
            this.setSpawnCancelled(true);
            return data;
        }
        MangekyoBossVariant variant = variantRoll.get();
        this.applyVariant(variant);
        this.spawnAdmissionPending = this.naturalEncounter;
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    public boolean takeSpawnAdmission() {
        boolean pending = this.spawnAdmissionPending;
        this.spawnAdmissionPending = false;
        return pending;
    }

    public boolean isNaturalEncounter() {
        return this.naturalEncounter;
    }

    /** Everyone nearby should know an S-rank just walked into the region. */
    public void announceSighting(MangekyoBossVariant variant) {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        // Coordinates are handed over deliberately: without them a 160-block search radius
        // in forest or hills means the announcement just taunts the player.
        Component message = Component.translatable("mangekyo.boss.sighted",
                        Component.translatable(variant.translationKey())
                                .withStyle(net.minecraft.ChatFormatting.RED),
                        Component.literal(this.blockPosition().getX() + ", "
                                        + this.blockPosition().getY() + ", "
                                        + this.blockPosition().getZ())
                                .withStyle(net.minecraft.ChatFormatting.GOLD))
                .withStyle(net.minecraft.ChatFormatting.DARK_RED);
        for (net.minecraft.server.level.ServerPlayer player : serverLevel.players()) {
            if (player.blockPosition().closerThan(this.blockPosition(), 160)) {
                player.displayClientMessage(message, false);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isPhaseChanging() && this.isFightDamage(source)) {
            return false;
        }
        if (source.getEntity() instanceof Player) {
            this.engagedByPlayer = true;
        }
        if (this.absorbWithKamui(source)) {
            return false;
        }
        int stage = this.getSusanooStage();
        if (stage > 0 && this.getVariant().hasSusanoo() && !source.isCreativePlayer()) {
            float durability = this.getSusanooDurability();
            if (durability > 0f) {
                if (amount < durability) {
                    this.setSusanooDurability(durability - amount);
                    this.onSusanooStruck(source, false);
                    return false;
                }
                this.setSusanooDurability(0f);
                this.onSusanooStruck(source, true);
                this.shatterSusanoo();
                amount -= durability;
                if (amount <= 0f) {
                    return false;
                }
            }
        }
        if (this.blockedBySand(source, stage)) {
            return false;
        }
        return super.hurt(source, amount);
    }

    public boolean isPhaseChanging() {
        return this.phaseGuardTicks > 0;
    }

    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        return !this.isPhaseChanging() && super.doHurtTarget(target);
    }

    public boolean canStartJutsu() {
        return !this.isPhaseChanging() && this.level().getGameTime() >= this.nextJutsuTick;
    }

    public void interruptTelegraph(int silence) {
        if (!this.isPhaseChanging() && this.jutsuGoal != null) {
            this.jutsuGoal.cancelPendingCast();
            this.deferJutsu(silence);
        }
    }

    public void deferJutsu(int ticks) {
        this.nextJutsuTick = Math.max(this.nextJutsuTick, this.level().getGameTime() + ticks);
    }

    public boolean handlePhaseDamage(DamageSource source, float damage) {
        if (this.level().isClientSide || !this.isFightDamage(source)) return false;
        if (this.isPhaseChanging()) return true;
        if (!BossPhaseRules.advances(this.phase, this.getVariant().phaseCount(), this.getHealth(), damage, true)) return false;
        this.advancePhase();
        return true;
    }

    private boolean isFightDamage(DamageSource source) {
        return !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
                && source.getEntity() instanceof net.minecraft.world.entity.LivingEntity attacker && attacker != this;
    }

    /**
     * Knocked down, back up, and harder than before.
     *
     * The health pool is rewritten rather than healed so each phase reads as its own bar: the
     * player sees it empty, sees the transformation, and starts again on a longer one.
     */
    private void advancePhase() {
        this.phase++;
        this.phaseGuardTicks = BossPhaseRules.TRANSITION_TICKS;
        this.deferJutsu(BossPhaseRules.TRANSITION_TICKS + BossCastRhythm.MIN_RECOVERY_TICKS);
        this.getNavigation().stop();
        com.sekwah.narutomod.events.SusanooCombat.cancel(this);
        com.sekwah.narutomod.events.YasakaVolleyEvents.cancel(this);
        this.applyPhaseHealth();

        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
                    this.getX(), this.getY() + this.getBbHeight() * 0.6, this.getZ(),
                    80, 0.8, 1.2, 0.8, 0.35);
            serverLevel.playSound(null, this.blockPosition(),
                    net.minecraft.sounds.SoundEvents.TOTEM_USE,
                    net.minecraft.sounds.SoundSource.HOSTILE, 2.0f, 0.6f);
        }
        // Brief mercy window so the phase change is readable instead of being eaten by the
        // same combo that ended the last one.
    }

    /** Sets the pool for the current phase and fills it. */
    private void applyPhaseHealth() {
        int index = Math.min(Math.max(this.phase, 0), PHASE_MAX_HEALTH.length - 1);
        float pool = this.getVariant().maxHealth() * PHASE_MAX_HEALTH[index];
        net.minecraft.world.entity.ai.attributes.AttributeInstance maxHealth =
                this.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(pool);
        }
        this.setHealth(this.getMaxHealth());
    }

    /** Odds the Shield of Sand catches a blow, by escalation stage. */
    private static final float[] SAND_SHIELD_CHANCE = {0.30f, 0.38f, 0.46f, 0.54f, 0.62f};

    /**
     * The Shield of Sand: it moves without being told to, and it stops what he never saw.
     *
     * Written as a chance to negate a hit outright rather than as flat damage reduction,
     * because that is what it does in the story and because it plays differently: a
     * percentage shave is invisible, while a blow that simply does not land is something you
     * see and learn to work around. Never blocks starvation, drowning or a creative player.
     */
    private boolean blockedBySand(DamageSource source, int stage) {
        if (!this.getVariant().hasAutomaticDefence() || source.isCreativePlayer()) {
            return false;
        }
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR)) {
            return false;
        }
        float chance = SAND_SHIELD_CHANCE[Math.min(stage, SAND_SHIELD_CHANCE.length - 1)];
        if (this.random.nextFloat() >= chance || !this.useChakra(8 + 2 * stage)) {
            return false;
        }
        if (this.level() instanceof ServerLevel serverLevel) {
            com.sekwah.narutomod.util.NarutoParticles.spawnRing(serverLevel,
                    this.position().add(0, this.getBbHeight() * 0.5, 0), 1.4, 20, SAND_TAN);
            serverLevel.playSound(null, this.blockPosition(),
                    net.minecraft.sounds.SoundEvents.SAND_BREAK,
                    net.minecraft.sounds.SoundSource.HOSTILE, 1.0f, 0.7f);
        }
        return true;
    }

    private static final net.minecraft.core.particles.DustParticleOptions SAND_TAN =
            new net.minecraft.core.particles.DustParticleOptions(
                    new org.joml.Vector3f(0.85F, 0.75F, 0.45F), 1.2F);

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return !this.engagedByPlayer;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Variant", this.getVariantId());
        tag.putByte("SusanooStage", (byte) this.getSusanooStage());
        tag.putInt("Phase", this.phase);
        this.chakra.save(tag);
        if (this.getVariant().hasKuramaCloak()) this.kuramaPressure.save(tag);
        tag.putBoolean("NaturalEncounter", this.naturalEncounter);
        tag.putInt("HighestAnnouncedStage", this.highestAnnouncedStage);
        tag.putFloat("SuspendedShellFraction", this.suspendedShellFraction);
        tag.putInt("SenjuHealsUsed", this.senjuHealsUsed);
        tag.putBoolean("KamuiUnlocked", this.kamuiUnlocked);
        tag.putBoolean("EngagedByPlayer", this.engagedByPlayer);
        // The shell's own state. Without these a relog handed the boss a fresh Susanoo, or
        // cancelled a shatter lockout that had thirty seconds left - either way the fight the
        // player had been winning was quietly reset by a chunk boundary.
        tag.putFloat("SusanooDurability", this.susanooDurability);
        tag.putInt("SusanooBrokenTicks", this.susanooBrokenTicks);
        tag.putInt("SusanooBrokenPhase", this.susanooBrokenPhase);
        tag.putInt("BossPhaseGuard", this.phaseGuardTicks);
        tag.putBoolean("SignatureSpent", this.signatureSpent);
        tag.putLong("BossNextJutsuTick", this.nextJutsuTick);
        tag.putInt("PhaseCooldown", this.phaseCooldown);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(VARIANT, tag.getByte("Variant"));
        this.migrateSignatureWeapon();
        this.setSusanooStage(tag.getByte("SusanooStage"));
        // Falls back to the stage for bosses saved before phases existed, so a fight already
        // in progress in an old world does not restart from a full first bar.
        int savedPhase = tag.contains("Phase") ? tag.getInt("Phase") : tag.getByte("SusanooStage");
        this.phase = net.minecraft.util.Mth.clamp(savedPhase, 0, this.getVariant().phaseCount() - 1);
        this.chakra.reset(chakraCapacity(this.getVariant()));
        this.chakra.load(tag);
        if (this.getVariant().hasKuramaCloak()) this.kuramaPressure.load(tag);
        this.naturalEncounter = tag.getBoolean("NaturalEncounter");
        this.highestAnnouncedStage = tag.contains("HighestAnnouncedStage")
                ? tag.getInt("HighestAnnouncedStage") : Math.min(this.phase, 4);
        this.suspendedShellFraction = tag.contains("SuspendedShellFraction")
                ? net.minecraft.util.Mth.clamp(tag.getFloat("SuspendedShellFraction"), 0f, 1f) : 1f;
        // Persisted so relogging mid-fight cannot hand Hashirama his heals back.
        this.senjuHealsUsed = tag.getInt("SenjuHealsUsed");
        this.kamuiUnlocked = tag.getBoolean("KamuiUnlocked");
        this.engagedByPlayer = tag.getBoolean("EngagedByPlayer");
        this.susanooBrokenTicks = net.minecraft.util.Mth.clamp(tag.getInt("SusanooBrokenTicks"), 0, BossPhaseRules.SHELL_BREAK_TICKS);
        this.susanooBrokenPhase = tag.contains("SusanooBrokenPhase")
                ? net.minecraft.util.Mth.clamp(tag.getInt("SusanooBrokenPhase"), -1, this.phase) : -1;
        this.phaseGuardTicks = net.minecraft.util.Mth.clamp(tag.getInt("BossPhaseGuard"), 0, BossPhaseRules.TRANSITION_TICKS);
        this.signatureSpent = tag.getBoolean("SignatureSpent");
        this.nextJutsuTick = Math.min(tag.getLong("BossNextJutsuTick"), this.level().getGameTime() + 600);
        this.phaseCooldown = tag.getInt("PhaseCooldown");
        // Read AFTER setSusanooStage above, which recomputes durability from the stage change
        // and would otherwise overwrite the saved value with a full shell.
        this.susanooDurability = this.getSusanooMaxDurability();
        if (tag.contains("SusanooDurability")) {
            int savedMaximum = SusanooForm.fromId(tag.getByte("SusanooStage")).integrity();
            this.susanooDurability *= net.minecraft.util.Mth.clamp(tag.getFloat("SusanooDurability") / Math.max(1, savedMaximum), 0, 1);
        }
        this.syncShellIntegrity();
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
