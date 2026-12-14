package com.sekwah.narutomod.item.armor;

import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

public final class NarutoOutfitItems {
    public enum Family {
        NARUTO("naruto_shippuden", "narutoshippudenarmor", ArmorMaterials.LEATHER, Style.SANDALS),
        SAKURA("sakura_shippuden", "sakurashippudenarmor", ArmorMaterials.LEATHER, Style.BOOT),
        JIRAIYA("jiraiya", "jiraiyaarmor", ArmorMaterials.LEATHER, Style.SANDALS),
        OBITO("obito_war", "obitowararmor", ArmorMaterials.CHAIN, Style.BOOT),
        HOKAGE("hokage", "robe_hokage", ArmorMaterials.LEATHER, Style.SANDALS),
        KAZEKAGE("kazekage", "robe_kazekage", ArmorMaterials.LEATHER, Style.SANDALS),
        LEAF("leaf_field", "konohaarmor", ArmorMaterials.CHAIN, Style.SANDALS),
        SAND("sand_field", "sunaarmor", ArmorMaterials.CHAIN, Style.WRAP),
        MIST("mist_field", "kiriarmor", ArmorMaterials.CHAIN, Style.WRAP),
        CLOUD("cloud_field", "kumoarmor", ArmorMaterials.CHAIN, Style.BOOT),
        STONE("stone_field", "iwaarmor", ArmorMaterials.CHAIN, Style.WRAP),
        SAMURAI("land_of_iron", "samuraiarmor", ArmorMaterials.IRON, Style.PLATE);

        private final String id;
        private final String texture;
        private final ArmorMaterial material;
        private final Style shoeStyle;

        Family(String id, String texture, ArmorMaterial material, Style shoeStyle) {
            this.id = id;
            this.texture = texture;
            this.material = material;
            this.shoeStyle = shoeStyle;
        }

        public String id() { return id; }
        public String texture() { return texture; }
        public Style shoeStyle() { return shoeStyle; }

        public boolean mantle() {
            return this == HOKAGE || this == KAZEKAGE;
        }
    }

    public enum Style { SANDALS, BOOT, WRAP, PLATE }

    public record Entry(Family family, ArmorItem.Type type, RegistryObject<OutfitArmorItem> item) {}

    private NarutoOutfitItems() {}

    public static List<Entry> register(DeferredRegister<Item> register) {
        var outfits = new ArrayList<Entry>();
        for (Family family : Family.values()) {
            if (family == Family.SAMURAI) {
                add(register, outfits, family, ArmorItem.Type.HELMET, "helmet");
            }
            add(register, outfits, family, ArmorItem.Type.CHESTPLATE, family.mantle() ? "mantle" : "jacket");
            if (!family.mantle()) {
                add(register, outfits, family, ArmorItem.Type.LEGGINGS, "leggings");
                add(register, outfits, family, ArmorItem.Type.BOOTS, "boots");
            }
        }
        return List.copyOf(outfits);
    }

    private static void add(DeferredRegister<Item> register, List<Entry> outfits, Family family, ArmorItem.Type type,
                            String suffix) {
        var item = register.register(family.id + "_" + suffix, () -> new OutfitArmorItem(family.material, type));
        outfits.add(new Entry(family, type, item));
    }
}
