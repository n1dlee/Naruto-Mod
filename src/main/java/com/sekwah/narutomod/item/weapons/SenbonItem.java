package com.sekwah.narutomod.item.weapons;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.sekwah.narutomod.entity.projectile.SenbonEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class SenbonItem extends Item {

    protected Multimap<Attribute, AttributeModifier> weaponAttributes;
    private final boolean poisoned;

    public SenbonItem(Properties properties) {
        this(properties, false);
    }

    public SenbonItem(Properties properties, boolean poisoned) {
        super(properties);
        this.poisoned = poisoned;
        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
        builder.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Tool modifier", 1D, AttributeModifier.Operation.ADDITION));
        builder.put(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Tool modifier", -1.8F, AttributeModifier.Operation.ADDITION));
        this.weaponAttributes = builder.build();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level worldIn, Player playerIn, InteractionHand handIn) {
        ItemStack usedItem = playerIn.getItemInHand(handIn);

        if (playerIn.getCooldowns().isOnCooldown(this) || playerIn.isSpectator()) {
            return InteractionResultHolder.fail(usedItem);
        }
        if (worldIn.isClientSide) {
            return InteractionResultHolder.success(usedItem);
        }
        AbstractArrow needle = createShootingEntity(worldIn, playerIn);
        needle.shootFromRotation(playerIn, playerIn.getXRot(), playerIn.getYRot(), 0, 3, .4f);
        needle.setBaseDamage(0.5);
        if (!worldIn.addFreshEntity(needle)) {
            return InteractionResultHolder.fail(usedItem);
        }
        worldIn.playSound(null, playerIn.blockPosition(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, .8f,
                poisoned ? 1.42f : 1.2f);
        if (!playerIn.getAbilities().instabuild) {
            usedItem.shrink(1);
        }
        if (poisoned) {
            playerIn.getCooldowns().addCooldown(this, 8);
        }
        return InteractionResultHolder.consume(usedItem);
    }

    public AbstractArrow createShootingEntity(Level worldIn, Player playerIn) {

        SenbonEntity entity = new SenbonEntity(worldIn, playerIn);
        entity.setPoisoned(poisoned);

        entity.pickup = playerIn.getAbilities().instabuild ?
                AbstractArrow.Pickup.CREATIVE_ONLY: AbstractArrow.Pickup.ALLOWED;

        return entity;
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(EquipmentSlot equipmentSlot, ItemStack stack) {
        return equipmentSlot == EquipmentSlot.MAINHAND ? weaponAttributes : super.getAttributeModifiers(equipmentSlot, stack);
    }

}
