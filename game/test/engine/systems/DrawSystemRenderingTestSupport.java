package engine.systems;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;

import engine.Entity;
import engine.components.DrawComponent;
import engine.components.PositionComponent;
import engine.rendering.AtmosphereRenderer;
import engine.utils.components.draw.DepthLayer;
import engine.utils.components.draw.FrameBufferPool;
import engine.utils.components.draw.animation.Animation;
import engine.utils.components.draw.animation.AnimationConfig;
import engine.utils.components.draw.shader.ShaderList;

/**
 * Shared setup and helpers for the individual DrawSystem rendering-method tests.
 *
 * <p>This class is not a test class itself. The concrete subclasses each test one private
 * DrawSystem method and inherit the common mocked rendering environment from here.
 */
abstract class DrawSystemRenderingTestSupport {

  protected DrawSystem drawSystem;
  protected SpriteBatch batch;
  private SpriteBatch previousBatch;
  protected SpriteBatch fboBatch;
  private SpriteBatch previousFboBatch;
  protected FrameBufferPool fboPool;
  private FrameBufferPool previousFboPool;
  private AtmosphereRenderer previousAtmosphere;
  protected AtmosphereRenderer atmosphere;
  protected Map<DrawSystem.DSData, FrameBuffer> outlined;

  @BeforeEach
  @SuppressWarnings("unchecked")
  void setUpDrawSystemRenderingTest() throws Exception {
    drawSystem = DrawSystem.getInstance();
    assertNotNull(drawSystem);

    previousBatch = (SpriteBatch) getField(null, DrawSystem.class, "BATCH");
    batch = mock(SpriteBatch.class);
    setField(null, DrawSystem.class, "BATCH", batch);

    previousFboBatch = (SpriteBatch) getField(null, DrawSystem.class, "FBO_BATCH");
    fboBatch = mock(SpriteBatch.class);
    setField(null, DrawSystem.class, "FBO_BATCH", fboBatch);

    previousFboPool = (FrameBufferPool) getField(drawSystem, DrawSystem.class, "FBO_POOL");
    fboPool = mock(FrameBufferPool.class);
    setField(drawSystem, DrawSystem.class, "FBO_POOL", fboPool);

    previousAtmosphere = (AtmosphereRenderer) getField(drawSystem, DrawSystem.class, "atmosphere");
    atmosphere = mock(AtmosphereRenderer.class);
    setField(drawSystem, DrawSystem.class, "atmosphere", atmosphere);

    outlined = (Map<DrawSystem.DSData, FrameBuffer>) getField(drawSystem, DrawSystem.class, "outlined");
    outlined.clear();
  }

  @AfterEach
  void tearDownDrawSystemRenderingTest() throws Exception {
    if (outlined != null) {
      outlined.clear();
    }
    if (drawSystem != null && previousAtmosphere != null) {
      setField(drawSystem, DrawSystem.class, "atmosphere", previousAtmosphere);
    }
    setField(drawSystem, DrawSystem.class, "FBO_POOL", previousFboPool);
    setField(null, DrawSystem.class, "FBO_BATCH", previousFboBatch);
    setField(null, DrawSystem.class, "BATCH", previousBatch);
  }

  protected DrawSystem.DSData data(int depth, int tintColor) {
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

  protected static FrameBuffer frameBuffer(int width, int height) {
    FrameBuffer frameBuffer = mock(FrameBuffer.class);
    when(frameBuffer.getWidth()).thenReturn(width);
    when(frameBuffer.getHeight()).thenReturn(height);
    return frameBuffer;
  }

  protected static Object getField(Object target, Class<?> declaringClass, String name)
      throws Exception {
    Field field = declaringClass.getDeclaredField(name);
    field.setAccessible(true);
    return field.get(target);
  }

  protected static void setField(Object target, Class<?> declaringClass, String name, Object value)
      throws Exception {
    Field field = declaringClass.getDeclaredField(name);
    field.setAccessible(true);
    field.set(target, value);
  }

  protected static void invokePrivate(
      Class<?> declaringClass,
      Object target,
      String methodName,
      Class<?>[] parameterTypes,
      Object... arguments)
      throws Exception {
    Method method = declaringClass.getDeclaredMethod(methodName, parameterTypes);
    method.setAccessible(true);
    method.invoke(target, arguments);
  }
}
