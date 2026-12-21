package engine.rendering.renderingPipeline.passes;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import engine.rendering.renderingPipeline.RenderContext;
import engine.rendering.renderingPipeline.RenderPass;
import engine.systems.CameraSystem;
import engine.utils.components.draw.DepthLayer;

/**
 * Composes the layers of the scene into a single framebuffer.
 */
public class LayerCompositionRenderPass extends RenderPass {

  /**
   * Composes the layers of the scene into a single framebuffer.
   */
  @Override
  public void render(RenderContext renderContext) {
    int sceneWidth = renderContext.atmosphereRenderer().width();
    int sceneHeight = renderContext.atmosphereRenderer().height();
    FrameBuffer fbo = renderContext.fboA();

    fbo.begin();
    Gdx.gl.glClearColor(0f, 0f, 0f, 0f);
    Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

    renderContext.batch().setProjectionMatrix(renderContext.fboProjectionMatrix().setToOrtho2D(0, 0, sceneWidth, sceneHeight));
    renderContext.batch().begin();
    renderContext.batch().setColor(Color.WHITE);

    renderContext.depthFbos()
      .headMap(DepthLayer.Level.depth(), true)
      .values()
      .forEach(f -> drawFboToBatch(renderContext, f, sceneWidth, sceneHeight));
    drawFboToBatch(renderContext, renderContext.levelFbo(), sceneWidth, sceneHeight);
    renderContext.depthFbos()
      .tailMap(DepthLayer.Level.depth(), false)
      .values()
      .forEach(f -> drawFboToBatch(renderContext, f, sceneWidth, sceneHeight));

    renderContext.batch().setProjectionMatrix(CameraSystem.camera().combined);
    renderContext.atmosphereRenderer().drawParticles(renderContext.batch());

    renderContext.batch().end();
    fbo.end();

    renderContext.FBO_POOL().free(renderContext.levelFbo());
    renderContext.depthFbos().values().forEach(renderContext.FBO_POOL()::free);
  }
}
