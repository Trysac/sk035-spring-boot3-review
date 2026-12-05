package sb3review;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Runs the unit and e2e checks of {@link TestMain} under JUnit, so the build gate counts them. */
class HarnessTest {

  @BeforeEach
  void reset() {
    TestMain.passed = 0;
    TestMain.failed.clear();
  }

  @Test
  void unitChecksPass() {
    TestMain.unit();
    assertEquals(List.of(), TestMain.failed);
    assertTrue(TestMain.passed > 0, "no unit checks ran");
  }

  @Test
  void endToEndChecksPass() {
    TestMain.e2e();
    assertEquals(List.of(), TestMain.failed);
    assertTrue(TestMain.passed > 0, "no e2e checks ran");
  }
}
