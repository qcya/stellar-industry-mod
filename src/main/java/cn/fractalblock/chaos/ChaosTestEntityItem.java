package cn.fractalblock.chaos;

import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

final class ChaosTestEntityItem extends Item {
    private final Supplier<? extends EntityType<?>> type;

    ChaosTestEntityItem(Properties properties, Supplier<? extends EntityType<?>> type) {
        super(properties);
        this.type = type;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        if (player == null || !player.isCreative()) return InteractionResult.PASS;
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;

        var entity = type.get().create(level);
        if (entity == null) return InteractionResult.FAIL;
        var pos = context.getClickedPos().relative(context.getClickedFace());
        var spawn = Vec3.atBottomCenterOf(pos);
        if (entity instanceof ChaosGuardian) spawn = spawn.add(0, 2, 0);
        entity.moveTo(spawn.x, spawn.y, spawn.z, player.getYRot(), 0);
        if (!level.getWorldBorder().isWithinBounds(entity.getBoundingBox()) || !level.noCollision(entity)) {
            player.displayClientMessage(Component.translatable("message.fractalblock.chaos_test_clearance"), true);
            return InteractionResult.FAIL;
        }
        return level.addFreshEntity(entity) ? InteractionResult.CONSUME : InteractionResult.FAIL;
    }
}
