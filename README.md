# meterfold

Recompute charges after late events.

Deduplicate usage events by ID before assigning them to fixed billing periods. Rebuild a cumulative graduated tariff for each period, then compare the rebuilt amounts with prior invoice values. Include negative corrections even for periods whose usage vanished.

## Run the checks

Use JDK 21 and Maven 3.9. From the repository root run the same checks as CI.

```sh
bash verify.sh
```

## HTTP example

Start the local service with `mvn spring-boot:run`. In a second terminal run the following command.

```sh
curl -H "Content-Type: application/json" --data-binary @example.json http://localhost:8080/evaluate
```

The sample returns `total` equal to `19`.

## Executable example

[Source](src/main/java/dev/ranaut/Engine.java) · [Full test suite](src/test/java/dev/ranaut/EngineTest.java) · [Design decision](docs/design.md)

Recompute the effect of corrections on billed periods. Test both the service method and the HTTP response. The following example is the full contents of `src/test/java/dev/ranaut/EngineTest.java`.

```java
package dev.ranaut;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class EngineTest {
  @Autowired MockMvc mvc;
  @Autowired Engine engine;

  @Test
  void endpoint() throws Exception {
    mvc.perform(
            post("/evaluate")
                .contentType("application/json")
                .content(
                    "{\"width\":10,\"tiers\":[{\"through\":5,\"rate\":3},{\"through\":100,\"rate\":2}],\"events\":[{\"id\":\"x\",\"time\":2,\"units\":7}],\"previous\":{\"0\":15}}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.total").value(19));
    mvc.perform(post("/evaluate").contentType("application/json").content("[]"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void corrections() {
    var tiers = List.of(new Engine.Tier(5, 3), new Engine.Tier(100, 2));
    for (int i = 0; i <= 100; i++) {
      var e = new Engine.Usage("one", 1, i);
      var x = engine.evaluate(new Engine.Input(10, tiers, List.of(e, e), Map.of(1L, 10L)));
      assertEquals(3 * Math.min(i, 5) + 2 * Math.max(0, i - 5), x.total());
      assertEquals(-10L, x.corrections().get(1L));
    }
    assertThrows(
        IllegalArgumentException.class,
        () ->
            engine.evaluate(
                new Engine.Input(10, tiers, List.of(new Engine.Usage("bad", 0, 101)), Map.of())));
  }
}
```

## Limits

Periods are nonnegative integer buckets from epoch zero. Rates and totals use integer units and checked arithmetic. No taxes, payment processing, external storage or calendar-specific pricing.

## Further work

Pool usage across accounts. See [contribution notes](CONTRIBUTING.md) and [license](LICENSE).
