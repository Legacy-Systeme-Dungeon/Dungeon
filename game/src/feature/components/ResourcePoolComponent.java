package feature.components;

/**
 * Shared implementation for components that represent a resource pool with a restoration rate.
 *
 * <p>Values are capped at the maximum only in the same operations as the original mana and stamina
 * implementations; in particular, negative values are not otherwise normalized.
 */
public abstract class ResourcePoolComponent implements BarDisplayable {

  private float maxAmount;
  private float currentAmount;
  private float restorePerSecond;

  /**
   * Creates a resource pool with the specified capacity, initial amount, and restoration rate.
   *
   * @param maxAmount maximum capacity of the pool
   * @param currentAmount initial amount, capped at {@code maxAmount}
   * @param restorePerSecond amount restored per second
   */
  protected ResourcePoolComponent(float maxAmount, float currentAmount, float restorePerSecond) {
    this.maxAmount = maxAmount;
    this.currentAmount = Math.min(currentAmount, maxAmount);
    this.restorePerSecond = restorePerSecond;
  }

  /**
   * Returns the maximum capacity of this pool.
   *
   * @return maximum resource amount
   */
  public float maxAmount() {
    return maxAmount;
  }

  /**
   * Returns the current amount in this pool.
   *
   * @return current resource amount
   */
  public float currentAmount() {
    return currentAmount;
  }

  /**
   * Sets the maximum capacity and lowers the current amount if it exceeds the new maximum.
   *
   * @param maxAmount new maximum resource amount
   */
  public void maxAmount(float maxAmount) {
    this.maxAmount = maxAmount;
    if (currentAmount > maxAmount) {
      currentAmount = maxAmount;
    }
  }

  /**
   * Sets the current amount, capped at the pool's maximum capacity.
   *
   * @param currentAmount new current resource amount
   */
  public void currentAmount(float currentAmount) {
    this.currentAmount = Math.min(currentAmount, maxAmount);
  }

  /**
   * Increases the maximum capacity by the specified amount.
   *
   * @param amount amount to add to the maximum capacity
   */
  public void increaseMaxAmount(float amount) {
    maxAmount(maxAmount + amount);
  }

  /**
   * Decreases the maximum capacity without allowing it to fall below zero.
   *
   * @param amount amount to subtract from the maximum capacity
   */
  public void decreaseMaxAmount(float amount) {
    maxAmount(Math.max(0, maxAmount - amount));
  }

  /**
   * Consumes an amount when enough resource is available.
   *
   * @param amount amount to consume
   * @return {@code true} if consumed, or {@code false} if the pool did not contain enough
   */
  public boolean consume(float amount) {
    if (amount <= currentAmount) {
      currentAmount -= amount;
      return true;
    }
    return false;
  }

  /**
   * Restores an amount of resource to the pool.
   *
   * <p>The current amount will not exceed this pool's maximum capacity.
   *
   * @param amount amount of resource to restore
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
