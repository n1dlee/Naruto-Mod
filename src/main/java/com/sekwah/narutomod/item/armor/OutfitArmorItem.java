package com.sekwah.narutomod.item.armor;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

public final class OutfitArmorItem extends NarutoArmorItem {
    private HumanoidModel<LivingEntity> classic;
    private HumanoidModel<LivingEntity> slim;

    OutfitArmorItem(ArmorMaterial material, Type type) {
        super(material, type, new Properties());
    }

    public void bind(HumanoidModel<LivingEntity> classic, HumanoidModel<LivingEntity> slim, String texture) {
        this.classic = classic;
        this.slim = slim;
        setArmorTexture(texture);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            @SuppressWarnings("rawtypes")
            public HumanoidModel getHumanoidArmorModel(LivingEntity wearer, ItemStack stack, EquipmentSlot slot,
                                                        HumanoidModel fallback) {
                if (classic == null) {
                    return fallback;
                }
                return slim != null && wearer instanceof AbstractClientPlayer player && "slim".equals(player.getModelName())
                        ? slim : classic;
            }
        });
    }
}
