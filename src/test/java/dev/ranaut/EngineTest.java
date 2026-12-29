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

  @Test
  void restartTiersAtPeriodBoundaryAfterLateUsage() {
    var tiers = List.of(new Engine.Tier(5, 3), new Engine.Tier(100, 2));
    var usage = List.of(new Engine.Usage("new", 10, 3),
        new Engine.Usage("old", 9, 4), new Engine.Usage("late", 1, 2));
    var result = engine.evaluate(new Engine.Input(10, tiers, usage, Map.of(0L, 12L, 1L, 9L)));
    assertEquals(26L, result.total());
    assertEquals(Map.of(0L, 17L, 1L, 9L), result.amounts());
    assertEquals(Map.of(0L, 5L), result.corrections());
  }
}
