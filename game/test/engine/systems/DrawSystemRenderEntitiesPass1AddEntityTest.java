package engine.systems;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import engine.Entity;
import engine.components.DrawComponent;
import engine.components.PositionComponent;
import engine.rendering.AtmosphereRenderer;
import engine.utils.components.draw.DepthLayer;

/** Regression tests for the arguments forwarded to AtmosphereRenderer.addEntity(). */
class DrawSystemRenderEntitiesPass1AddEntityTest {

  private DrawSystem drawSystem;
  private AtmosphereRenderer atmosphere;
  private AtmosphereRenderer previousAtmosphere;
  private TreeMap<Integer, List<Entity>> sortedEntities;
  private TreeMap<Integer, List<Entity>> previousSortedEntities;

  @BeforeEach
  @SuppressWarnings("unchecked")
  void setUp() throws Exception {
    drawSystem = DrawSystem.getInstance();

    Field atmosphereField = DrawSystem.class.getDeclaredField("atmosphere");
    atmosphereField.setAccessible(true);
    previousAtmosphere = (AtmosphereRenderer) atmosphereField.get(drawSystem);
    atmosphere = mock(AtmosphereRenderer.class);
    atmosphereField.set(drawSystem, atmosphere);

    // Isolate this test from entities that may have been registered by other tests.
    Field sortedEntitiesField = DrawSystem.class.getDeclaredField("sortedEntities");
    sortedEntitiesField.setAccessible(true);
    sortedEntities = (TreeMap<Integer, List<Entity>>) sortedEntitiesField.get(drawSystem);
    previousSortedEntities = new TreeMap<>(sortedEntities);
    sortedEntities.clear();
  }

  @AfterEach
  void tearDown() throws Exception {
    // Restore the singleton's entity groups and atmosphere even when an assertion fails.
    sortedEntities.clear();
    sortedEntities.putAll(previousSortedEntities);

    Field atmosphereField = DrawSystem.class.getDeclaredField("atmosphere");
    atmosphereField.setAccessible(true);
    atmosphereField.set(drawSystem, previousAtmosphere);
  }

  @Test
  void forwardsEntityComponentsAndCorrectGroundedFlagToAtmosphereInDepthOrder() {
    // Arrange: only Normal and Player are grounded; Ground and AbovePlayer are not.
    TestEntity ground = registerInvisibleEntity(DepthLayer.Ground.depth());
    TestEntity normal = registerInvisibleEntity(DepthLayer.Normal.depth());
    TestEntity player = registerInvisibleEntity(DepthLayer.Player.depth());
    TestEntity abovePlayer = registerInvisibleEntity(DepthLayer.AbovePlayer.depth());

    // Act
    drawSystem.renderEntitiesPass1();

    // Assert: the exact entity and component instances, plus the grounded flag, are forwarded.
    InOrder order = inOrder(atmosphere);
    order.verify(atmosphere)
        .addEntity(ground.entity(), ground.drawComponent(), ground.positionComponent(), false);
    order.verify(atmosphere)
        .addEntity(normal.entity(), normal.drawComponent(), normal.positionComponent(), true);
    order.verify(atmosphere)
        .addEntity(player.entity(), player.drawComponent(), player.positionComponent(), true);
    order.verify(atmosphere)
        .addEntity(
            abovePlayer.entity(), abovePlayer.drawComponent(), abovePlayer.positionComponent(), false);
    verifyNoMoreInteractions(atmosphere);
  }

  private TestEntity registerInvisibleEntity(int depth) {
    Entity entity = mock(Entity.class);
    DrawComponent drawComponent = mock(DrawComponent.class);
    PositionComponent positionComponent = new PositionComponent(10f, 20f);

    when(entity.fetch(DrawComponent.class)).thenReturn(Optional.of(drawComponent));
    when(entity.fetch(PositionComponent.class)).thenReturn(Optional.of(positionComponent));
    when(drawComponent.depth()).thenReturn(depth);
    // shouldDraw() exits immediately for invisible entities, keeping this test focused on addEntity().
    when(drawComponent.isVisible()).thenReturn(false);

    drawSystem.triggerOnAdd(entity);
    return new TestEntity(entity, drawComponent, positionComponent);
  }

  private record TestEntity(
      Entity entity, DrawComponent drawComponent, PositionComponent positionComponent) {}
}
