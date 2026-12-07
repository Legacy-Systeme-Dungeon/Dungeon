package feature.components;

import com.badlogic.gdx.graphics.Color;

/**
 * Component representing an entity's mana pool.
 *
 * <p>The shared capacity, consumption, and restoration behavior is provided by {@link
 * ResourcePoolComponent}. Mana is displayed with its own color and bar priority.
 */
public class ManaComponent extends ResourcePoolComponent {

  private static final Color BAR_COLOR = new Color(0.24f, 0.5f, 1f, 1f);

  /**
   * Creates a mana pool with the given capacity, initial amount, and restoration rate.
   *
   * @param maxAmount the maximum mana capacity
   * @param currentAmount the initial mana amount (capped at {@code maxAmount})
   * @param restorePerSecond the amount of mana restored per second
   */
  public ManaComponent(float maxAmount, float currentAmount, float restorePerSecond) {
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
    return 1;
  }
}
