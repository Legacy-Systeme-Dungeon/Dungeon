package feature.components;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Tests the shared behavior of mana and stamina resource pools. */
class ResourcePoolComponentTest {

  @Test
  void subclassesRetainTheirBarsAndSharePoolBehavior() {
    ManaComponent mana = new ManaComponent(10, 4, 2);
    StaminaComponent stamina = new StaminaComponent(20, 6, 3);

    assertEquals(10, mana.maxAmount());
    assertEquals(4, mana.currentAmount());
    assertEquals(2, mana.restorePerSecond());
    assertEquals(20, stamina.maxAmount());
    assertEquals(6, stamina.currentAmount());
    assertEquals(3, stamina.restorePerSecond());
    assertEquals(1, mana.barPriority());
    assertEquals(2, stamina.barPriority());
    assertSame(mana.barColor(), mana.barColor());
    assertSame(stamina.barColor(), stamina.barColor());
    assertEquals(mana.currentAmount(), mana.current());
    assertEquals(stamina.maxAmount(), stamina.max());
  }

  @Test
  void preservesCapsConsumptionAndMaximumChanges() {
    ResourcePoolComponent pool = new ManaComponent(10, 12, 0);
    assertEquals(10, pool.currentAmount());

    pool.currentAmount(8);
    assertTrue(pool.consume(3));
    assertEquals(5, pool.currentAmount());
    assertFalse(pool.consume(6));
    pool.restore(20);
    assertEquals(10, pool.currentAmount());
    pool.maxAmount(7);
    assertEquals(7, pool.currentAmount());
    pool.increaseMaxAmount(5);
    assertEquals(12, pool.maxAmount());
    pool.decreaseMaxAmount(30);
    assertEquals(0, pool.maxAmount());
  }

  @Test
  void preservesExistingNegativeValueBehavior() {
    ResourcePoolComponent pool = new StaminaComponent(10, 5, 0);

    assertTrue(pool.consume(-2));
    assertEquals(7, pool.currentAmount());
    pool.restore(-3);
    assertEquals(4, pool.currentAmount());
    pool.currentAmount(-1);
    assertEquals(-1, pool.currentAmount());
    pool.maxAmount(-2);
    assertEquals(-2, pool.currentAmount());
    assertEquals(-2, pool.maxAmount());
  }

  @Test
  void updatesRestorationRate() {
    ResourcePoolComponent pool = new ManaComponent(10, 5, 2);
    pool.restorePerSecond(4);
    assertEquals(4, pool.restorePerSecond());
  }
}
