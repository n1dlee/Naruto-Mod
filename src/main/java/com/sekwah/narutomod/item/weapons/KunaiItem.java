package com.sekwah.narutomod.item.weapons;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.sekwah.narutomod.entity.projectile.KunaiEntity;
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

public class KunaiItem extends Item {

    protected Multimap<Attribute, AttributeModifier> weaponAttributes;
    private final boolean threeProng;

    public KunaiItem(Item.Properties properties) {
        this(properties, false);
    }

    public KunaiItem(Item.Properties properties, boolean threeProng) {
        super(properties);
        this.threeProng = threeProng;
        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
        builder.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Tool modifier", 3.0D, AttributeModifier.Operation.ADDITION));
        builder.put(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Tool modifier", -1.8F, AttributeModifier.Operation.ADDITION));
        this.weaponAttributes = builder.build();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level worldIn, Player playerIn, InteractionHand handIn) {
        ItemStack usedItem = playerIn.getItemInHand(handIn);
        if (playerIn.isSpectator() || playerIn.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(usedItem);
        }
        if (worldIn.isClientSide) {
            return InteractionResultHolder.success(usedItem);
        }
        AbstractArrow kunaiEntity = createShootingEntity(worldIn, playerIn, usedItem);
        kunaiEntity.shootFromRotation(playerIn, playerIn.getXRot(), playerIn.getYRot(), 0, 3, this.threeProng ? .5f : 1);
        kunaiEntity.setBaseDamage(2);
        if (!worldIn.addFreshEntity(kunaiEntity)) {
            return InteractionResultHolder.fail(usedItem);
        }
        playerIn.getCooldowns().addCooldown(this, 10);
        worldIn.playSound(null, playerIn.blockPosition(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS,
                1, 1 / (worldIn.random.nextFloat() * .4f + 1.2f) + .5f);
        if (!playerIn.getAbilities().instabuild) {
            usedItem.shrink(1);
        }
        return InteractionResultHolder.consume(usedItem);
    }

    public AbstractArrow createShootingEntity(Level worldIn, Player playerIn) {

        KunaiEntity entity = new KunaiEntity(worldIn, playerIn);
        entity.setThreeProng(this.threeProng);

        entity.pickup = playerIn.getAbilities().instabuild ?
                AbstractArrow.Pickup.CREATIVE_ONLY: AbstractArrow.Pickup.ALLOWED;

        return entity;
    }

    protected AbstractArrow createShootingEntity(Level level, Player player, ItemStack stack) {
        return createShootingEntity(level, player);
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(EquipmentSlot equipmentSlot, ItemStack stack) {
        return equipmentSlot == EquipmentSlot.MAINHAND ? weaponAttributes : super.getAttributeModifiers(equipmentSlot, stack);
    }

}
