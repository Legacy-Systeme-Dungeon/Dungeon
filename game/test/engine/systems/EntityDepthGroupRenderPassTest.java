package engine.systems;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import engine.Entity;
import engine.components.DrawComponent;
import engine.components.PositionComponent;
import engine.rendering.AtmosphereRenderer;
import engine.utils.components.draw.FrameBufferPool;
import engine.utils.components.draw.shader.ShaderList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class EntityDepthGroupRenderPassTest {


  /*Tests:
  sortedEntities ist leer
  depth Gruppe ist vorhanden, aber leer -> if Bedingung ist false
  prepareEntityGroup: bei leerer Liste, nicht zeichenbare Entitys, mehrere Zeichenbare Entities
  *
  *
  *
  * */
  private DrawSystem drawSystem;
  private AtmosphereRenderer ar;

  private GL20 originalGl;
  private GL20 gl;

  private Entity entity;
  private DrawComponent dc;
  private PositionComponent pc;
  private ShaderList sl;

  private FrameBufferPool FBO_POOL;
  private FrameBufferPool originalPool;
  private FrameBuffer frameBuffer;

  private Field fboField;

  private SpriteBatch spriteBatch;

  @BeforeEach
  void setup() throws Exception {
    drawSystem = spy(DrawSystem.getInstance());

    FBO_POOL = mock(FrameBufferPool.class);
    frameBuffer = mock(FrameBuffer.class);

    fboField = DrawSystem.class.getDeclaredField("FBO_POOL");
    fboField.setAccessible(true);

    originalPool = (FrameBufferPool) fboField.get(drawSystem);
    fboField.set(drawSystem, FBO_POOL);

    spriteBatch = mock(SpriteBatch.class);

    originalGl = Gdx.gl;
    gl = mock(GL20.class);
    Gdx.gl = gl;

    entity = mock(Entity.class);
    dc = mock(DrawComponent.class);
    pc = mock(PositionComponent.class);
    sl = mock(ShaderList.class);

    // Reflections
    Field field = DrawSystem.class.getDeclaredField("atmosphere");
    field.setAccessible(true);
    ar = mock(AtmosphereRenderer.class);
    field.set(drawSystem, ar);

    when(entity.fetch(DrawComponent.class)).thenReturn(Optional.of(dc));

    when(entity.fetch(PositionComponent.class)).thenReturn(Optional.of(pc));

    when(dc.shaders()).thenReturn(sl);

    doNothing().when(drawSystem).processShaderPassesSingleEntity(any());
  }

  @AfterEach
  void cleanup() throws IllegalAccessException {
    drawSystem.onEntityChanged(entity, false);
    Gdx.gl = originalGl;
    fboField.set(null, originalPool);
  }

  @Test
  void doesRenderSceneNotProcessEntitiesDepthGroupsIfSortedEntitiesIsEmpty() {

    // Aufrufe vor der For-Schleife
    doNothing().when(drawSystem).renderEntitiesPass1();
    doNothing().when(ar).hide(any());
    doReturn(mock(FrameBuffer.class)).when(FBO_POOL).obtain(anyInt(), anyInt());
    doNothing().when(drawSystem).setTextureFiltering(any());
    doReturn(mock(FrameBuffer.class)).when(drawSystem).drawToIntermediateFbo(any(), any(), anyInt(), anyInt());

    // Aufrufe nach der For-Schleife
    doNothing().when(frameBuffer).begin();
    doNothing().when(Gdx.gl).glClearColor(anyFloat(), anyFloat(), anyFloat(), anyFloat());
    doNothing().when(Gdx.gl).glClear(any());
    doNothing().when(spriteBatch).setProjectionMatrix(any());
    doNothing().when(spriteBatch).begin();
    doNothing().when(spriteBatch).setColor(any());


    TreeMap<Integer, List<Entity>> sortedEntities = drawSystem.getSortedEntities();
    sortedEntities.clear();

    drawSystem.renderScene();

    verify(drawSystem, never()).drawToIntermediateFbo(
      any(), any(), anyInt(), anyInt());
  }
}
