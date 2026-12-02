package cn.fractalblock.compat;

import cn.fractalblock.FractalClient;
import java.lang.reflect.Method;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"net.minecraft.client.renderer.ShaderInstance"}, priority=900)
public abstract class FractalIrisCompatMixin {
    private static Method xinghai$irisApiGet;
    private static Method xinghai$isShadowPass;
    private static boolean xinghai$resolved;

    @Inject(method={"iris$shouldSkipThis"}, at={@At(value="HEAD")}, cancellable=true, remap=false, require=0)
    private void xinghai$allowFractalShader(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this != FractalClient.shader) {
            return;
        }
        try {
            if (!xinghai$resolved) {
                xinghai$resolved = true;
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                xinghai$irisApiGet = api.getMethod("getInstance");
                xinghai$isShadowPass = api.getMethod("isRenderingShadowPass");
            }
            if (xinghai$irisApiGet != null && !(boolean) xinghai$isShadowPass.invoke(xinghai$irisApiGet.invoke(null))) {
                cir.setReturnValue(false);
            }
        }
        catch (LinkageError | ReflectiveOperationException throwable) {
            // empty catch block
        }
    }
}

