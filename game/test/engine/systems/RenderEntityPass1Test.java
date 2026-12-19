package engine.systems;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import engine.Entity;
import engine.components.DrawComponent;
import engine.components.PositionComponent;
import engine.rendering.AtmosphereRenderer;
import engine.utils.Point;
import engine.utils.components.MissingComponentException;
import engine.utils.components.draw.shader.ShaderList;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

class RenderEntityPass1Test {

  private DrawSystem drawSystem;

  private Entity entity;
  private DrawComponent dc;
  private PositionComponent pc;
  private ShaderList sl;
  private AtmosphereRenderer ar;

  private MockedStatic<DrawSystem> mockedStatic;

  @BeforeEach
  void setup() throws Exception {
    drawSystem = spy(DrawSystem.getInstance());

    mockedStatic = Mockito.mockStatic(DrawSystem.class, Mockito.CALLS_REAL_METHODS);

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

    mockedStatic.when(() -> DrawSystem.shouldDraw(any())).thenReturn(true);
  }

  @AfterEach
  void cleanup() {
    mockedStatic.close();
    drawSystem.onEntityChanged(entity, false);
  }

  void setUpAtmosphere() {
    ar = new AtmosphereRenderer();
  }

  @Test
  void shouldBuildDSDataWithCorrectComponents() {

    Entity entity = mock(Entity.class);
    DrawComponent dc = mock(DrawComponent.class);
    PositionComponent pc = mock(PositionComponent.class);

    when(entity.fetch(DrawComponent.class)).thenReturn(Optional.of(dc));

    when(entity.fetch(PositionComponent.class)).thenReturn(Optional.of(pc));

    DrawSystem.DSData result = DrawSystem.DSData.build(entity);

    assertSame(entity, result.e());
    assertSame(dc, result.dc());
    assertSame(pc, result.pc());
  }

  @Test
  void shouldThrowExceptionWhenDrawComponentIsMissing() {

    Entity entity = mock(Entity.class);

    when(entity.fetch(DrawComponent.class)).thenReturn(Optional.empty());

    assertThrows(MissingComponentException.class, () -> DrawSystem.DSData.build(entity));

    verify(entity).fetch(DrawComponent.class);
    verify(entity, never()).fetch(PositionComponent.class);
  }

  @Test
  void shouldThrowExceptionWhenPositionComponentIsMissing() {

    Entity entity = mock(Entity.class);
    DrawComponent dc = mock(DrawComponent.class);

    when(entity.fetch(DrawComponent.class)).thenReturn(Optional.of(dc));

    when(entity.fetch(PositionComponent.class)).thenReturn(Optional.empty());

    assertThrows(MissingComponentException.class, () -> DrawSystem.DSData.build(entity));

    verify(entity).fetch(DrawComponent.class);
    verify(entity).fetch(PositionComponent.class);
  }

  @Test
  void areEntitiesCorrectlyAddedToPositionsInAtmosphereRenderer() {

    setUpAtmosphere();
    Point mockedPoint = new Point(2.0f, 1.0f);

    when(pc.position()).thenReturn(mockedPoint);
    ar.addEntity(entity, dc, pc, true);
    Point pointInPositions = ar.getPosition(entity);

    assertEquals(mockedPoint, pointInPositions);
  }

  @Test
  void isAnEmptyListOfSortedEntitiesCorrectlyHandled() {

    TreeMap<Integer, List<Entity>> sortedEntities = drawSystem.getSortedEntities();
    sortedEntities.clear();
    drawSystem.renderEntitiesPass1();

    assertDoesNotThrow(() -> drawSystem.renderEntitiesPass1());
  }

  @Test
  void isVariableGroundedCorrectlySetTrueInMapSortedEntities() {

    setUpAtmosphere();

    when(dc.depth()).thenReturn(0);

    drawSystem.onEntityChanged(entity, true);
    drawSystem.renderEntitiesPass1();

    assertTrue(DrawSystem.isGrounded(dc));
  }

  @Test
  void isVariableGroundedCorrectlySetFalseInMapSortedEntities() {

    setUpAtmosphere();

    when(dc.depth()).thenReturn(1000);

    drawSystem.onEntityChanged(entity, true);
    drawSystem.renderEntitiesPass1();

    assertFalse(DrawSystem.isGrounded(dc));
  }

  @Test
  void shouldProcessShadersWhenShadersAreEnabled() {

    when(sl.hasEnabledShaders()).thenReturn(true);

    doNothing().when(ar).addEntity(any(), any(), any(), anyBoolean());

    drawSystem.onEntityChanged(entity, true);
    drawSystem.renderEntitiesPass1();

    verify(drawSystem, times(1)).processShaderPassesSingleEntity(any());
  }

  @Test
  void shouldNotProcessShadersWhenNoShadersAreEnabled() {

    when(sl.hasEnabledShaders()).thenReturn(false);

    doNothing().when(ar).addEntity(any(), any(), any(), anyBoolean());

    drawSystem.onEntityChanged(entity, true);
    drawSystem.renderEntitiesPass1();

    verify(drawSystem, never()).processShaderPassesSingleEntity(any());
  }
}
