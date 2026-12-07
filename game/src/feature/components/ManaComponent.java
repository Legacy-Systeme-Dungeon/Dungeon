package feature.components;

import com.badlogic.gdx.graphics.Color;

/** A component representing a mana pool for an entity. */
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

  @Override
  public Color barColor() {
    return BAR_COLOR;
  }

  @Override
  public int barPriority() {
    return 1;
  }
}
