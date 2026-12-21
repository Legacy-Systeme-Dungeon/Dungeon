package engine.rendering.renderingPipeline;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import engine.Game;
import engine.components.PositionComponent;
import engine.input.CursorUtils;
import engine.rendering.renderingPipeline.entities.DSData;
import engine.systems.CameraSystem;
import engine.utils.Point;
import engine.utils.Rectangle;
import engine.utils.Vector2;
import engine.utils.components.draw.BlendUtils;
import engine.utils.components.draw.shader.AbstractShader;
import engine.utils.components.draw.shader.ShaderList;

public abstract class RenderPass {

  public abstract void render(RenderContext renderContext);

  /**
   * Needs to be Overwritten by a pass when it writes an FBO to the RenderContext for other passes to use.
   * This FBO needs to be freed so it's available in the FBO Pool again.
   *
   * @param renderContext RenderContext to take the FBO from
   */
  public void free(RenderContext renderContext) {
    // do nothing on default
  }

  protected FrameBuffer processShaders(
      RenderContext renderContext, TextureRegion region, ShaderList shaders, PositionComponent pc) {
    // --- 1. Calculate FBO Size and Obtain Buffers ---
    float padding = shaders.getTotalPadding();

    // Required size is sprite size + 2*padding. All in PIXELS.
    float unscaledWidth = region.getRegionWidth();
    float unscaledHeight = region.getRegionHeight();

    // Calculate the base pixel size (before upscaling)
    int baseFboWidth = (int) (unscaledWidth + 2 * padding);
    int baseFboHeight = (int) (unscaledHeight + 2 * padding);

    // Apply Upscale Factor to the FBO dimensions
    int shaderUpscaling = shaders.getMaxUpscaling();
    int fboWidth = baseFboWidth * shaderUpscaling;
    int fboHeight = baseFboHeight * shaderUpscaling;

    // Obtain two FBOs for ping-ponging
    FrameBuffer fboA = renderContext.FBO_POOL().obtain(fboWidth, fboHeight);
    FrameBuffer fboB = renderContext.FBO_POOL().obtain(fboWidth, fboHeight);

    // Set NEAREST filtering on the FBO textures to preserve pixel crispness.
    setTextureFiltering(fboA.getColorBufferTexture());
    setTextureFiltering(fboB.getColorBufferTexture());

    // Calculate the projection matrix using the Upscaled FBO dimensions.
    renderContext.fboProjectionMatrix().setToOrtho2D(0, 0, fboWidth, fboHeight);

    // Initial state
    FrameBuffer currentTarget = fboA;
    Texture currentSourceTexture;
    boolean useFboAAsSource;

    // --- 2. Initial Draw: Sprite -> FBO A ---
    currentTarget.begin();
    Gdx.gl.glClearColor(0f, 0f, 0f, 0f);
    Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

    renderContext.fboBatch().setProjectionMatrix(renderContext.fboProjectionMatrix());
    renderContext.fboBatch().begin();
    BlendUtils.setBlending(renderContext.fboBatch());
    renderContext.fboBatch()
      .draw(
        region,
        padding * shaderUpscaling,
        padding * shaderUpscaling,
        unscaledWidth * shaderUpscaling,
        unscaledHeight * shaderUpscaling);
    renderContext.fboBatch().end();

    currentTarget.end();
    useFboAAsSource = true;
    currentSourceTexture = currentTarget.getColorBufferTexture();

    // --- 3. Ping-Pong Loop for Shader Passes ---
    for (AbstractShader pass : shaders.getEnabledSorted()) {
      Rectangle worldBounds = new Rectangle(1, 1, 0, 0);
      if (pc != null) {
        worldBounds =
          getFboWorldBounds(pc.position(), pc.scale(), Vector2.of(unscaledWidth, unscaledHeight));
      }
      Rectangle shaderBounds = pass.worldBounds();
      if (shaderBounds != null && !worldBounds.intersects(shaderBounds)) {
        continue;
      }
      renderContext.shadersActiveLastFrame().increment();

      currentTarget = useFboAAsSource ? fboB : fboA;

      currentTarget.begin();
      Gdx.gl.glClearColor(0f, 0f, 0f, 0f);
      Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

      renderContext.fboRegion().setRegion(currentSourceTexture);
      renderContext.fboRegion().flip(false, true);

      renderContext.fboBatch().setProjectionMatrix(renderContext.fboProjectionMatrix());
      renderContext.fboBatch().begin();
      BlendUtils.setBlending(renderContext.fboBatch());
      pass.bind(renderContext.fboBatch(), shaderUpscaling);

      float rotation = 0;
      if (pc != null) {
        rotation = pc.rotation() * MathUtils.degreesToRadians;
      }
      setCommonUniforms(
        renderContext.secondsElapsed(),
        renderContext.fboBatch().getShader(),
        renderContext.fboRegion().getRegionWidth(),
        renderContext.fboRegion().getRegionHeight(),
        worldBounds,
        rotation);

      renderContext.fboBatch().draw(renderContext.fboRegion(), 0, 0, fboWidth, fboHeight);
      pass.unbind(renderContext.fboBatch());
      renderContext.fboBatch().end();

      currentTarget.end();

      currentSourceTexture = currentTarget.getColorBufferTexture();
      useFboAAsSource = !useFboAAsSource;
    }

    // --- 4. Final Result and Free the other FBO ---
    FrameBuffer unusedFbo = currentTarget == fboA ? fboB : fboA;
    renderContext.FBO_POOL().free(unusedFbo);

    return currentTarget;
  }

  private Rectangle getFboWorldBounds(Point pos, Vector2 scale, Vector2 size) {
    float posX = pos.x();
    float posY = pos.y();
    float worldWidth = scale.x() * size.x();
    float worldHeight = scale.y() * size.y();
    return new Rectangle(worldWidth, worldHeight, posX, posY);
  }

  /**
   * Sets any common uniforms needed by all shaders (for entity FBOs).
   *
   * @param shader The shader program to set uniforms for
   * @param textureWidth The width of the texture being processed
   * @param textureHeight The height of the texture being processed
   * @param worldBounds The world bounds of the entity
   * @param rotation The rotation of the entity in radians
   */
  private void setCommonUniforms(
    float secondsElapsed,
    ShaderProgram shader,
    int textureWidth,
    int textureHeight,
    Rectangle worldBounds,
    float rotation) {
    shader.setUniformf("u_time", secondsElapsed);
    shader.setUniformf("u_resolution", textureWidth, textureHeight);
    shader.setUniformf("u_texelSize", 1.0f / textureWidth, 1.0f / textureHeight);
    shader.setUniformf("u_aspect", 1.0f, (float) textureWidth / (float) textureHeight);
    // Mouse position in screen space
    Point mousePos = CursorUtils.positionInWorld();
    Vector3 unprojected = CameraSystem.camera().project(new Vector3(mousePos.x(), mousePos.y(), 0));
    shader.setUniformf(
      "u_mouse", unprojected.x / Game.windowWidth(), unprojected.y / Game.windowHeight());

    shader.setUniformf(
      "u_entityBounds",
      worldBounds.x(),
      worldBounds.y(),
      worldBounds.width(),
      worldBounds.height());
    shader.setUniformf("u_rotation", rotation);
  }

  protected FrameBuffer drawToIntermediateFbo(
    RenderContext renderContext, Runnable renderAction, ShaderList shaders, int width, int height) {

    // Obtain two FBOs for ping-ponging
    FrameBuffer fboA = renderContext.FBO_POOL().obtain(width, height);
    FrameBuffer fboB = renderContext.FBO_POOL().obtain(width, height);
    setTextureFiltering(fboA.getColorBufferTexture());
    setTextureFiltering(fboB.getColorBufferTexture());

    // 1. Draw content into the first FBO (fboA)
    fboA.begin();
    Gdx.gl.glClearColor(0f, 0f, 0f, 0f);
    Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

    renderContext.batch().setProjectionMatrix(CameraSystem.camera().combined);
    renderContext.batch().begin();
    BlendUtils.setBlending(renderContext.batch());
    renderAction.run();
    renderContext.batch().end();

    fboA.end();

    // 2. Ping-Pong through shaders
    FrameBuffer finalFbo = applyShadersAndCompose(renderContext, fboA, fboB, shaders, width, height);

    // Free the unused FBO
    FrameBuffer unusedFbo = finalFbo == fboA ? fboB : fboA;
    renderContext.FBO_POOL().free(unusedFbo);

    return finalFbo;
  }

  // TODO: can be static utility
  protected void setTextureFiltering(Texture t) {
    t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
  }

  protected void drawFboToBatch(RenderContext renderContext, FrameBuffer fbo, int width, int height) {
    BlendUtils.setBlending(renderContext.batch());
    renderContext.fboRegion().setRegion(fbo.getColorBufferTexture());
    renderContext.fboRegion().flip(false, true); // Flip back to draw correctly
    renderContext.batch().draw(renderContext.fboRegion(), 0, 0, width, height);
  }

  protected FrameBuffer applyShadersAndCompose(
    RenderContext renderContext, FrameBuffer fboA, FrameBuffer fboB, ShaderList shaders, int width, int height) {
    if (shaders == null || !shaders.hasEnabledShaders()) {
      return fboA;
    }

    FrameBuffer sourceFbo = fboA;
    FrameBuffer targetFbo;
    TextureRegion currentSourceRegion = renderContext.fboRegion();
    renderContext.fboBatch().setProjectionMatrix(renderContext.fboProjectionMatrix().setToOrtho2D(0, 0, width, height));

    for (AbstractShader pass : shaders.getEnabledSorted()) {
      Rectangle worldBounds = getFboWorldBounds(null);
      Rectangle shaderBounds = pass.worldBounds();
      if (shaderBounds != null && !worldBounds.intersects(shaderBounds)) {
        continue;
      }
      renderContext.shadersActiveLastFrame().increment();

      targetFbo = (sourceFbo == fboA) ? fboB : fboA;

      targetFbo.begin();
      Gdx.gl.glClearColor(0f, 0f, 0f, 0f);
      Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

      currentSourceRegion.setRegion(sourceFbo.getColorBufferTexture());
      currentSourceRegion.flip(false, true);

      renderContext.fboBatch().begin();
      BlendUtils.setBlending(renderContext.fboBatch());
      pass.bind(renderContext.fboBatch(), 1);
      setCommonUniforms(renderContext.secondsElapsed(), renderContext.fboBatch().getShader(), width, height, worldBounds, 0);
      renderContext.fboBatch().setColor(Color.WHITE);
      renderContext.fboBatch().draw(currentSourceRegion, 0, 0, width, height);
      pass.unbind(renderContext.fboBatch());
      renderContext.fboBatch().end();
      targetFbo.end();

      sourceFbo = targetFbo;
    }

    return sourceFbo;
  }

  private Rectangle getFboWorldBounds(DSData dsd) {
    if (dsd == null) {
      return CameraSystem.getCameraWorldBounds();
    }
    return getFboWorldBounds(
      dsd.pc().position(), dsd.pc().scale(), Vector2.of(dsd.dc().getWidth(), dsd.dc().getHeight()));
  }

}
