# Billing

## Goal

Recompute charges after late events.

## Decision

Deduplicate usage events by ID before assigning them to fixed billing periods. Rebuild a cumulative graduated tariff for each period, then compare the rebuilt amounts with prior invoice values. Include negative corrections even for periods whose usage vanished.

## Constraints

Periods are nonnegative integer buckets from epoch zero. Rates and totals use integer units and checked arithmetic. No taxes, payment processing, external storage or calendar-specific pricing.

## Verification

Recompute the effect of corrections on billed periods. Test both the service method and the HTTP response. Run [the checks](../src/test/java/dev/ranaut/EngineTest.java) with `bash verify.sh`. The optional `bash benchmark.sh` measures the full verification cycle, including tool startup and compilation where applicable.
