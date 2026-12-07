package feature.components;

/**
 * Shared implementation for components that represent a regenerating resource pool.
 *
 * <p>Values are capped at the maximum only in the same operations as the original mana and stamina
 * implementations; in particular, negative values are not otherwise normalized.
 */
public abstract class ResourcePoolComponent implements BarDisplayable {

  private float maxAmount;
  private float currentAmount;
  private float restorePerSecond;

  protected ResourcePoolComponent(float maxAmount, float currentAmount, float restorePerSecond) {
    this.maxAmount = maxAmount;
    this.currentAmount = Math.min(currentAmount, maxAmount);
    this.restorePerSecond = restorePerSecond;
  }

  public float maxAmount() {
    return maxAmount;
  }

  public float currentAmount() {
    return currentAmount;
  }

  public void maxAmount(float maxAmount) {
    this.maxAmount = maxAmount;
    if (currentAmount > maxAmount) {
      currentAmount = maxAmount;
    }
  }

  public void currentAmount(float currentAmount) {
    this.currentAmount = Math.min(currentAmount, maxAmount);
  }

  public void increaseMaxAmount(float amount) {
    maxAmount(maxAmount + amount);
  }

  public void decreaseMaxAmount(float amount) {
    maxAmount(Math.max(0, maxAmount - amount));
  }

  public boolean consume(float amount) {
    if (amount <= currentAmount) {
      currentAmount -= amount;
      return true;
    }
    return false;
  }

  /**
   * Restores a given amount of resource to the pool.
   *
   * <p>The current resource will not exceed the maximum mana capacity.
   *
   * @param amount the amount of mana to restore
   */
  public void restore(float amount) {
    currentAmount = Math.min(currentAmount + amount, maxAmount);
  }

  /**
   * Returns the resource restored per second.
   *
   * @return the restoration rate per second
   */
  public float restorePerSecond() {
    return restorePerSecond;
  }

  /**
   * Sets the resource restored per second.
   *
   * @param restorePerSecond the new restoration rate
   */
  public void restorePerSecond(float restorePerSecond) {
    this.restorePerSecond = restorePerSecond;
  }

  @Override
  public float current() {
    return currentAmount();
  }

  @Override
  public float max() {
    return maxAmount();
  }
}
