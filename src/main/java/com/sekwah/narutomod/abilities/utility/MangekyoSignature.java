package com.sekwah.narutomod.abilities.utility;

import java.util.Locale;

public enum MangekyoSignature {
    ITACHI("mangekyo_totsuka_verdict", 2112, 52, 24, 8, 0xFC5329),
    SASUKE("mangekyo_kagutsuchi_breaker", 2132, 56, 23, 10, 0x8C54D7),
    SHISUI("mangekyo_emerald_rush", 2212, 46, 18, 6, 0x51FA96),
    OBITO("mangekyo_kamui_reversal", 2232, 40, 24, 0, 0x9F76FF),
    MADARA("mangekyo_susanoo_horizon_cleave", 2323, 62, 30, 16, 0x5488FF);

    public final String id;
    public final long combo;
    public final float cost;
    public final int cooldown;
    public final int windup;
    public final int tint;

    MangekyoSignature(String id, long combo, float cost, int seconds, int windup, int tint) {
        this.id = id;
        this.combo = combo;
        this.cost = cost;
        this.cooldown = seconds * 20;
        this.windup = windup;
        this.tint = tint;
    }

    public String form() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public static boolean known(String form) {
        for (var choice : values()) {
            if (choice.form().equals(form)) return true;
        }
        return false;
    }
}
