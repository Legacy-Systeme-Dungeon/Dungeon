package engine.systems;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.math.Affine2;

import engine.utils.components.draw.DepthLayer;

class DrawSystemDrawOutlineLayerTest extends DrawSystemRenderingTestSupport {

  @Test
  void drawOutlineLayer_skipsSpritesBeforeFirstOutlineAndTransparentCoveringSprites()
      throws Exception {
    DrawSystem.DSData beforeOutline = data(DepthLayer.Normal.depth(), -1);
    DrawSystem.DSData outlinedEntity = data(DepthLayer.Normal.depth(), -1);
    DrawSystem.DSData opaqueCover = data(DepthLayer.Normal.depth(), -1);
    DrawSystem.DSData transparentCover = data(DepthLayer.Normal.depth(), 0xFFFFFF00);
    DrawSystem.DSData translucentCover = data(DepthLayer.Normal.depth(), 0xFFFFFF80);

    FrameBuffer outlineBuffer = mock(FrameBuffer.class);
    Texture outlineBufferTexture = mock(Texture.class);
    when(outlineBuffer.getColorBufferTexture()).thenReturn(outlineBufferTexture);
    Map<DrawSystem.DSData, FrameBuffer> outlines = new LinkedHashMap<>();
    outlines.put(outlinedEntity, outlineBuffer);

    invokePrivate(
        DrawSystem.class,
        drawSystem,
        "drawOutlineLayer",
        new Class<?>[] {List.class, Map.class},
        List.of(beforeOutline, outlinedEntity, opaqueCover, transparentCover, translucentCover),
        outlines);

    // One shaded outline, followed by two covering sprites. The pre-outline and alpha-zero sprites
    // must not be drawn into the outline layer.
    InOrder drawOrder = inOrder(batch);
    drawOrder
        .verify(batch)
        .draw(any(TextureRegion.class), anyFloat(), anyFloat(), any(Affine2.class));
    drawOrder
        .verify(batch)
        .draw(eq(opaqueCover.dc().getSprite()), anyFloat(), anyFloat(), any(Affine2.class));
    drawOrder
        .verify(batch)
        .draw(eq(translucentCover.dc().getSprite()), anyFloat(), anyFloat(), any(Affine2.class));
    verify(batch, org.mockito.Mockito.times(2))
        .setBlendFunction(GL20.GL_ZERO, GL20.GL_ONE_MINUS_SRC_ALPHA);
    float halfAlpha = 128f / 255f;
    verify(batch).setColor(1f, 1f, 1f, halfAlpha);
  }
}
