
package engine.systems;

import engine.components.DrawComponent;
import engine.utils.components.draw.DepthLayer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DrawSystemIsUprightTest {

  @Test
  void shouldReturnFalseBelowNormalDepth() {
    DrawComponent dc = mock(DrawComponent.class);
    when(dc.depth()).thenReturn(
      DepthLayer.Normal.depth() - 1
    );

    assertFalse(DrawSystem.isUpright(dc));
  }

  @Test
  void shouldReturnTrueAtNormalDepth() {
    DrawComponent dc = mock(DrawComponent.class);
    when(dc.depth()).thenReturn(
      DepthLayer.Normal.depth()
    );

    assertTrue(DrawSystem.isUpright(dc));
  }

  @Test
  void shouldReturnTrueBelowAbovePlayerDepth() {
    DrawComponent dc = mock(DrawComponent.class);
    when(dc.depth()).thenReturn(
      DepthLayer.AbovePlayer.depth() - 1
    );

    assertTrue(DrawSystem.isUpright(dc));
  }

  @Test
  void shouldReturnFalseAtAbovePlayerDepth() {
    DrawComponent dc = mock(DrawComponent.class);
    when(dc.depth()).thenReturn(
      DepthLayer.AbovePlayer.depth()
    );

    assertFalse(DrawSystem.isUpright(dc));
  }
}
