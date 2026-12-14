package engine.systems;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;

import engine.Entity;
import engine.System;
import engine.components.PositionComponent;
import engine.game.ECSManagement;
import engine.utils.components.draw.DepthLayer;
import engine.utils.components.draw.shader.ShaderList;
import feature.systems.AttributeBarSystem;

class DrawSystemDrawOverlaysTest extends DrawSystemRenderingTestSupport {

  @Test
  void drawOverlays_returnsWithoutTouchingSceneWhenNoOverlayOrOutlineIsPending()
      throws Exception {
    try (MockedStatic<ECSManagement> systems = mockStatic(ECSManagement.class)) {
      systems.when(ECSManagement::systems).thenReturn(Map.of());

      // A null framebuffer is safe only because the original method returns before using it.
      invokePrivate(
          DrawSystem.class,
          drawSystem,
          "drawOverlays",
          new Class<?>[] {FrameBuffer.class, List.class},
          null,
          List.of());
    }

    verifyNoInteractions(batch);
  }

  @Test
  void drawOverlays_drawsRegisteredWorldOverlaysOnTheGradedScene() throws Exception {
    AttributeBarSystem overlay = mock(AttributeBarSystem.class);
    Map<Class<? extends System>, System> systems = new java.util.LinkedHashMap<>();
    systems.put(AttributeBarSystem.class, overlay);

    FrameBuffer graded = mock(FrameBuffer.class);
    when(graded.getWidth()).thenReturn(320);
    when(graded.getHeight()).thenReturn(200);

    // drawOverlays reads the camera's combined projection matrix after switching back from the FBO
    // projection. CameraSystem's singleton camera is safe in the project's headless test setup.
    CameraSystem.camera().update();

    try (MockedStatic<ECSManagement> registeredSystems = mockStatic(ECSManagement.class)) {
      registeredSystems.when(ECSManagement::systems).thenReturn(systems);

      invokePrivate(
          DrawSystem.class,
          drawSystem,
          "drawOverlays",
          new Class<?>[] {FrameBuffer.class, List.class},
          graded,
          List.of());
    }

    InOrder order = inOrder(graded, batch, overlay);
    order.verify(graded).begin();
    order.verify(batch).begin();
    order.verify(overlay).drawOverlay(batch);
    order.verify(batch).end();
    order.verify(graded).end();
  }

  @Test
  void drawOverlays_processesAndReleasesPendingOutlinesBeforeClearingTheQueue()
      throws Exception {
    DrawSystem.DSData outlinedEntity = data(DepthLayer.Normal.depth(), -1);
    FrameBuffer spriteWithoutOutline = mock(FrameBuffer.class);
    FrameBuffer processedOutline = mock(FrameBuffer.class);
    FrameBuffer layerTarget = mock(FrameBuffer.class);
    FrameBuffer unusedLayerBuffer = mock(FrameBuffer.class);
    Texture spriteTexture = mock(Texture.class);
    Texture outlinedTexture = mock(Texture.class);

    when(spriteWithoutOutline.getColorBufferTexture()).thenReturn(spriteTexture);
    when(processedOutline.getColorBufferTexture()).thenReturn(outlinedTexture);
    when(processedOutline.getWidth()).thenReturn(32);
    when(processedOutline.getHeight()).thenReturn(32);
    when(spriteTexture.getWidth()).thenReturn(32);
    when(spriteTexture.getHeight()).thenReturn(32);
    when(outlinedTexture.getWidth()).thenReturn(32);
    when(outlinedTexture.getHeight()).thenReturn(32);

    // Both FBOs returned by the pool need their own color-buffer texture mocks.
    Texture layerTargetTexture = mock(Texture.class);
    Texture unusedLayerBufferTexture = mock(Texture.class);
    when(layerTarget.getColorBufferTexture()).thenReturn(layerTargetTexture);
    when(unusedLayerBuffer.getColorBufferTexture()).thenReturn(unusedLayerBufferTexture);
    when(fboPool.obtain(320, 200)).thenReturn(layerTarget, unusedLayerBuffer);

    // Resolve the spy arguments before starting Mockito's stubbing operation.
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
    try (MockedStatic<ECSManagement> systems = mockStatic(ECSManagement.class)) {
      systems.when(ECSManagement::systems).thenReturn(Map.of());
      CameraSystem.camera().update();

      invokePrivate(
          DrawSystem.class,
          drawSystemSpy,
          "drawOverlays",
          new Class<?>[] {FrameBuffer.class, List.class},
          frameBuffer(320, 200),
          List.of(outlinedEntity));
    } finally {
      Gdx.gl = previousGl;
    }

    verify(drawSystemSpy).processShaders(outlinedSprite, outlinedShaders, outlinedPosition);

    verify(fboPool).free(spriteWithoutOutline);
    verify(fboPool).free(processedOutline);
    verify(fboPool).free(unusedLayerBuffer);
    verify(fboPool).free(layerTarget);
    verify(gl).glBlendEquation(GL20.GL_FUNC_REVERSE_SUBTRACT);
    verify(gl).glBlendEquation(GL20.GL_FUNC_ADD);
    assertTrue(outlined.isEmpty());
  }
}
