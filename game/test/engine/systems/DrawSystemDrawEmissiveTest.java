package engine.systems;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Affine2;
import engine.Entity;
import engine.components.DrawComponent;
import engine.components.PositionComponent;
import engine.rendering.EmissiveSprites;
import engine.utils.components.draw.DepthLayer;
import engine.utils.components.draw.animation.Animation;
import engine.utils.components.draw.animation.AnimationConfig;
import engine.utils.components.draw.shader.ShaderList;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class DrawSystemDrawEmissiveTest {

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
  void drawsMasksWhiteAndOtherSpritesBlackUsingTintAlphaInDrawingOrder() {
    // Arrange
    DrawSystem.DSData opaqueWithoutMask = data(DepthLayer.Normal.depth(), -1);
    DrawSystem.DSData opaqueWithMask = data(DepthLayer.Normal.depth(), -1);
    DrawSystem.DSData translucentWithMask = data(DepthLayer.Normal.depth(), 0xFFFFFF80);
    DrawSystem.DSData translucentWithoutMask = data(DepthLayer.Normal.depth(), 0xFFFFFF80);

    Texture mask = mock(Texture.class);
    float halfAlpha = 128f / 255f;

    try (MockedStatic<EmissiveSprites> emissiveSprites = mockStatic(EmissiveSprites.class)) {
      emissiveSprites
          .when(() -> EmissiveSprites.mask(opaqueWithoutMask.dc()))
          .thenReturn(Optional.empty());
      emissiveSprites
          .when(() -> EmissiveSprites.mask(opaqueWithMask.dc()))
          .thenReturn(Optional.of(mask));
      emissiveSprites
          .when(() -> EmissiveSprites.mask(translucentWithMask.dc()))
          .thenReturn(Optional.of(mask));
      emissiveSprites
          .when(() -> EmissiveSprites.mask(translucentWithoutMask.dc()))
          .thenReturn(Optional.empty());

      // Act
      drawSystem.drawEmissive(
          List.of(opaqueWithoutMask, opaqueWithMask, translucentWithMask, translucentWithoutMask));
    }

    // Assert: each entity is drawn immediately after its corresponding color is selected.
    InOrder order = inOrder(batch);
    order.verify(batch).setColor(0f, 0f, 0f, 1f);
    order.verify(batch).draw(any(Sprite.class), anyFloat(), anyFloat(), any(Affine2.class));
    order.verify(batch).setColor(1f, 1f, 1f, 1f);
    order.verify(batch).draw(any(Sprite.class), anyFloat(), anyFloat(), any(Affine2.class));
    order.verify(batch).setColor(halfAlpha, halfAlpha, halfAlpha, halfAlpha);
    order.verify(batch).draw(any(Sprite.class), anyFloat(), anyFloat(), any(Affine2.class));
    order.verify(batch).setColor(0f, 0f, 0f, halfAlpha);
    order.verify(batch).draw(any(Sprite.class), anyFloat(), anyFloat(), any(Affine2.class));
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
