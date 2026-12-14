package com.sekwah.narutomod.entity;

import com.sekwah.narutomod.NarutoMod;
import com.sekwah.narutomod.sounds.NarutoSounds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.List;

/**
 * Physical profiles for the eight roaming beasts and Kurama's separate trial.
 * Preserve numeric IDs for saves and network data; add new variants at the end.
 */
public enum TailedBeastVariant {

    /** Shukaku, the One Tail. Wind and sand; the tanuki that never sleeps. */
    SHUKAKU("shukaku", "Shukaku", "onetail", 1,
            1.00f, 0.28f, 5.1f, 6.2f, 5.03f, 1.5300f,
            new Vector3f(0.85f, 0.75f, 0.45f)),

    /** Matatabi, the Two Tails. The blue-flame cat: quick, and made of paper by comparison. */
    MATATABI("matatabi", "Matatabi", "twotails", 2,
            0.85f, 0.34f, 5.5f, 6.5f, 2.37f, 2.4613f,
            new Vector3f(0.25f, 0.55f, 1.0f)),

    /** Isobu, the Three Tails. The armoured turtle; slow, and very hard to move. */
    ISOBU("isobu", "Isobu", "threetails", 3,
            1.30f, 0.24f, 8.1f, 5.4f, 5.29f, 1.5000f,
            new Vector3f(0.35f, 0.7f, 0.85f)),

    /** Son Goku, the Four Tails. Lava Release: what he hits stays burning. */
    SON_GOKU("son_goku", "Son Goku", "fourtails", 4,
            1.00f, 0.30f, 11.7f, 12.6f, 10.66f, 1.5513f,
            new Vector3f(1.0f, 0.35f, 0.1f)),

    /** Kokuo, the Five Tails. Boil Release, and a charge that goes through people. */
    KOKUO("kokuo", "Kokuo", "fivetails", 5,
            1.05f, 0.36f, 4.5f, 8.6f, 8.10f, 1.7369f,
            new Vector3f(0.9f, 0.9f, 0.95f)),

    /** Saiken, the Six Tails. Corrosive slime; everything it touches rots. */
    SAIKEN("saiken", "Saiken", "sixtails", 6,
            1.15f, 0.26f, 9.5f, 8.9f, 11.34f, 1.5000f,
            new Vector3f(0.75f, 0.95f, 0.55f)),

    /** Chomei, the Seven Tails. The only one that flies, and it never stops moving. */
    CHOMEI("chomei", "Chomei", "seventails", 7,
            0.90f, 0.40f, 2.9f, 9.35f, 2.97f, 3.3656f,
            new Vector3f(0.55f, 0.9f, 0.35f)),

    /** Gyuki, the Eight Tails. The ox-octopus, and the largest thing here. */
    GYUKI("gyuki", "Gyuki", "eighttails", 8,
            1.15f, 0.29f, 7.5f, 7.5f, 4.59f, 1.7500f,
            new Vector3f(0.35f, 0.35f, 0.55f)),

    KURAMA("kurama", "Kurama", "ninetails", 9,
            1.00f, .33f, 8.2f, 15.5f, 6.0f, 39.72f / 16,
            new Vector3f(1.0f, .29f, .12f));

    public static final double POWER_PER_TAIL = 2.0;
    public static final int KURAMA_TAILS = 9;
    private static final TailedBeastVariant[] BY_ID = values();
    private static final List<TailedBeastVariant> ROAMING = Arrays.stream(BY_ID)
            .filter(variant -> variant != KURAMA).toList();

    /** Shukaku's health and melee damage. Everything else is these, times the ladder. */
    private static final float BASE_HEALTH = 220f;
    private static final float BASE_DAMAGE = 10f;

    private final String name;
    private final String displayName;
    private final String textureName;
    private final int tails;
    /** Health up, damage down by the same factor: character without leaving the rung. */
    private final float toughnessBias;
    private final float speed;
    private final float width;
    private final float height;
    private final float renderScale;
    /** Blocks below the model's origin its feet sit, at scale 1. */
    private final float feetOffset;
    /** Chakra colour, used for the Tailed Beast Bomb and this beast's aura particles. */
    private final Vector3f chakraColour;

    TailedBeastVariant(String name, String displayName, String textureName, int tails,
                       float toughnessBias, float speed, float width, float height,
                       float renderScale, float feetOffset, Vector3f chakraColour) {
        this.name = name;
        this.displayName = displayName;
        this.textureName = textureName;
        this.tails = tails;
        this.toughnessBias = toughnessBias;
        this.speed = speed;
        this.width = width;
        this.height = height;
        this.renderScale = renderScale;
        this.feetOffset = feetOffset;
        this.chakraColour = chakraColour;
    }

    /**
     * Where a given tail count sits on the ladder, relative to the One Tail. Nine tails
     * returns 256, which is the "Kurama is two hundred and fifty times Shukaku" the whole
     * scheme is built around.
     *
     * Public because the Naruto boss's fox and anything else wearing a beast's shape has to
     * be priced off the same ladder rather than off its own guess.
     */
    public static float powerMultiplier(int tails) {
        return (float) Math.pow(POWER_PER_TAIL, Math.max(0, tails - 1));
    }

    /**
     * The ladder split evenly across the two axes: the square root of the power multiplier,
     * so health and damage each carry half of it and their product carries all of it.
     */
    public static float statMultiplier(int tails) {
        return (float) Math.sqrt(powerMultiplier(tails));
    }

    /** Health for a beast of this many tails at neutral bias. */
    public static float healthForTails(int tails) {
        return BASE_HEALTH * statMultiplier(tails);
    }

    /** Melee damage for a beast of this many tails at neutral bias. */
    public static float damageForTails(int tails) {
        return BASE_DAMAGE * statMultiplier(tails);
    }

    public String getName() {
        return this.name;
    }

    /** ASCII only - the shader font pages cannot draw macrons. */
    public String getDisplayName() {
        return this.displayName;
    }

    public int getTails() {
        return this.tails;
    }

    public float getHealth() {
        return healthForTails(this.tails) * this.toughnessBias;
    }

    public float getDamage() {
        return damageForTails(this.tails) / this.toughnessBias;
    }

    /** This beast's standing relative to Shukaku, for anything that wants to say it out loud. */
    public float getPowerMultiplier() {
        return powerMultiplier(this.tails);
    }

    public float getSpeed() {
        return this.speed;
    }

    public float getWidth() {
        return this.width;
    }

    public float getHeight() {
        return this.height;
    }

    public float getRenderScale() {
        return this.renderScale;
    }

    public float getFeetOffset() {
        return this.feetOffset;
    }

    public Vector3f getChakraColour() {
        return this.chakraColour;
    }

    public ResourceLocation getTexture() {
        return new ResourceLocation(NarutoMod.MOD_ID, "textures/entity/biju/" + this.textureName + ".png");
    }

    /** Chomei is the one that actually flies rather than only jumping well. */
    public boolean isFlyer() {
        return this == CHOMEI;
    }

    /** Isobu and Saiken are at home in water and should not be held back by it. */
    public boolean isAquatic() {
        return this == ISOBU || this == SAIKEN;
    }

    /**
     * The beast's own voice where the legacy mod had one recorded for it. Kokuo and Saiken
     * never got their own, so they draw from the shared roar pool rather than borrowing a
     * cat's or an ox's and sounding wrong.
     */
    public SoundEvent getRoar() {
        return switch (this) {
            case SHUKAKU -> NarutoSounds.BIJU_SHUKAKU.get();
            case MATATABI -> NarutoSounds.BIJU_MATATABI.get();
            case ISOBU -> NarutoSounds.BIJU_ISOBU.get();
            case SON_GOKU -> NarutoSounds.BIJU_SON_GOKU.get();
            case CHOMEI -> NarutoSounds.BIJU_CHOMEI.get();
            case GYUKI -> NarutoSounds.BIJU_GYUKI.get();
            default -> NarutoSounds.BIJU_ROAR.get();
        };
    }

    public static TailedBeastVariant byId(int ordinal) {
        return ordinal >= 0 && ordinal < BY_ID.length ? BY_ID[ordinal] : SHUKAKU;
    }

    public static TailedBeastVariant byKey(String key, int fallback) {
        for (TailedBeastVariant variant : BY_ID) {
            if (variant.name.equals(key)) {
                return variant;
            }
        }
        return byId(fallback);
    }

    public static List<TailedBeastVariant> roaming() {
        return ROAMING;
    }

    public static TailedBeastVariant random(RandomSource random) {
        return ROAMING.get(random.nextInt(ROAMING.size()));
    }
}
