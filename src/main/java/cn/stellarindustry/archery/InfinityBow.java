package cn.stellarindustry.archery;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingGetProjectileEvent;

@EventBusSubscriber(modid = "fractalblock")
public final class InfinityBow {
    private InfinityBow() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void supplyArrow(LivingGetProjectileEvent event) {
        ItemStack weapon = event.getProjectileWeaponItemStack();
        if (!(event.getEntity() instanceof Player player)
                || !weapon.is(Items.BOW)
                || !event.getProjectileItemStack().isEmpty()) {
            return;
        }
        player.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolder(Enchantments.INFINITY)
                .filter(infinity -> EnchantmentHelper.getItemEnchantmentLevel(infinity, weapon) > 0)
                .ifPresent(infinity -> event.setProjectileItemStack(new ItemStack(Items.ARROW)));
    }
}
