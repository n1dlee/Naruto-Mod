package com.sekwah.narutomod.abilities.utility;

public enum ElementalTechnique {
    DRAGON_FLAME_WIRE("dragon_flame_wire", "fire", 5, 3112, 28, 5),
    ASH_PILE_BURNING("ash_pile_burning", "fire", 8, 3121, 44, 10),
    PHOENIX_SCARLET_CLAW("phoenix_scarlet_claw", "fire", 10, 3122, 38, 7),
    WATER_PRISON("water_prison", "water", 6, 3211, 28, 9),
    WATER_FORMATION_WALL("water_formation_wall", "water", 8, 3223, 42, 12),
    GREAT_WATERFALL("great_waterfall", "water", 13, 3232, 65, 14),
    VACUUM_SPHERE("vacuum_sphere", "wind", 5, 3132, 24, 4),
    VACUUM_BLADE("vacuum_blade", "wind", 8, 3133, 32, 7),
    PRESSURE_DAMAGE("pressure_damage", "wind", 12, 3123, 58, 12),
    SWAMP_OF_UNDERWORLD("swamp_of_underworld", "earth", 9, 3311, 48, 13),
    MOVING_EARTH_CORE("moving_earth_core", "earth", 12, 3313, 55, 12),
    LIGHT_WEIGHT_ROCK("light_weight_rock", "earth", 6, 3322, 26, 10),
    CHIDORI_SHARP_SPEAR("chidori_sharp_spear", "lightning", 8, 3331, 32, 7),
    BLACK_PANTHER("black_panther", "lightning", 12, 3332, 56, 13),
    LIGHTNING_TRANSMISSION("lightning_transmission", "lightning", 13, 3333, 54, 15);

    public final String id;
    public final String element;
    public final int level;
    public final long combo;
    public final float cost;
    public final int cooldown;

    ElementalTechnique(String id, String element, int level, long combo, float cost, int cooldown) {
        this.id = id;
        this.element = element;
        this.level = level;
        this.combo = combo;
        this.cost = cost;
        this.cooldown = cooldown * 20;
    }
}
