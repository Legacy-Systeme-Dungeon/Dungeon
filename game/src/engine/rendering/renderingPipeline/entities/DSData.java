package engine.rendering.renderingPipeline.entities;

import engine.Entity;
import engine.components.DrawComponent;
import engine.components.PositionComponent;
import engine.utils.components.MissingComponentException;

public record DSData(Entity e, DrawComponent dc, PositionComponent pc) {
  /**
   * Builds the data record used by this system.
   *
   * @param entity The entity with a DrawComponent and a PositionComponent
   * @return The data record
   */
  public static DSData build(final Entity entity) {
    DrawComponent dc =
      entity
        .fetch(DrawComponent.class)
        .orElseThrow(() -> MissingComponentException.build(entity, DrawComponent.class));
    PositionComponent pc =
      entity
        .fetch(PositionComponent.class)
        .orElseThrow(() -> MissingComponentException.build(entity, PositionComponent.class));
    return new DSData(entity, dc, pc);
  }
}
