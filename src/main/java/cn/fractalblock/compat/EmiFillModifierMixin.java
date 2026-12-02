package cn.fractalblock.compat;

import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "dev.emi.emi.api.widget.RecipeFillButtonWidget", remap = false)
abstract class EmiFillModifierMixin {
    @ModifyArg(method = "mouseClicked", at = @At(value = "INVOKE", target =
            "Ldev/emi/emi/registry/EmiRecipeFiller;performFill(Ldev/emi/emi/api/recipe/EmiRecipe;"
                    + "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;"
                    + "Ldev/emi/emi/api/recipe/handler/EmiCraftContext$Type;"
                    + "Ldev/emi/emi/api/recipe/handler/EmiCraftContext$Destination;I)Z"),
            index = 4, require = 1)
    private int stellar$fillAllWithControl(int amount) {
        return Screen.hasControlDown() ? Integer.MAX_VALUE : amount;
    }
}
