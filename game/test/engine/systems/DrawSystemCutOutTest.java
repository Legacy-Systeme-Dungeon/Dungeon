
package engine.systems;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import java.lang.reflect.Field;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import static org.mockito.Mockito.*;



class DrawSystemCutOutTest {

  private GL20 gl;
  private SpriteBatch batch;
  private FrameBuffer target;
  private FrameBuffer sprite;
  private Texture texture;

  private SpriteBatch originalBatch;
  private GL20 originalGl;
  private GL20 originalGl20;

  @BeforeEach
  void setUp() throws ReflectiveOperationException {

    gl = mock(GL20.class);
    batch = mock(SpriteBatch.class);
    target = mock(FrameBuffer.class);
    sprite = mock(FrameBuffer.class);
    texture = mock(Texture.class);

    originalGl = Gdx.gl;
    originalGl20 = Gdx.gl20;

    originalBatch = replaceFboBatch(batch);

    Gdx.gl = gl;
    Gdx.gl20 = gl;

    when(target.getWidth()).thenReturn(100);
    when(target.getHeight()).thenReturn(100);

    when(sprite.getColorBufferTexture()).thenReturn(texture);

    when(texture.getWidth()).thenReturn(100);
    when(texture.getHeight()).thenReturn(100);
  }

  @AfterEach
  void tearDown() throws ReflectiveOperationException {
    try {
      replaceFboBatch(originalBatch);
    } finally {
      Gdx.gl = originalGl;
      Gdx.gl20 = originalGl20;
    }
  }

  private SpriteBatch replaceFboBatch(SpriteBatch replacement)
    throws ReflectiveOperationException {

    Field field = DrawSystem.class.getDeclaredField("FBO_BATCH");
    field.setAccessible(true);

    SpriteBatch original = (SpriteBatch) field.get(null);
    field.set(null, replacement);

    return original;
  }

  @Test
  void shouldResetBlendEquationAfterCutOut() {
    // Arrange
    DrawSystem drawSystem = DrawSystem.getInstance();

    // Act
    drawSystem.cutOut(target, sprite);

    // Assert
    InOrder inOrder = inOrder(target, gl);

    inOrder.verify(target).begin();
    inOrder.verify(gl)
      .glBlendEquation(GL20.GL_FUNC_REVERSE_SUBTRACT);
    inOrder.verify(gl)
      .glBlendEquation(GL20.GL_FUNC_ADD);
    inOrder.verify(target).end();
  }


  @Test
  void shouldDrawUsingTargetFrameBufferDimensions() {
    // Arrange
    DrawSystem drawSystem = DrawSystem.getInstance();

    when(target.getWidth()).thenReturn(200);
    when(target.getHeight()).thenReturn(150);

    // Act
    drawSystem.cutOut(target, sprite);

    // Assert
    verify(batch).draw(
      any(TextureRegion.class),
      eq(0f),
      eq(0f),
      eq(200f),
      eq(150f)
    );
  }

}
