package engine.systems;

import engine.Entity;
import engine.Game;
import engine.components.DrawComponent;
import engine.components.PositionComponent;
import engine.level.Tile;
import engine.rendering.AtmosphereRenderer;
import engine.utils.Point;
import engine.utils.Rectangle;
import engine.utils.Vector2;
import engine.utils.components.MissingComponentException;
import engine.utils.components.draw.shader.ShaderList;
import feature.utils.EntityUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;


import java.lang.reflect.Field;
import java.util.Optional;
import engine.level.elements.ILevel;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;


class RenderEntityPass1Test {

  private DrawSystem drawSystem;

  private Entity entity;
  private DrawComponent dc;
  private PositionComponent pc;
  private ShaderList sl;
  private AtmosphereRenderer ar;
  private ILevel level;

  @BeforeEach
  void setup() throws Exception {
    drawSystem = spy(DrawSystem.getInstance());

    entity = mock(Entity.class);
    dc = mock(DrawComponent.class);
    pc = mock(PositionComponent.class);
    sl = mock(ShaderList.class);

    level = mock(ILevel.class);

    //Reflections
    Field field = DrawSystem.class.getDeclaredField("atmosphere");
    field.setAccessible(true);
    ar = mock(AtmosphereRenderer.class);
    field.set(drawSystem, ar);


    when(entity.fetch(DrawComponent.class))
      .thenReturn(Optional.of(dc));

    when(entity.fetch(PositionComponent.class))
      .thenReturn(Optional.of(pc));

    when(dc.shaders()).thenReturn(sl);


    doNothing().when(drawSystem)
      .processShaderPassesSingleEntity(any());

  }

  @AfterEach
  void cleanup() {
    drawSystem.onEntityChanged(entity, false);
  }

  @Test
  void shouldBuildDSDataWithCorrectComponents() {
    // Arrange
    Entity entity = mock(Entity.class);
    DrawComponent dc = mock(DrawComponent.class);
    PositionComponent pc = mock(PositionComponent.class);

    when(entity.fetch(DrawComponent.class))
      .thenReturn(Optional.of(dc));

    when(entity.fetch(PositionComponent.class))
      .thenReturn(Optional.of(pc));

    // Act
    DrawSystem.DSData result = DrawSystem.DSData.build(entity);

    // Assert
    assertSame(entity, result.e());
    assertSame(dc, result.dc());
    assertSame(pc, result.pc());
  }

  @Test
  void shouldThrowExceptionWhenDrawComponentIsMissing() {
    // Arrange
    Entity entity = mock(Entity.class);

    when(entity.fetch(DrawComponent.class))
      .thenReturn(Optional.empty());

    //Act & Assert
    assertThrows(MissingComponentException.class, () -> DrawSystem.DSData.build(entity));

    verify(entity).fetch(DrawComponent.class);
    verify(entity, never()).fetch(PositionComponent.class);
  }

  @Test
  void shouldThrowExceptionWhenPositionComponentIsMissing() {
    // Arrange
    Entity entity = mock(Entity.class);
    DrawComponent dc = mock(DrawComponent.class);

    when(entity.fetch(DrawComponent.class))
      .thenReturn(Optional.of(dc));

    when(entity.fetch(PositionComponent.class))
      .thenReturn(Optional.empty());

    // Act & Assert
    assertThrows(MissingComponentException.class, ()-> DrawSystem.DSData.build(entity));

    verify(entity).fetch(DrawComponent.class);
    verify(entity).fetch(PositionComponent.class);
  }

  @Test
  void areEntitiesAddedToPositionsInAtmosphereRenderer(){
    //Arrange
    AtmosphereRenderer ar = new AtmosphereRenderer();
    Point mockedPoint = new Point(2.0f, 1.0f);

    when(pc.position()).thenReturn(mockedPoint);
    ar.addEntity(entity, dc, pc, true);
    Point pointInPositions = ar.getPosition(entity);

    //Assert
    assertEquals(mockedPoint, pointInPositions);
  }

  @Test
  void shouldProcessShadersWhenShadersAreEnabled() {

    when(sl.hasEnabledShaders()).thenReturn(true);

    doNothing().when(ar).addEntity(any(), any(), any(), anyBoolean());

    drawSystem.onEntityChanged(entity, true);
    drawSystem.renderEntitiesPass1();

    verify(drawSystem, times(1))
      .processShaderPassesSingleEntity(any());
  }

  @Test
  void shouldNotProcessShadersWhenNoShadersAreEnabled() {

    when(sl.hasEnabledShaders()).thenReturn(false);

    doNothing().when(ar).addEntity(any(), any(), any(), anyBoolean());

    drawSystem.onEntityChanged(entity, true);
    drawSystem.renderEntitiesPass1();

    verify(drawSystem, never())
      .processShaderPassesSingleEntity(any());
  }

  @Test
  void shouldDrawWhenEntityIsInsideCamera() {
    doNothing().when(ar).addEntity(any(), any(), any(), anyBoolean());

    Point p = new Point(20.0f, 20.0f);
    when(pc.position()).thenReturn(p);

    when(dc.getWidth()).thenReturn(20.0f);
    when(dc.getHeight()).thenReturn(20.0f);

    Vector2 vec = mock(Vector2.class);
    when(pc.scale()).thenReturn(vec);
    when(vec.x()).thenReturn(1.0f);
    when(vec.y()).thenReturn(1.0f);

    when(dc.shaders()).thenReturn(sl);
    when(sl.hasEnabledShaders()).thenReturn(true);

    when(dc.isVisible()).thenReturn(true);

    try (MockedStatic<CameraSystem> mockedCS =
                 Mockito.mockStatic(CameraSystem.class);
         MockedStatic<EntityUtils> mockedEU =
                 Mockito.mockStatic(EntityUtils.class);
         MockedStatic<Game> mockedGame =
                 Mockito.mockStatic(Game.class)) {

      mockedCS.when(CameraSystem::getCameraWorldBounds)
              .thenReturn(new Rectangle(100f, 100f, 20f, 20f));

      mockedEU.when(() -> EntityUtils.getPosition(any()))
              .thenReturn(p);

      mockedGame.when(Game::currentLevel)
              .thenReturn(Optional.of(level));

      DrawSystem.DSData ds = new DrawSystem.DSData(entity, dc, pc);

      assertTrue(drawSystem.shouldDraw(ds));
    }
  }

  @Test
  void shouldNotDrawWhenEntityIsOutsideCamera() {
    doNothing().when(ar).addEntity(any(), any(), any(), anyBoolean());

    Point p = new Point(200.0f, 200.0f);
    when(pc.position()).thenReturn(p);

    when(dc.getWidth()).thenReturn(20.0f);
    when(dc.getHeight()).thenReturn(20.0f);

    Vector2 vec = mock(Vector2.class);
    when(pc.scale()).thenReturn(vec);
    when(vec.x()).thenReturn(1.0f);
    when(vec.y()).thenReturn(1.0f);

    when(dc.shaders()).thenReturn(sl);
    when(sl.hasEnabledShaders()).thenReturn(true);

    when(dc.isVisible()).thenReturn(true);

    try (MockedStatic<CameraSystem> mockedCS =
                 Mockito.mockStatic(CameraSystem.class);
         MockedStatic<EntityUtils> mockedEU =
                 Mockito.mockStatic(EntityUtils.class);
         MockedStatic<Game> mockedGame =
                 Mockito.mockStatic(Game.class)) {

      mockedCS.when(CameraSystem::getCameraWorldBounds)
              .thenReturn(new Rectangle(100f, 100f, 20f, 20f));

      mockedEU.when(() -> EntityUtils.getPosition(any()))
              .thenReturn(p);

      mockedGame.when(Game::currentLevel)
              .thenReturn(Optional.of(level));

      DrawSystem.DSData ds = new DrawSystem.DSData(entity, dc, pc);

      assertFalse(drawSystem.shouldDraw(ds));
    }
  }

  @Test
  void shouldDrawWhenTileIsVisibleAndEntityIsOutsideCamera() {
    doNothing().when(ar).addEntity(any(), any(), any(), anyBoolean());

    Point p = new Point(200.0f, 200.0f);
    when(pc.position()).thenReturn(p);

    when(dc.getWidth()).thenReturn(20.0f);
    when(dc.getHeight()).thenReturn(20.0f);

    Vector2 vec = mock(Vector2.class);
    when(pc.scale()).thenReturn(vec);
    when(vec.x()).thenReturn(1.0f);
    when(vec.y()).thenReturn(1.0f);

    when(dc.shaders()).thenReturn(sl);
    when(sl.hasEnabledShaders()).thenReturn(true);

    when(dc.isVisible()).thenReturn(true);

    try (MockedStatic<CameraSystem> mockedCS =
                 Mockito.mockStatic(CameraSystem.class);
         MockedStatic<EntityUtils> mockedEU =
                 Mockito.mockStatic(EntityUtils.class);
         MockedStatic<Game> mockedGame =
                 Mockito.mockStatic(Game.class)) {

      mockedCS.when(CameraSystem::getCameraWorldBounds)
              .thenReturn(new Rectangle(100f, 100f, 20f, 20f));

      mockedEU.when(() -> EntityUtils.getPosition(any()))
              .thenReturn(p);

      mockedGame.when(Game::currentLevel)
              .thenReturn(Optional.of(level));

      Tile tile = mock(Tile.class);

      when(tile.visible()).thenReturn(true);

      when(level.tileAt(any(Point.class))).thenReturn(Optional.of(tile));

      DrawSystem.DSData ds = new DrawSystem.DSData(entity, dc, pc);

      assertTrue(drawSystem.shouldDraw(ds));
    }
  }

  @Test
  void shouldNotDrawWhenDrawComponentIsNotVisible() {
    when(dc.isVisible()).thenReturn(false);

    DrawSystem.DSData ds = new DrawSystem.DSData(entity, dc, pc);

    assertFalse(drawSystem.shouldDraw(ds));
  }
}
