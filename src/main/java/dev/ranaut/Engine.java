package dev.ranaut;

import java.util.*;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@SpringBootApplication
@RestController
public class Engine {
  public static void main(String[] args) {
    SpringApplication.run(Engine.class, args);
  }

  @ExceptionHandler({IllegalArgumentException.class, ArithmeticException.class})
  @ResponseStatus(HttpStatus.BAD_REQUEST)
  public Map<String, String> invalid() {
    return Map.of("error", "Invalid request");
  }

  public record Usage(String id, long time, long units) {}

  public record Tier(long through, long rate) {}

  public record Input(long width, List<Tier> tiers, List<Usage> events, Map<Long, Long> previous) {}

  public record Output(long total, Map<Long, Long> amounts, Map<Long, Long> corrections) {}

  static void check(boolean ok) {
    if (!ok) throw new IllegalArgumentException();
  }

  @PostMapping("/evaluate")
  public Output evaluate(@RequestBody Input r) {
    check(
        r.width > 0
            && r.tiers != null
            && r.previous != null
            && r.events != null
            && !r.tiers.isEmpty());
    long last = 0;
    for (Tier t : r.tiers) {
      check(t != null && t.through > last && t.rate >= 0);
      last = t.through;
    }
    Map<String, Usage> seen = new HashMap<>();
    Map<Long, Long> units = new TreeMap<>(), bills = new TreeMap<>(), changes = new TreeMap<>();
    for (Usage e : r.events) {
      check(e != null && e.id != null && !e.id.isBlank() && e.time >= 0 && e.units >= 0);
      Usage old = seen.putIfAbsent(e.id, e);
      if (old != null) {
        check(old.equals(e));
        continue;
      }
      units.merge(e.time / r.width, e.units, Math::addExact);
    }
    r.previous.forEach(
        (k, v) -> {
          check(k >= 0 && v != null && v >= 0);
          units.putIfAbsent(k, 0L);
        });
    long total = 0;
    for (var entry : units.entrySet()) {
      long used = entry.getValue(), charge = 0, base = 0;
      check(used <= last);
      for (Tier t : r.tiers) {
        if (used <= base) break;
        charge =
            Math.addExact(charge, Math.multiplyExact(Math.min(t.through, used) - base, t.rate));
        base = t.through;
      }
      long key = entry.getKey();
      bills.put(key, charge);
      long delta = charge - r.previous.getOrDefault(key, 0L);
      if (delta != 0) changes.put(key, delta);
      total = Math.addExact(total, charge);
    }
    return new Output(total, bills, changes);
  }
}
