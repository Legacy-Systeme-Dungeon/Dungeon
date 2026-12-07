package engine.rendering.renderingPipeline;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.math.Affine2;
import engine.Game;
import engine.components.DrawComponent;
import engine.rendering.renderingPipeline.entities.DSData;
import engine.systems.CameraSystem;
import engine.utils.Point;
import engine.utils.Rectangle;
import engine.utils.Vector2;
import engine.utils.components.draw.BlendUtils;
import engine.utils.components.draw.ColorUtils;
import engine.utils.components.draw.DrawConfig;
import feature.utils.EntityUtils;

import java.util.*;

/**
 * Utility class to handle basic draw functionality for the rendering pipeline and the render passes
 */
public class DrawHandler {

  /**
   * Draws an entity's shader result at the entity, with the shaders' padding around the sprite.
   *
   * @param dsd    the data record of the entity
   * @param shaded the shader result, rendered by {@link RenderPass#processShaders}
   */
  public static void drawShaded(RenderContext renderContext, final DSData dsd, final FrameBuffer shaded) {
    Texture fboTexture = shaded.getColorBufferTexture();

    float worldWidth = dsd.dc().getWidth();
    float worldHeight = dsd.dc().getHeight();

    float padding = dsd.dc().shaders().getTotalPadding();
    float paddingX = padding / dsd.dc().getSpriteWidth();
    float paddingY = padding / dsd.dc().getSpriteHeight();

    // Final world size includes padding on all sides
    Vector2 finalWorldSize =
      Vector2.of(
        worldWidth + 2 * paddingX * worldWidth, worldHeight + 2 * paddingY * worldHeight);

    // Scale is being factored into the transformation everywhere except the position, since it is
    // passed directly to the draw method. Thus, we need to factor it in here to offset the
    // padding.
    Point offsetPosition =
      dsd.pc()
        .position()
        .translate(
          -paddingX * dsd.pc().scale().x() * worldWidth,
          -paddingY * dsd.pc().scale().y() * worldHeight);

    DrawConfig conf = makeConfig(dsd, finalWorldSize, dsd.pc().scale());
    draw(renderContext, offsetPosition, fboTexture, conf);
  }

  /**
   * Draws the FBO texture at the world position. This method handles the vertical flip required for
   * FBO textures and applies the world transform using the standard Affine2 transformation.
   *
   * @param position the world position where the texture should be drawn
   * @param texture  the region to draw
   * @param config   the {@link DrawConfig} controlling the drawing parameters
   */
  public static void draw(RenderContext renderContext, final Point position, final Texture texture, final DrawConfig config) {
    BlendUtils.setBlending(renderContext.batch());
    renderContext.fboRegion().setRegion(texture);
    renderContext.fboRegion().flip(config.mirrored(), true);
    Affine2 transform = makeTransform(position, config);
    renderContext.batch()
      .setColor(config.tintColor() != -1 ? ColorUtils.pmaColor(config.tintColor()) : Color.WHITE);
    renderContext.batch().draw(renderContext.fboRegion(), config.size().x(), config.size().y(), transform);
  }

  public static void draw(RenderContext renderContext, final DSData dsd) {
    Sprite sprite = dsd.dc().getSprite();
    DrawConfig conf =
      makeConfig(dsd, Vector2.of(dsd.dc().getWidth(), dsd.dc().getHeight()), dsd.pc().scale());
    draw(renderContext, dsd.pc().position(), sprite, conf);
  }

  /**
   * Draws a sprite at a given position with the specified configuration and rotation.
   *
   * <p>The sprite will only be drawn if its position is within the camera's frustum.
   *
   * @param position the world position where the sprite should be drawn
   * @param sprite   the {@link Sprite} to draw
   * @param config   the {@link DrawConfig} controlling scaling, tint, and offset
   */
  public static void draw(RenderContext renderContext, final Point position, final Sprite sprite, final DrawConfig config) {
    BlendUtils.setBlending(renderContext.batch());
    Affine2 transform = makeTransform(position, config);
    renderContext.batch()
      .setColor(config.tintColor() != -1 ? ColorUtils.pmaColor(config.tintColor()) : Color.WHITE);
    renderContext.batch().draw(sprite, config.size().x(), config.size().y(), transform);
  }

  public static DrawConfig makeConfig(DSData dsd, Vector2 size, Vector2 scale) {
    return new DrawConfig(
      Vector2.ZERO,
      size,
      scale,
      dsd.dc().tintColor(),
      dsd.dc().currentAnimation().getConfig().mirrored(),
      dsd.pc().rotation());
  }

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
  public static boolean shouldDraw(DSData data) {
    if (!data.dc().isVisible()) {
      return false;
    }

    Rectangle cameraBounds = CameraSystem.getCameraWorldBounds();

    Point pos = data.pc().position();
    float width = data.dc().getWidth() * data.pc().scale().x();
    float height = data.dc().getHeight() * data.pc().scale().y();
    List<Point> corners =
      List.of(
        pos.translate(0, 0),
        pos.translate(width, 0),
        pos.translate(0, height),
        pos.translate(width, height));
    Point entityCenter = EntityUtils.getPosition(data.e());

    return Game.currentLevel()
      .map(
        level ->
          cameraBounds.intersects(new Rectangle(width, height, pos.x(), pos.y()))
            || corners.stream().anyMatch(cameraBounds::contains)
            || level.tileAt(entityCenter).filter(tile -> tile.visible()).isPresent())
      .orElse(false);
  }

  public static Affine2 makeTransform(Point pos, DrawConfig cfg) {
    float scaleX = cfg.scale().x() * (cfg.mirrored() ? -1f : 1f);
    float scaleY = cfg.scale().y();
    return new Affine2()
      .setToTranslation(pos.x(), pos.y())
      .scale(scaleX, scaleY)
      .translate(cfg.mirrored() ? cfg.size().x() * -1 : 0f, 0f) // adjust for mirroring offset
      .translate(cfg.size().x() / 2f, cfg.size().y() / 2f)
      .rotate(cfg.rotation())
      .translate(-cfg.size().x() / 2f, -cfg.size().y() / 2f);
  }

  // TODO: we only need the grounded depths. pass that instead
  // TODO: EntityRenderPass should use this
  public static boolean isGrounded(RenderContext renderContext, DrawComponent dc) {
    for (int depth : renderContext.GROUNDED_DEPTHS()) {
      if (dc.depth() == depth) return true;
    }
    return false;
  }

}
