package engine.rendering.renderingPipeline;

public class Counter {
  private int count = 0;

  public Counter() {}

  public Counter(int initialCount) {
    count = initialCount;
  }

  public int getCount() {
    return count;
  }

  public void setCount(int newCount) {
    count = newCount;
  }

  public void increment() {
    count++;
  }

}
