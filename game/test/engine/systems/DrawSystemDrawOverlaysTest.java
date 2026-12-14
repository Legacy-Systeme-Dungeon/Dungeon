package engine.systems;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import engine.Entity;
import engine.components.DrawComponent;
import engine.components.PositionComponent;
import engine.game.ECSManagement;
import engine.rendering.AtmosphereRenderer;
import engine.utils.components.draw.DepthLayer;
import engine.utils.components.draw.FrameBufferPool;
import engine.utils.components.draw.animation.Animation;
import engine.utils.components.draw.animation.AnimationConfig;
import engine.utils.components.draw.shader.ShaderList;
import feature.systems.AttributeBarSystem;
import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DrawSystemDrawOverlaysTest {

  private DrawSystem drawSystem;
  private SpriteBatch batch;
  private SpriteBatch previousBatch;
  private SpriteBatch fboBatch;
  private SpriteBatch previousFboBatch;
  private FrameBufferPool fboPool;
  private FrameBufferPool previousFboPool;
  private AtmosphereRenderer atmosphere;
  private AtmosphereRenderer previousAtmosphere;
  private Map<DrawSystem.DSData, FrameBuffer> outlined;

  @BeforeEach
  @SuppressWarnings("unchecked")
  void setUp() throws Exception {
    drawSystem = DrawSystem.getInstance();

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
  void tearDown() throws Exception {
    if (outlined != null) {
      outlined.clear();
    }
    setField(drawSystem, DrawSystem.class, "atmosphere", previousAtmosphere);
    setField(drawSystem, DrawSystem.class, "FBO_POOL", previousFboPool);
    setField(null, DrawSystem.class, "FBO_BATCH", previousFboBatch);
    setField(null, DrawSystem.class, "BATCH", previousBatch);
  }

  @Test
  void returnsWithoutTouchingSceneWhenNoOverlayOrOutlineIsPending() {
    try (MockedStatic<ECSManagement> systems = mockStatic(ECSManagement.class)) {
      systems.when(ECSManagement::systems).thenReturn(Map.of());

      // A null framebuffer is safe because the method returns before reading it.
      drawSystem.drawOverlays(null, List.of());
    }

    verifyNoInteractions(batch);
  }

  @Test
  void drawsRegisteredWorldOverlaysOnTheGradedSceneInOrder() {
    // Arrange
    AttributeBarSystem overlay = mock(AttributeBarSystem.class);
    Map<Class<? extends engine.System>, engine.System> systems = new LinkedHashMap<>();
    systems.put(AttributeBarSystem.class, overlay);

    FrameBuffer graded = frameBuffer(320, 200);
    CameraSystem.camera().update();

    // Act
    try (MockedStatic<ECSManagement> registeredSystems = mockStatic(ECSManagement.class)) {
      registeredSystems.when(ECSManagement::systems).thenReturn(systems);
      drawSystem.drawOverlays(graded, List.of());
    }

    // Assert: the overlay is drawn while the graded framebuffer and batch are active.
    InOrder order = inOrder(graded, batch, overlay);
    order.verify(graded).begin();
    order.verify(batch).begin();
    order.verify(overlay).drawOverlay(batch);
    order.verify(batch).end();
    order.verify(graded).end();
  }

  @Test
  void processesAndReleasesPendingOutlinesBeforeClearingTheQueue() {
    // Arrange
    DrawSystem.DSData outlinedEntity = data(DepthLayer.Normal.depth(), -1);
    FrameBuffer spriteWithoutOutline = mock(FrameBuffer.class);
    FrameBuffer processedOutline = mock(FrameBuffer.class);
    FrameBuffer layerTarget = mock(FrameBuffer.class);
    FrameBuffer unusedLayerBuffer = mock(FrameBuffer.class);
    Texture spriteTexture = mock(Texture.class);
    Texture outlinedTexture = mock(Texture.class);
    Texture layerTargetTexture = mock(Texture.class);
    Texture unusedLayerBufferTexture = mock(Texture.class);

    when(spriteWithoutOutline.getColorBufferTexture()).thenReturn(spriteTexture);
    when(processedOutline.getColorBufferTexture()).thenReturn(outlinedTexture);
    when(processedOutline.getWidth()).thenReturn(32);
    when(processedOutline.getHeight()).thenReturn(32);
    when(spriteTexture.getWidth()).thenReturn(32);
    when(spriteTexture.getHeight()).thenReturn(32);
    when(outlinedTexture.getWidth()).thenReturn(32);
    when(outlinedTexture.getHeight()).thenReturn(32);
    when(layerTarget.getColorBufferTexture()).thenReturn(layerTargetTexture);
    when(unusedLayerBuffer.getColorBufferTexture()).thenReturn(unusedLayerBufferTexture);

    when(fboPool.obtain(320, 200)).thenReturn(layerTarget, unusedLayerBuffer);

    Sprite outlinedSprite = outlinedEntity.dc().getSprite();
    ShaderList outlinedShaders = outlinedEntity.dc().shaders();
    PositionComponent outlinedPosition = outlinedEntity.pc();

    outlined.put(outlinedEntity, spriteWithoutOutline);

    DrawSystem drawSystemSpy = spy(drawSystem);
    doReturn(processedOutline)
        .when(drawSystemSpy)
        .processShaders(outlinedSprite, outlinedShaders, outlinedPosition);

    GL20 previousGl = Gdx.gl;
    GL20 gl = mock(GL20.class);
    Gdx.gl = gl;
    FrameBuffer graded = frameBuffer(320, 200);

    try (MockedStatic<ECSManagement> systems = mockStatic(ECSManagement.class)) {
      systems.when(ECSManagement::systems).thenReturn(Map.of());
      CameraSystem.camera().update();

      // Act
      drawSystemSpy.drawOverlays(graded, List.of(outlinedEntity));
    } finally {
      Gdx.gl = previousGl;
    }

    // Assert: shader processing, outline subtraction and scene composition happen in order.
    verify(drawSystemSpy).processShaders(outlinedSprite, outlinedShaders, outlinedPosition);

    InOrder order = inOrder(processedOutline, graded);
    order.verify(processedOutline).begin();
    order.verify(processedOutline).end();
    order.verify(graded).begin();
    order.verify(graded).end();

    verify(fboPool).free(spriteWithoutOutline);
    verify(fboPool).free(processedOutline);
    verify(fboPool).free(unusedLayerBuffer);
    verify(fboPool).free(layerTarget);
    verify(gl).glBlendEquation(GL20.GL_FUNC_REVERSE_SUBTRACT);
    verify(gl).glBlendEquation(GL20.GL_FUNC_ADD);
    assertTrue(outlined.isEmpty());
  }

  private FrameBuffer frameBuffer(int width, int height) {
    FrameBuffer frameBuffer = mock(FrameBuffer.class);
    when(frameBuffer.getWidth()).thenReturn(width);
    when(frameBuffer.getHeight()).thenReturn(height);
    return frameBuffer;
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
