
package engine.systems;

import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import engine.Entity;
import engine.components.DrawComponent;
import engine.components.PositionComponent;
import engine.utils.components.draw.shader.OutlineShader;
import engine.utils.components.draw.shader.ShaderList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.*;

class DrawSystemShaderPassTest {

  private Entity testEntity;

  @AfterEach
  void tearDown() {
    // Remove only the cache entry created by this test
    if (testEntity != null) {
      DrawSystem.getInstance().entityFboCache.remove(testEntity);
    }
  }

  @Test
  void shouldProcessShadersWithCorrectComponents() {
    // Arrange
    testEntity = mock(Entity.class);
    DrawComponent dc = mock(DrawComponent.class);
    PositionComponent pc = mock(PositionComponent.class);

    Sprite sprite = mock(Sprite.class);
    ShaderList shaders = mock(ShaderList.class);
    OutlineShader outline = mock(OutlineShader.class);
    FrameBuffer generated = mock(FrameBuffer.class);

    when(dc.getSprite()).thenReturn(sprite);
    when(dc.shaders()).thenReturn(shaders);
    when(shaders.getEnabledSorted()).thenReturn(List.of(outline));

    DrawSystem drawSystem = spy(DrawSystem.getInstance());

    // Avoid actual OpenGL rendering
    doReturn(generated)
      .when(drawSystem)
      .processShaders(sprite, shaders, pc);

    DrawSystem.DSData dsd =
      new DrawSystem.DSData(testEntity, dc, pc);

    // Act
    drawSystem.processShaderPassesSingleEntity(dsd);

    // Assert
    InOrder inOrder = inOrder(outline, drawSystem);

    inOrder.verify(outline).drawsOutline(false);
    inOrder.verify(drawSystem).processShaders(sprite, shaders, pc);
    inOrder.verify(outline).drawsOutline(true);
  }

  @Test
  void shouldStoreGeneratedFrameBufferInCache() {
    // Arrange
    testEntity = mock(Entity.class);
    DrawComponent dc = mock(DrawComponent.class);
    PositionComponent pc = mock(PositionComponent.class);

    Sprite sprite = mock(Sprite.class);
    ShaderList shaders = mock(ShaderList.class);
    FrameBuffer generated = mock(FrameBuffer.class);

    when(dc.getSprite()).thenReturn(sprite);
    when(dc.shaders()).thenReturn(shaders);
    when(shaders.getEnabledSorted()).thenReturn(List.of());

    DrawSystem drawSystem = spy(DrawSystem.getInstance());

    doReturn(generated)
      .when(drawSystem)
      .processShaders(sprite, shaders, pc);

    DrawSystem.DSData dsd =
      new DrawSystem.DSData(testEntity, dc, pc);

    // Act
    drawSystem.processShaderPassesSingleEntity(dsd);

    // Assert
    assertSame(
      generated,
      drawSystem.entityFboCache.get(testEntity)
    );
  }
}
