package engine.systems;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import engine.Game;
import engine.System;
import engine.game.ECSManagement;
import engine.rendering.AtmosphereRenderer;
import engine.utils.components.draw.FrameBufferPool;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.*;

public class LevelRenderPassTest {
  private DrawSystem drawSystem;
  private MockedStatic<DrawSystem> drawSystemMock;
  private MockedStatic<Game> gameMock;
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
  private GL20 gl20Mock;
  private SpriteBatch spriteBatchMock;
  private MockedStatic<ECSManagement> ecsManagementMock;
  private engine.System systemMock;
  private Map mapMock;
  private Collection<System> collectionMock;
  @BeforeEach
  void setup() throws Exception {
    ecsManagementMock = Mockito.mockStatic(ECSManagement.class);

    drawSystem = spy(DrawSystem.getInstance());
    drawSystemMock = Mockito.mockStatic(DrawSystem.class);

    gameMock = Mockito.mockStatic(Game.class);

    atmosphereMock = mock(AtmosphereRenderer.class);

    Field atmosphereField = DrawSystem.class.getDeclaredField("atmosphere");
    atmosphereField.setAccessible(true);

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
    gl20Mock = mock(GL20.class);
    Gdx.gl = gl20Mock;

    //SpriteBatches
    spriteBatchMock = mock(SpriteBatch.class);

    //Systems
    systemMock = mock(engine.System.class);
    mapMock = mock(Map.class);

    //Collections
    collectionMock = mock(Collection.class);

    gameMock.when(Game::windowWidth).thenReturn(1000);
    gameMock.when(Game::windowHeight).thenReturn(1000);

    doNothing().when(atmosphereMock).beginFrame(anyInt(), anyInt(), anyFloat(), anyFloat());

    when(sceneFboAMock.getColorBufferTexture()).thenReturn(textureMock);
    when(sceneFboBMock.getColorBufferTexture()).thenReturn(textureMock);
    when(levelFboAMock.getColorBufferTexture()).thenReturn(textureMock);
    when(levelFboBMock.getColorBufferTexture()).thenReturn(textureMock);
    when(basesFboAMock.getColorBufferTexture()).thenReturn(textureMock);
    when(basesFboBMock.getColorBufferTexture()).thenReturn(textureMock);

    doNothing().when(textureMock).setFilter(any(), any());

    doNothing().when(gl20Mock).glClearColor(0f, 0f, 0f, 0f);

    drawSystemMock.when(DrawSystem::batch).thenReturn(spriteBatchMock);
    doNothing().when(spriteBatchMock).begin();
    doNothing().when(spriteBatchMock).setProjectionMatrix(any());
    doNothing().when(spriteBatchMock).end();

    ecsManagementMock.when(ECSManagement::systems).thenReturn(mapMock);

    when(mapMock.values()).thenReturn(collectionMock);
    ecsManagementMock.when(() -> ECSManagement.add(any(engine.System.class)))
      .thenReturn(Optional.empty());
  }

  @Test
  void shouldCallLevelFboGetColorBufferTextureTwice() throws Exception {
    when(mockedPool.obtain(anyInt(), anyInt())).thenReturn(sceneFboAMock, sceneFboBMock, levelFboAMock, levelFboBMock, basesFboAMock, basesFboBMock);

    FrameBuffer expectedLevelFbo = mock(FrameBuffer.class);
    Texture expectedTexture = mock(Texture.class);

    when(expectedLevelFbo.getColorBufferTexture())
      .thenReturn(expectedTexture);

    drawSystem.execute();
    drawSystem.render(0.016f);

    verify(levelFboAMock, times(2)).getColorBufferTexture();
  }

  @Test
  void shouldFreeUsedLevelFrameBuffer() throws Exception {
    when(mockedPool.obtain(anyInt(), anyInt())).thenReturn(sceneFboAMock, sceneFboBMock, levelFboAMock, levelFboBMock, basesFboAMock, basesFboBMock);

    FrameBuffer expectedLevelFbo = mock(FrameBuffer.class);
    Texture expectedTexture = mock(Texture.class);

    when(expectedLevelFbo.getColorBufferTexture())
      .thenReturn(expectedTexture);

    drawSystem.execute();
    drawSystem.render(0.016f);

    verify(mockedPool).free(levelFboAMock);
  }

  @Test
  void shouldFreeUnusedLevelFrameBuffer() throws Exception {
    when(mockedPool.obtain(anyInt(), anyInt())).thenReturn(sceneFboAMock, sceneFboBMock, levelFboAMock, levelFboBMock, basesFboAMock, basesFboBMock);

    FrameBuffer expectedLevelFbo = mock(FrameBuffer.class);
    Texture expectedTexture = mock(Texture.class);

    when(expectedLevelFbo.getColorBufferTexture())
      .thenReturn(expectedTexture);

    drawSystem.execute();
    drawSystem.render(0.016f);

    verify(mockedPool).free(levelFboBMock);
  }
}
