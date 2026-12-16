package engine.systems;

import engine.Entity;
import engine.components.DrawComponent;
import engine.components.PositionComponent;
import engine.level.elements.ILevel;
import engine.rendering.AtmosphereRenderer;
import engine.utils.components.draw.shader.ShaderList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import java.lang.reflect.Field;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class ShouldDrawTest {
  private DrawSystem drawSystem;

  private Entity entity;
  private DrawComponent dc;
  private PositionComponent pc;
  private ShaderList sl;
  private AtmosphereRenderer ar;
  private ILevel level;

  @BeforeEach
  void setup() throws Exception {
    drawSystem = spy(DrawSystem.getInstance());

    entity = mock(Entity.class);
    dc = mock(DrawComponent.class);
    pc = mock(PositionComponent.class);
    sl = mock(ShaderList.class);

    level = mock(ILevel.class);

    //Reflections
    Field field = DrawSystem.class.getDeclaredField("atmosphere");
    field.setAccessible(true);
    ar = mock(AtmosphereRenderer.class);
    field.set(drawSystem, ar);


    when(entity.fetch(DrawComponent.class))
      .thenReturn(Optional.of(dc));

    when(entity.fetch(PositionComponent.class))
      .thenReturn(Optional.of(pc));

    when(dc.shaders()).thenReturn(sl);


    doNothing().when(drawSystem)
      .processShaderPassesSingleEntity(any());

  }

  @AfterEach
  void cleanup() {
    drawSystem.onEntityChanged(entity, false);
  }
}
