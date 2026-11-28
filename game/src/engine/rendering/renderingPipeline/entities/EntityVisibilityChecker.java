package engine.rendering.renderingPipeline.entities;

import engine.Game;
import engine.components.DrawComponent;
import engine.level.Tile;
import engine.systems.CameraSystem;
import engine.utils.Point;
import engine.utils.Rectangle;
import feature.utils.EntityUtils;

import java.util.List;

/**
 * Determines whether an entity should be rendered based on its visibility
 * and its position relative to the camera and visible tiles.
 *
 * <p>Used by rendering passes to ensure consistent entity visibility checks.
 */
public class EntityVisibilityChecker {

  /**
   * Checks if an entity should be drawn. By checking:
   *
   * <ol>
   *   <li>The entity itself is visible
   *   <li>Any corner of the sprite is visible
   * </ol>
   *
   * @param data the components of the entity to check
   * @return true if the entity should be drawn, false otherwise
   * @see DrawComponent#isVisible()
   */
  public boolean shouldDraw(DSData data) {
    if (!data.dc().isVisible()) {
      return false;
    }

    Rectangle cameraBounds = CameraSystem.getCameraWorldBounds();

    Point pos = data.pc().position();
    float width = data.dc().getWidth() * data.pc().scale().x();
    float height = data.dc().getHeight() * data.pc().scale().y();

    List<Point> corners = List.of(
      pos.translate(0, 0),
      pos.translate(width, 0),
      pos.translate(0, height),
      pos.translate(width, height)
    );

    Point entityCenter = EntityUtils.getPosition(data.e());

    return Game.currentLevel()
      .map(level ->
        cameraBounds.intersects(
          new Rectangle(width, height, pos.x(), pos.y())
        )
          || corners.stream().anyMatch(cameraBounds::contains)
          || level.tileAt(entityCenter)
          .filter(Tile::visible)
          .isPresent()
      )
      .orElse(false);
  }
}
