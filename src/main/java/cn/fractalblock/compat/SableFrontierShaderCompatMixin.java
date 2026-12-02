package cn.fractalblock.compat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "dev.rew1nd.sableschematicapi.client.frontier.SableFrontierShaderPreProcessor", remap = false)
public class SableFrontierShaderCompatMixin {
    @ModifyArg(
            method = "modifyVertexShader(Lio/github/ocelot/glslprocessor/api/node/GlslTree;)V",
            at = @At(value = "INVOKE", target = "Lio/github/ocelot/glslprocessor/api/GlslParser;parseExpression(Ljava/lang/String;)Lio/github/ocelot/glslprocessor/api/node/GlslNode;"),
            index = 0,
            remap = false
    )
    private String stellar$useChunkPosition(String expression) {
        // The frontier hook inserts at a fixed statement index. Other processors can put the local pos after it.
        return expression.replace("vec3 sableFrontierLocalPos = pos - ",
                "vec3 sableFrontierLocalPos = (Position + ChunkOffset) - ");
    }
}
