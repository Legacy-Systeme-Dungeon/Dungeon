package engine.systems;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.math.Affine2;

import engine.utils.components.draw.DepthLayer;

class DrawSystemDrawBasesTest extends DrawSystemRenderingTestSupport {

  @Test
  void drawBases_skipsLevelAndTransparentEntitiesAndMarksUprightCorrectly() throws Exception {
    DrawSystem.DSData onLevel = data(DepthLayer.Level.depth(), -1);
    DrawSystem.DSData fullyTransparent = data(DepthLayer.Normal.depth(), 0xFFFFFF00);
    DrawSystem.DSData upright = data(DepthLayer.Normal.depth(), -1);
    DrawSystem.DSData abovePlayer = data(DepthLayer.AbovePlayer.depth(), -1);

    invokePrivate(
        DrawSystem.class,
        drawSystem,
        "drawBases",
        new Class<?>[] {List.class},
        List.of(onLevel, fullyTransparent, upright, abovePlayer));

    verify(atmosphere).beginBases(batch);
    verify(atmosphere).baseColor(batch, upright.dc(), upright.pc(), true);
    verify(atmosphere).baseColor(batch, abovePlayer.dc(), abovePlayer.pc(), false);
    verify(atmosphere, never())
        .baseColor(eq(batch), eq(onLevel.dc()), eq(onLevel.pc()), anyBoolean());
    verify(atmosphere, never())
        .baseColor(eq(batch), eq(fullyTransparent.dc()), eq(fullyTransparent.pc()), anyBoolean());
    verify(atmosphere).endBases(batch);
    verify(batch, times(2)).draw(any(Sprite.class), anyFloat(), anyFloat(), any(Affine2.class));
  }
}
