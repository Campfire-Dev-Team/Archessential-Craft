package io.github.SanWhite0.archessential.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.RenderType;
import java.util.OptionalDouble;

public abstract class AlchemyRenderType extends RenderType {
    private AlchemyRenderType(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling,
                              boolean sorted, Runnable setup, Runnable clear) {
        super(name,format,mode,size,crumbling,sorted,setup,clear);
    }
    public static final RenderType SIGHT = create("archessential_sight",DefaultVertexFormat.POSITION_COLOR_NORMAL,
            VertexFormat.Mode.LINES,256,false,false,CompositeState.builder()
                    .setShaderState(RENDERTYPE_LINES_SHADER).setLineState(new LineStateShard(OptionalDouble.of(2)))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setDepthTestState(NO_DEPTH_TEST)
                    .setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
}
