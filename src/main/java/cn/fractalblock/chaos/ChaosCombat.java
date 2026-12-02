package cn.fractalblock.chaos;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

final class ChaosCombat {
    static final ResourceKey<DamageType> GUARDIAN_ATTACK = ResourceKey.create(Registries.DAMAGE_TYPE,
        ChaosContent.id("chaos_guardian"));
    private static final ResourceKey<DamageType> MATTER_CANNON = ResourceKey.create(Registries.DAMAGE_TYPE,
        ResourceLocation.fromNamespaceAndPath("ae2", "matter_cannon"));
    private static final EquipmentSlot[] ARMOR = {
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final String[] QUANTUM = {
        "advanced_ae:quantum_helmet", "advanced_ae:quantum_chestplate", "advanced_ae:quantum_leggings", "advanced_ae:quantum_boots"
    };
    private static final String[] MEKASUIT = {
        "mekanism:mekasuit_helmet", "mekanism:mekasuit_bodyarmor", "mekanism:mekasuit_pants", "mekanism:mekasuit_boots"
    };

    static boolean canDamage(DamageSource source) {
        if (!(source.getEntity() instanceof Player player) || player.isSpectator()) return false;
        if (source.is(MATTER_CANNON)) {
            return source.getDirectEntity() == player && wears(player, QUANTUM);
        }
        if (!wears(player, MEKASUIT)) return false;
        if (source.is(DamageTypes.ARROW) && source.getDirectEntity() instanceof AbstractArrow arrow) {
            return arrow.getOwner() == player && itemId(arrow.getWeaponItem()).equals("mekanism:electric_bow");
        }
        if (!source.is(DamageTypes.PLAYER_ATTACK) || source.getDirectEntity() != player) return false;
        String item = itemId(player.getMainHandItem());
        return item.equals("mekanism:meka_tool") || item.equals("mekanism:atomic_disassembler");
    }

    static void defend(LivingIncomingDamageEvent event) {
        if (event.getSource().is(GUARDIAN_ATTACK) && event.getSource().getEntity() instanceof ChaosGuardian
                && event.getEntity() instanceof Player player) {
            // The encounter uses whole suits, including when an armor mod supplies per-piece absorption.
            event.setAmount(damageTo(player, event.getOriginalAmount()));
        }
    }

    static float damageTo(Player player, float amount) {
        if (wears(player, QUANTUM)) return amount * .31f;
        if (wears(player, MEKASUIT)) return amount * .28f;
        return amount;
    }

    private static boolean wears(Player player, String[] armor) {
        for (int i = 0; i < ARMOR.length; i++) {
            if (!itemId(player.getItemBySlot(ARMOR[i])).equals(armor[i])) return false;
        }
        return true;
    }

    private static String itemId(ItemStack stack) {
        return stack == null ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private ChaosCombat() {}
}
