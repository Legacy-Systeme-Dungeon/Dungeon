package engine.systems;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Vector3;
import engine.Game;
import engine.System;
import engine.game.ECSManagement;
import engine.input.CursorUtils;
import engine.rendering.AtmosphereRenderer;
import engine.utils.Point;
import engine.utils.Rectangle;
import engine.utils.components.draw.FrameBufferPool;
import engine.utils.components.draw.shader.AbstractShader;
import engine.utils.components.draw.shader.ShaderList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.*;

public class LevelRenderPassTest {
  private DrawSystem drawSystem;
  private MockedStatic<DrawSystem> drawSystemMock;
  private MockedStatic<Game> gameMock;
  private AtmosphereRenderer originalAtmosphere;
  private AtmosphereRenderer atmosphereMock;
  private FrameBuffer sceneFboAMock;
  private FrameBuffer sceneFboBMock;
  private FrameBuffer levelFboAMock;
  private FrameBuffer levelFboBMock;
  private FrameBuffer basesFboAMock;
  private FrameBuffer basesFboBMock;
  private FrameBufferPool originalPool;
  private FrameBufferPool mockedPool;
  private Texture textureMock;
  private GL20 originalGl20;
  private GL20 gl20Mock;
  private SpriteBatch spriteBatchMock;
  private SpriteBatch originalFboSpriteBatch;
  private SpriteBatch fboSpriteBatchMock;
  private MockedStatic<ECSManagement> ecsManagementMock;
  private engine.System systemMock;
  private Map mapMock;
  private Collection<System> collectionMock;
  private ShaderList originalLevelShaders;
  private ShaderList levelShadersMock;
  private AbstractShader shaderMock1;
  private AbstractShader shaderMock2;
  private MockedStatic<CameraSystem> cameraSystemMock;
  private OrthographicCamera cameraMock;

  @BeforeEach
  void setup() throws Exception {
    ecsManagementMock = Mockito.mockStatic(ECSManagement.class);

    drawSystem = spy(DrawSystem.getInstance());
    drawSystemMock = Mockito.mockStatic(DrawSystem.class);

    gameMock = Mockito.mockStatic(Game.class);

    atmosphereMock = mock(AtmosphereRenderer.class);

    Field atmosphereField = DrawSystem.class.getDeclaredField("atmosphere");
    atmosphereField.setAccessible(true);

    originalAtmosphere = (AtmosphereRenderer) atmosphereField.get(drawSystem);

    atmosphereField.set(drawSystem, atmosphereMock);

    //FrameBufferPools
    Field poolField = DrawSystem.class.getDeclaredField("FBO_POOL");
    poolField.setAccessible(true);

    originalPool = (FrameBufferPool) poolField.get(drawSystem);

    mockedPool = mock(FrameBufferPool.class);
    poolField.set(drawSystem, mockedPool);

    assertSame(mockedPool, poolField.get(drawSystem));

    //FrameBuffers
    sceneFboAMock = mock(FrameBuffer.class);
    sceneFboBMock = mock(FrameBuffer.class);
    levelFboAMock = mock(FrameBuffer.class);
    levelFboBMock = mock(FrameBuffer.class);
    basesFboAMock = mock(FrameBuffer.class);
    basesFboBMock = mock(FrameBuffer.class);

    //Textures
    textureMock = mock(Texture.class);

    //GL20s
    originalGl20 = Gdx.gl;
    gl20Mock = mock(GL20.class);
    Gdx.gl = gl20Mock;

    //SpriteBatches
    spriteBatchMock = mock(SpriteBatch.class);
    fboSpriteBatchMock = mock(SpriteBatch.class);

    Field fboSpriteBatchField = DrawSystem.class.getDeclaredField("FBO_BATCH");
    fboSpriteBatchField.setAccessible(true);

    originalFboSpriteBatch = (SpriteBatch) fboSpriteBatchField.get(drawSystem);

    fboSpriteBatchField.set(drawSystem, fboSpriteBatchMock);

    //Systems
    systemMock = mock(engine.System.class);
    mapMock = mock(Map.class);

    //Collections
    collectionMock = mock(Collection.class);

    //Shaders
    Field levelShadersField = DrawSystem.class.getDeclaredField("levelShaders");
    levelShadersField.setAccessible(true);

    originalLevelShaders = (ShaderList) levelShadersField.get(drawSystem);

    levelShadersMock = mock(ShaderList.class);

    levelShadersField.set(drawSystem, levelShadersMock);

    shaderMock1 = mock(AbstractShader.class);
    shaderMock2 = mock(AbstractShader.class);

    //Cameras
    cameraSystemMock = Mockito.mockStatic(CameraSystem.class);
    cameraMock = mock(OrthographicCamera.class);

    gameMock.when(Game::windowWidth).thenReturn(1000);
    gameMock.when(Game::windowHeight).thenReturn(1000);

    doNothing().when(atmosphereMock).beginFrame(anyInt(), anyInt(), anyFloat(), anyFloat());

    when(mockedPool.obtain(anyInt(), anyInt())).thenReturn(sceneFboAMock, sceneFboBMock, levelFboAMock, levelFboBMock, basesFboAMock, basesFboBMock);

    when(sceneFboAMock.getColorBufferTexture()).thenReturn(textureMock);
    when(sceneFboBMock.getColorBufferTexture()).thenReturn(textureMock);
    when(levelFboAMock.getColorBufferTexture()).thenReturn(textureMock);
    when(levelFboBMock.getColorBufferTexture()).thenReturn(textureMock);
    when(basesFboAMock.getColorBufferTexture()).thenReturn(textureMock);
    when(basesFboBMock.getColorBufferTexture()).thenReturn(textureMock);

    doNothing().when(textureMock).setFilter(any(), any());

    doNothing().when(gl20Mock).glClearColor(0f, 0f, 0f, 0f);

    cameraSystemMock.when(CameraSystem::camera).thenReturn(cameraMock);

    drawSystemMock.when(DrawSystem::batch).thenReturn(spriteBatchMock);
    doNothing().when(spriteBatchMock).begin();
    doNothing().when(spriteBatchMock).setProjectionMatrix(any());
    doNothing().when(spriteBatchMock).end();

    ecsManagementMock.when(ECSManagement::systems).thenReturn(mapMock);

    when(mapMock.values()).thenReturn(collectionMock);
    ecsManagementMock.when(() -> ECSManagement.add(any(engine.System.class)))
      .thenReturn(Optional.empty());
  }

  @AfterEach
  void teardown() throws Exception{
    ecsManagementMock.close();
    drawSystemMock.close();
    gameMock.close();
    cameraSystemMock.close();

    Gdx.gl = originalGl20;

    //Reflections Reset
    Field atmosphereField = DrawSystem.class.getDeclaredField("atmosphere");
    atmosphereField.setAccessible(true);
    atmosphereField.set(drawSystem, originalAtmosphere);

    Field poolField = DrawSystem.class.getDeclaredField("FBO_POOL");
    poolField.setAccessible(true);
    poolField.set(drawSystem, originalPool);

    Field levelShadersField = DrawSystem.class.getDeclaredField("levelShaders");
    levelShadersField.setAccessible(true);
    levelShadersField.set(drawSystem, originalLevelShaders);

    Field fboSpriteBatchField = DrawSystem.class.getDeclaredField("FBO_BATCH");
    fboSpriteBatchField.setAccessible(true);
    fboSpriteBatchField.set(drawSystem, originalFboSpriteBatch);
  }

  @Test
  void shouldCallLevelFboGetColorBufferTextureTwice() throws Exception {
    drawSystem.execute();
    drawSystem.render(0.016f);

    verify(levelFboAMock, times(2)).getColorBufferTexture();
  }

  @Test
  void shouldFreeUsedLevelFrameBuffer() throws Exception {
    drawSystem.execute();
    drawSystem.render(0.016f);

    verify(mockedPool).free(levelFboAMock);
  }

  @Test
  void shouldFreeUnusedLevelFrameBuffer() throws Exception {
    drawSystem.execute();
    drawSystem.render(0.016f);

    verify(mockedPool).free(levelFboBMock);
  }

  @Test
  void shouldUseFboBWhenShadersAreEnabledAndOneShaderPassIsExecuted() {
    when(levelShadersMock.hasEnabledShaders()).thenReturn(true);
    when(levelShadersMock.getEnabledSorted()).thenReturn(List.of(shaderMock1));

    cameraSystemMock.when(CameraSystem::getCameraWorldBounds).thenReturn(new Rectangle(100, 100, 10, 10));
    when(shaderMock1.worldBounds()).thenReturn(new Rectangle(100,100,10,10));
    doNothing().when(shaderMock1).unbind(any());

    doNothing().when(fboSpriteBatchMock).begin();
    doNothing().when(fboSpriteBatchMock).setProjectionMatrix(any());
    doNothing().when(fboSpriteBatchMock).end();

    ShaderProgram shaderProgramMock = mock(ShaderProgram.class);
    MockedStatic<CursorUtils> cursorUtilsMock = Mockito.mockStatic(CursorUtils.class);
    Point point = new Point(10,10);

    when(fboSpriteBatchMock.getShader()).thenReturn(shaderProgramMock);
    cursorUtilsMock.when(CursorUtils::positionInWorld).thenReturn(new Point(10,10));
    when(cameraMock.project(any())).thenReturn(new Vector3(point.x(), point.y(), 0));

    drawSystem.execute();
    drawSystem.render(0.016f);

    verify(levelFboBMock, times(2)).getColorBufferTexture();

    cursorUtilsMock.close();
  }

  @Test
  void shouldUseFboAWhenShadersAreEnabledAndTwoShaderPassesAreExecuted() {
    when(levelShadersMock.hasEnabledShaders()).thenReturn(true);
    when(levelShadersMock.getEnabledSorted()).thenReturn(List.of(shaderMock1, shaderMock2));

    cameraSystemMock.when(CameraSystem::getCameraWorldBounds).thenReturn(new Rectangle(100, 100, 10, 10));
    when(shaderMock1.worldBounds()).thenReturn(new Rectangle(100,100,10,10));
    when(shaderMock2.worldBounds()).thenReturn(new Rectangle(100,100,10,10));
    doNothing().when(shaderMock1).unbind(any());
    doNothing().when(shaderMock2).unbind(any());

    doNothing().when(fboSpriteBatchMock).begin();
    doNothing().when(fboSpriteBatchMock).setProjectionMatrix(any());
    doNothing().when(fboSpriteBatchMock).end();

    ShaderProgram shaderProgramMock = mock(ShaderProgram.class);
    MockedStatic<CursorUtils> cursorUtilsMock = Mockito.mockStatic(CursorUtils.class);
    Point point = new Point(10,10);

    when(fboSpriteBatchMock.getShader()).thenReturn(shaderProgramMock);
    cursorUtilsMock.when(CursorUtils::positionInWorld).thenReturn(new Point(10,10));
    when(cameraMock.project(any())).thenReturn(new Vector3(point.x(), point.y(), 0));

    drawSystem.execute();
    drawSystem.render(0.016f);

    verify(levelFboAMock, times(3)).getColorBufferTexture();

    cursorUtilsMock.close();
  }

  @Test
  void shouldUseFboAWhenWorldBoundsDontIntersectShaderBounds() {
    when(levelShadersMock.hasEnabledShaders()).thenReturn(true);
    when(levelShadersMock.getEnabledSorted()).thenReturn(List.of(shaderMock1, shaderMock2));

    cameraSystemMock.when(CameraSystem::getCameraWorldBounds).thenReturn(new Rectangle(100, 100, 10, 10));
    when(shaderMock1.worldBounds()).thenReturn(new Rectangle(10,10,100,100));
    when(shaderMock2.worldBounds()).thenReturn(new Rectangle(10,10,100,100));
    doNothing().when(shaderMock1).unbind(any());
    doNothing().when(shaderMock2).unbind(any());

    doNothing().when(fboSpriteBatchMock).begin();
    doNothing().when(fboSpriteBatchMock).setProjectionMatrix(any());
    doNothing().when(fboSpriteBatchMock).end();

    ShaderProgram shaderProgramMock = mock(ShaderProgram.class);
    MockedStatic<CursorUtils> cursorUtilsMock = Mockito.mockStatic(CursorUtils.class);
    Point point = new Point(10,10);

    when(fboSpriteBatchMock.getShader()).thenReturn(shaderProgramMock);
    cursorUtilsMock.when(CursorUtils::positionInWorld).thenReturn(new Point(10,10));
    when(cameraMock.project(any())).thenReturn(new Vector3(point.x(), point.y(), 0));

    drawSystem.execute();
    drawSystem.render(0.016f);

    verify(levelFboAMock, times(3)).getColorBufferTexture();

    cursorUtilsMock.close();
  }

  @Test
  void shouldUseFboAWhenShadersEnabledAndShaderListEmpty() {
    when(levelShadersMock.hasEnabledShaders()).thenReturn(true);
    when(levelShadersMock.getEnabledSorted()).thenReturn(List.of());

    drawSystem.execute();
    drawSystem.render(0.016f);

    verify(levelFboAMock, times(2)).getColorBufferTexture();
  }

  @Test
  void shouldCallDrawLevelWhenDrawToIntermediateFbo() {
    drawSystem.execute();
    drawSystem.render(0.016f);

    verify(atmosphereMock).drawFloor(spriteBatchMock);
    verify(atmosphereMock).drawGroundParticles(spriteBatchMock);
    verify(atmosphereMock).drawWalls(eq(spriteBatchMock), anyFloat());
  }
}
