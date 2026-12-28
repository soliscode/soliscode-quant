# First steps

In this tutorial you price a US Treasury bond from its yield, and solve its yield back from that price, and check both against a worked example the US Treasury publishes. It takes about **10 minutes**.

**You learn how to:**
- build a fixed-coupon bond in a market;
- quote it, and price it from a yield quote;
- solve its yield from a price quote.

**Before you begin:** [install SolisCode Quant](installation.md), and have a Maven project on Java 25 with the dependency added.

The figures are 31 CFR Part 356, Appendix B, Section II, Example A: an 8 3/4% Treasury bond issued 15 May 1990, due 15 May 2020, at a yield of 8.84%, has a price of $99.057893 per $100. Appendix B is the Treasury's own statement of how it converts between prices and yields.

## Step 1: Build the bond

A bond is built in a [market](../glossary.md), whose conventions it takes: here the US Treasury market, whose [yield basis](../glossary.md) is Actual/Actual (ICMA), compounded semiannually, as [`USTreasuryBondMarket`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/market/us/USTreasuryBondMarket.html)'s Javadoc says, with its sources. Make a class with a `main` method, and build the bond:

```java
import java.time.LocalDate;
import java.util.Locale;

import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.Scenario;

public class FirstSteps {

    public static void main(final String[] args) {
        final FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(Markets.US_TREASURY_BOND_MARKET)
            .setFirstSettleDate(LocalDate.of(1990, 5, 15))
            .setMaturityDate(LocalDate.of(2020, 5, 15))
            .setAnnualRate(0.0875)
            .build();
        System.out.printf(Locale.ROOT, "%s to %s%n", bond.getFirstSettleDate(), bond.getMaturityDate());
    }
}
```

Run it. You should see:

```text
1990-05-15 to 2020-05-15
```

## Step 2: Price it from its yield

A [quote](../glossary.md) is a price, a yield or a spread, on a trade date. The market sets the [settlement date](../glossary.md): one business day after the trade in the Treasury market, by market practice, as `USTreasuryBondMarket`'s Javadoc says (SEC Rule 15c6-1(a), which sets other US securities' settlement, exempts government securities). Add these lines to `main`:

```java
        final Quote yieldQuote = Quote.ofYield(0.0884, LocalDate.of(1990, 5, 14),
            Markets.US_TREASURY_BOND_MARKET);
        final double price = bond.priceFromQuote(yieldQuote, Scenario.empty());
        System.out.printf(Locale.ROOT, "settles %s, price %.6f%n", yieldQuote.getSettleDate(), price);
```

You should see the price Appendix B prints:

```text
settles 1990-05-15, price 99.057893
```

> **What just happened?** The bond took the yield's conventions from its market, and priced its 60 remaining semiannual coupons and its principal at 8.84%. The scenario holds the market data a calculation may need, such as a discount curve; a price from a yield needs none, so it is empty.

## Step 3: Solve the yield from the price

Now go the other way. Add:

```java
        final Quote priceQuote = Quote.ofPrice(99.057893, LocalDate.of(1990, 5, 14),
            Markets.US_TREASURY_BOND_MARKET);
        final double yield = bond.yieldFromQuote(priceQuote, Scenario.empty());
        System.out.printf(Locale.ROOT, "yield %.4f%%%n", yield * 100);
```

You should see the yield you started from:

```text
yield 8.8400%
```

## Summary

You have priced a Treasury bond from its yield and solved its yield from a price, and matched the Treasury's worked example. On the way you learned to:
- build a fixed-coupon bond in a market;
- quote it, and price it from a yield quote;
- solve its yield from a price quote.

The complete code for this tutorial, which the build runs and checks against each output above: [`FirstStepsTest.java`](../../../quant-analytics/src/test/java/com/soliscode/quant/guide/FirstStepsTest.java).

## See also

- [API reference](../reference/api.md)
- [Glossary](../glossary.md)
