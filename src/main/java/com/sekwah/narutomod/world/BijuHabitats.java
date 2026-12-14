package com.sekwah.narutomod.world;

import com.sekwah.narutomod.NarutoMod;
import com.sekwah.narutomod.entity.TailedBeastVariant;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

import java.util.EnumMap;
import java.util.Map;

public final class BijuHabitats {
    private static final Map<TailedBeastVariant, TagKey<Biome>> TAGS = makeTags();

    private BijuHabitats() {}

    private static Map<TailedBeastVariant, TagKey<Biome>> makeTags() {
        var tags = new EnumMap<TailedBeastVariant, TagKey<Biome>>(TailedBeastVariant.class);
        for (var variant : TailedBeastVariant.values()) {
            tags.put(variant, TagKey.create(Registries.BIOME, new ResourceLocation(NarutoMod.MOD_ID, "biju/" + variant.getName())));
        }
        return Map.copyOf(tags);
    }

    public static TagKey<Biome> tag(TailedBeastVariant variant) {
        return TAGS.get(variant);
    }

    public static boolean matches(TailedBeastVariant variant, Holder<Biome> biome) {
        return biome.is(tag(variant));
    }
}
