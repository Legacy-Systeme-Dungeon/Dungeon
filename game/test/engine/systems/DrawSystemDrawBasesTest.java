package engine.systems;

import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Affine2;
import engine.Entity;
import engine.components.DrawComponent;
import engine.components.PositionComponent;
import engine.rendering.AtmosphereRenderer;
import engine.utils.components.draw.DepthLayer;
import engine.utils.components.draw.animation.Animation;
import engine.utils.components.draw.animation.AnimationConfig;
import engine.utils.components.draw.shader.ShaderList;
import java.lang.reflect.Field;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DrawSystemDrawBasesTest {

  private DrawSystem drawSystem;
  private SpriteBatch batch;
  private SpriteBatch previousBatch;
  private AtmosphereRenderer atmosphere;
  private AtmosphereRenderer previousAtmosphere;

  @BeforeEach
  void setUp() throws Exception {
    drawSystem = DrawSystem.getInstance();

    previousBatch = (SpriteBatch) getField(null, DrawSystem.class, "BATCH");
    batch = mock(SpriteBatch.class);
    setField(null, DrawSystem.class, "BATCH", batch);

    previousAtmosphere = (AtmosphereRenderer) getField(drawSystem, DrawSystem.class, "atmosphere");
    atmosphere = mock(AtmosphereRenderer.class);
    setField(drawSystem, DrawSystem.class, "atmosphere", atmosphere);
  }

  @AfterEach
  void tearDown() throws Exception {
    setField(drawSystem, DrawSystem.class, "atmosphere", previousAtmosphere);
    setField(null, DrawSystem.class, "BATCH", previousBatch);
  }

  @Test
  void skipsLevelAndTransparentEntitiesAndDrawsRemainingBasesInOrder() {
    // Arrange
    DrawSystem.DSData onLevel = data(DepthLayer.Level.depth(), -1);
    DrawSystem.DSData fullyTransparent = data(DepthLayer.Normal.depth(), 0xFFFFFF00);
    DrawSystem.DSData upright = data(DepthLayer.Normal.depth(), -1);
    DrawSystem.DSData abovePlayer = data(DepthLayer.AbovePlayer.depth(), -1);

    // Act
    drawSystem.drawBases(List.of(onLevel, fullyTransparent, upright, abovePlayer));

    // Assert: only visible entities above the level are passed to the atmosphere and batch.
    verify(atmosphere, never())
        .baseColor(eq(batch), eq(onLevel.dc()), eq(onLevel.pc()), anyBoolean());
    verify(atmosphere, never())
        .baseColor(eq(batch), eq(fullyTransparent.dc()), eq(fullyTransparent.pc()), anyBoolean());

    InOrder order = inOrder(atmosphere, batch);
    order.verify(atmosphere).beginBases(batch);
    order.verify(atmosphere).baseColor(batch, upright.dc(), upright.pc(), true);
    order.verify(batch)
        .draw(eq(upright.dc().getSprite()), anyFloat(), anyFloat(), any(Affine2.class));
    order.verify(atmosphere).baseColor(batch, abovePlayer.dc(), abovePlayer.pc(), false);
    order.verify(batch)
        .draw(eq(abovePlayer.dc().getSprite()), anyFloat(), anyFloat(), any(Affine2.class));
    order.verify(atmosphere).endBases(batch);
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
