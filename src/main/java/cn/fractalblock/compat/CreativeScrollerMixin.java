package cn.fractalblock.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={GuiGraphics.class})
public abstract class CreativeScrollerMixin {
    @Inject(method={"blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V"}, at={@At(value="HEAD")}, cancellable=true, require=1)
    private void stellar$creativeThumb(ResourceLocation resourceLocation, int n, int n2, int n3, int n4, CallbackInfo callbackInfo) {
        if (!(Minecraft.getInstance().screen instanceof CreativeModeInventoryScreen) || !resourceLocation.getNamespace().equals("minecraft")) {
            return;
        }
        boolean bl = resourceLocation.getPath().equals("container/creative_inventory/scroller");
        if (!bl && !resourceLocation.getPath().equals("container/creative_inventory/scroller_disabled")) {
            return;
        }
        GuiGraphics guiGraphics = (GuiGraphics)(Object)this;
        guiGraphics.fill(n, n2, n + n3, n2 + n4, bl ? -12560789 : -8220259);
        guiGraphics.fill(n + 1, n2 + 1, n + n3 - 1, n2 + n4 - 1, bl ? -8875095 : -4931382);
        guiGraphics.fill(n + 1, n2 + 1, n + n3 - 1, n2 + 2, -2693906);
        for (int i = -2; i <= 2; i += 2) {
            int n5 = n2 + n4 / 2 + i;
            guiGraphics.fill(n + 3, n5, n + n3 - 3, n5 + 1, bl ? -12560789 : -7430485);
        }
        callbackInfo.cancel();
    }
}

