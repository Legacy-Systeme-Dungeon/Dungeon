package engine.systems;

import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import org.mockito.InOrder;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.math.Affine2;

import engine.Entity;
import engine.components.DrawComponent;
import engine.components.PositionComponent;
import engine.utils.components.draw.DepthLayer;
import engine.utils.components.draw.animation.Animation;
import engine.utils.components.draw.animation.AnimationConfig;
import engine.utils.components.draw.shader.ShaderList;

class DrawSystemDrawOutlineLayerTest {

  private DrawSystem drawSystem;
  private SpriteBatch batch;
  private SpriteBatch previousBatch;

  @BeforeEach
  void setUp() throws Exception {
    drawSystem = DrawSystem.getInstance();
    previousBatch = (SpriteBatch) getField(null, DrawSystem.class, "BATCH");
    batch = mock(SpriteBatch.class);
    setField(null, DrawSystem.class, "BATCH", batch);
  }

  @AfterEach
  void tearDown() throws Exception {
    setField(null, DrawSystem.class, "BATCH", previousBatch);
  }

  @Test
  void skipsSpritesBeforeFirstOutlineAndTransparentCoveringSprites() {
    // Arrange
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

    // Act
    drawSystem.drawOutlineLayer(
        List.of(beforeOutline, outlinedEntity, opaqueCover, transparentCover, translucentCover),
        outlines);

    // Assert: the outline is drawn first, then later visible sprites cover it in draw order.
    InOrder order = inOrder(batch);
    order.verify(batch)
        .draw(any(TextureRegion.class), anyFloat(), anyFloat(), any(Affine2.class));
    order.verify(batch)
        .draw(eq(opaqueCover.dc().getSprite()), anyFloat(), anyFloat(), any(Affine2.class));
    order.verify(batch)
        .draw(eq(translucentCover.dc().getSprite()), anyFloat(), anyFloat(), any(Affine2.class));

    verify(batch, times(3))
        .draw(any(TextureRegion.class), anyFloat(), anyFloat(), any(Affine2.class));
    verify(batch, times(2))
        .draw(any(Sprite.class), anyFloat(), anyFloat(), any(Affine2.class));
    verify(batch, times(2)).setBlendFunction(GL20.GL_ZERO, GL20.GL_ONE_MINUS_SRC_ALPHA);
    float halfAlpha = 128f / 255f;
    verify(batch).setColor(1f, 1f, 1f, halfAlpha);
  }

  private DrawSystem.DSData data(int depth, int tintColor) {
    DrawComponent drawComponent = mock(DrawComponent.class);
    Sprite sprite = new Sprite();
    Animation animation = mock(Animation.class);
    when(animation.getConfig()).thenReturn(new AnimationConfig());
    when(drawComponent.currentAnimation()).thenReturn(animation);
    when(drawComponent.getSprite()).thenReturn(sprite);
    when(drawComponent.getWidth()).thenReturn(1f);
    when(drawComponent.getHeight()).thenReturn(1f);
    when(drawComponent.getSpriteWidth()).thenReturn(16f);
    when(drawComponent.getSpriteHeight()).thenReturn(16f);
    when(drawComponent.tintColor()).thenReturn(tintColor);
    when(drawComponent.depth()).thenReturn(depth);
    when(drawComponent.shaders()).thenReturn(new ShaderList());

    return new DrawSystem.DSData(
        mock(Entity.class), drawComponent, new PositionComponent(2f, 3f));
  }

  private static Object getField(Object target, Class<?> declaringClass, String name)
      throws Exception {
    Field field = declaringClass.getDeclaredField(name);
    field.setAccessible(true);
    return field.get(target);
  }

  private static void setField(Object target, Class<?> declaringClass, String name, Object value)
      throws Exception {
    Field field = declaringClass.getDeclaredField(name);
    field.setAccessible(true);
    field.set(target, value);
  }
}
