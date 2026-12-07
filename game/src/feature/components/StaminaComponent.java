package feature.components;

import com.badlogic.gdx.graphics.Color;

/**
 * Component representing an entity's stamina pool.
 *
 * <p>The shared capacity, consumption, and restoration behavior is provided by {@link
 * ResourcePoolComponent}. Stamina is displayed with its own color and bar priority.
 */
public class StaminaComponent extends ResourcePoolComponent {

  private static final Color BAR_COLOR = new Color(0.98f, 0.62f, 0.16f, 1f);

  /**
   * Creates a stamina pool with the given capacity, initial amount, and restoration rate.
   *
   * @param maxAmount the maximum stamina capacity
   * @param currentAmount the initial stamina amount (capped at {@code maxAmount})
   * @param restorePerSecond the amount of stamina restored per second
   */
  public StaminaComponent(float maxAmount, float currentAmount, float restorePerSecond) {
    super(maxAmount, currentAmount, restorePerSecond);
  }

  /** {@inheritDoc} */
  @Override
  public Color barColor() {
    return BAR_COLOR;
  }

  /** {@inheritDoc} */
  @Override
  public int barPriority() {
    return 2;
  }
}
