package engine.systems;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import engine.Entity;
import engine.components.DrawComponent;
import engine.components.PositionComponent;
import engine.systems.DrawSystem.DSData;
import engine.utils.components.draw.FrameBufferPool;
import engine.utils.components.draw.shader.OutlineShader;
import engine.utils.components.draw.shader.ShaderList;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


public class DrawFinalTest {

  private DrawSystem drawSystem;
  private Entity entity;
  private DrawComponent drawComponent;
  private PositionComponent positionComponent;
  private ShaderList shaderList;
  private DrawSystem.DSData data;

  @BeforeEach
  void setUp() {
    drawSystem = spy(DrawSystem.getInstance());
    entity = mock(Entity.class);
    drawComponent = mock(DrawComponent.class);
    positionComponent = mock(PositionComponent.class);
    shaderList = mock(ShaderList.class);

    when(entity.fetch(DrawComponent.class)).thenReturn(Optional.of(drawComponent));

    when(entity.fetch(PositionComponent.class)).thenReturn(Optional.of(positionComponent));

    when(drawComponent.shaders()).thenReturn(shaderList);

    data = DrawSystem.DSData.build(entity);
  }

  @AfterEach
  void afterEach() {
    drawSystem.entityFboCache.clear();
    drawSystem.outlined.clear();
  }

  @Test
  void doesDrawFinalCallDrawWhenNoFramebufferExists() {

    doNothing().when(drawSystem).draw(any());
    doNothing().when(drawSystem).drawShaded(any(), any());

    drawSystem.drawFinal(data);

    verify(drawSystem).draw(data);
    verify(drawSystem, never()).drawShaded(any(), any());
  }

  @Test
  void doesDrawFinalCallDrawShadedIfAFramebufferExists() {

    FrameBuffer fbo = mock(FrameBuffer.class);

    drawSystem.putEntityFboCache(entity, fbo);

    doNothing().when(drawSystem).drawShaded(any(), any());

    drawSystem.drawFinal(data);

    verify(drawSystem).drawShaded(data, fbo);
  }

  @Test
  void doesDrawFinalFreeFramebufferIfNoOutlineExists() throws IllegalAccessException, NoSuchFieldException {

    java.lang.reflect.Field poolField = DrawSystem.class.getDeclaredField("FBO_POOL");
    poolField.setAccessible(true);

    FrameBufferPool originalPool = (FrameBufferPool) poolField.get(drawSystem);

    FrameBufferPool pool = mock(FrameBufferPool.class);
    poolField.set(drawSystem, pool);

    FrameBuffer fbo = mock(FrameBuffer.class);

    drawSystem.putEntityFboCache(entity, fbo);

    doNothing().when(drawSystem).drawShaded(any(), any());
    when(shaderList.getEnabledSorted()).thenReturn(Collections.emptyList());

    try {
      drawSystem.drawFinal(data);
      assertFalse(DrawSystem.hasOutline(shaderList));
      verify(pool).free(fbo);
    } finally {
      poolField.set(drawSystem, originalPool);
    }
  }

  @Test
  void doesDrawFinalRemoveTheRightFramebufferFromCacheIfNoOutlineExists() {

    FrameBuffer correctFbo = mock(FrameBuffer.class);
    FrameBuffer wrongFbo = mock(FrameBuffer.class);

    Entity otherEntity = mock(Entity.class);

    drawSystem.putEntityFboCache(entity, correctFbo);
    drawSystem.putEntityFboCache(otherEntity, wrongFbo);

    doNothing().when(drawSystem).drawShaded(any(), any());

    drawSystem.drawFinal(data);

    assertFalse(drawSystem.entityFboCache.containsKey(entity));
    assertSame(wrongFbo, drawSystem.entityFboCache.get(otherEntity));
  }

  @Test
  void doesDrawFinalPutTheFramebufferInMapOutlinedIfAnEntityHasAOutline() {

    FrameBuffer fbo = mock(FrameBuffer.class);

    OutlineShader os = mock(OutlineShader.class);

    drawSystem.putEntityFboCache(entity, fbo);

    doNothing().when(drawSystem).drawShaded(any(), any());
    when(shaderList.getEnabledSorted()).thenReturn(List.of(os));

    drawSystem.drawFinal(data);
    assertTrue(DrawSystem.hasOutline(shaderList));
    assertTrue(drawSystem.outlined.containsKey(data));
  }
}
