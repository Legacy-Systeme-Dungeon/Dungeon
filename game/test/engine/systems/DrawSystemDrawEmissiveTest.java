package engine.systems;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.math.Affine2;

import engine.rendering.EmissiveSprites;
import engine.utils.components.draw.DepthLayer;

class DrawSystemDrawEmissiveTest extends DrawSystemRenderingTestSupport {

  @Test
  void drawEmissive_drawsMasksWhiteAndOtherSpritesBlackUsingTintAlpha() throws Exception {
    DrawSystem.DSData opaqueWithoutMask = data(DepthLayer.Normal.depth(), -1);
    DrawSystem.DSData opaqueWithMask = data(DepthLayer.Normal.depth(), -1);
    DrawSystem.DSData translucentWithMask = data(DepthLayer.Normal.depth(), 0xFFFFFF80);
    DrawSystem.DSData translucentWithoutMask = data(DepthLayer.Normal.depth(), 0xFFFFFF80);

    Texture mask = mock(Texture.class);
    float halfAlpha = 128f / 255f;

    try (MockedStatic<EmissiveSprites> emissiveSprites = mockStatic(EmissiveSprites.class)) {
      emissiveSprites
          .when(() -> EmissiveSprites.mask(opaqueWithoutMask.dc()))
          .thenReturn(Optional.empty());
      emissiveSprites
          .when(() -> EmissiveSprites.mask(opaqueWithMask.dc()))
          .thenReturn(Optional.of(mask));
      emissiveSprites
          .when(() -> EmissiveSprites.mask(translucentWithMask.dc()))
          .thenReturn(Optional.of(mask));
      emissiveSprites
          .when(() -> EmissiveSprites.mask(translucentWithoutMask.dc()))
          .thenReturn(Optional.empty());

      invokePrivate(
          DrawSystem.class,
          drawSystem,
          "drawEmissive",
          new Class<?>[] {List.class},
          List.of(opaqueWithoutMask, opaqueWithMask, translucentWithMask, translucentWithoutMask));
    }

    verify(batch).setColor(0f, 0f, 0f, 1f);
    verify(batch).setColor(1f, 1f, 1f, 1f);
    verify(batch).setColor(halfAlpha, halfAlpha, halfAlpha, halfAlpha);
    verify(batch).setColor(0f, 0f, 0f, halfAlpha);
    verify(batch, times(4))
        .draw(any(Sprite.class), anyFloat(), anyFloat(), any(Affine2.class));
  }
}
