# Upgrading

For the full list of changes in each release, see [RELEASES.md](../../RELEASES.md).

## Moving to a new release

1. Install the new release, and the SolisCode parent it builds on, as [Installation](getting-started/installation.md) says.
2. Change the `<version>` of `com.soliscode:quant-analytics` in your POM.
3. Read the section below for each release between yours and the new one, and make the changes it lists.
4. Build, and fix each use of a deprecated class or member that the compiler reports.

## Upgrading to the next release from 0.1.2

**Summary:** the next release adds the pricing engine (`PricingEngine.analyze`), and gives every market a currency. Most code builds unchanged. Code that implements `Market`, `BondMarket` or `Instrument` itself, or builds a custom market, needs the changes below. These are on `main`, under `## Unreleased` in [RELEASES.md](../../RELEASES.md).

The next release builds on the SolisCode parent 0.1.17, where 0.1.2 builds on 0.1.14: install the parent 0.1.17 from its tag, `v0.1.17`, as step 1 of [Installation](getting-started/installation.md#1-the-soliscode-parent) says for 0.1.14.

### Breaking changes

#### Every market has a currency

**What changed:** `Market.getCurrency()` is a new abstract method of `Market` and `BondMarket`. The predefined markets give `USD`. `BondMarket.Builder` and `CustomBondMarket.Builder` refuse to build without a currency (`IncompleteBuilderException`), unless the builder was made from a market, whose currency it copies. `CustomBondMarket`'s three public constructors take the currency as a new last parameter, and its `equals` compares the currency.
**Why:** every result of the pricing engine carries its instrument's currency ([F-001](../design/features/001-pricing-engine/requirements.md), D-6).
**What you do:**

```diff
- BondMarket market = BondMarket.builder().setName("mine").build();
+ BondMarket market = BondMarket.builder().setName("mine").setCurrency(Currency.getInstance("USD")).build();
```

A class of your own that implements `Market` or `BondMarket` adds `getCurrency()`.

#### `Instrument` extends `Priceable`

**What changed:** `Instrument` extends the pricing engine's `Priceable`, so it has a new abstract method, `getPricingTerms()`. Every bond of the library has it already.
**Why:** so that the pricing engine prices every instrument, a caller's own among them (F-001, R-03; the user's decision on #71).
**What you do:** a class of your own that implements `Instrument` without extending one of the library's bonds implements `getPricingTerms()`, built with `PricingTerms.builder(cashflows, marketConvention, priceConvention)`.

### Changed results

Durations and convexities from the pricing engine are normalized, −(1/PV)·dPV/dx and (1/PV)·d²PV/dx², where the analysis types' `getDuration()` and `getConvexity()` give the raw derivatives. The analysis types keep their API in this release, though an analysis's price and derivatives can differ in their last place. A yield or z-spread solved from a price can move within the solver's accuracy. RELEASES.md gives each.

## Upgrading to 0.1.2 from 0.1.1

**Summary:** 0.1.2 publishes the Javadoc to GitLab Pages ([API reference](reference/api.md)). It changes no API and no result: nothing to do.

## Version support

Before 1.0.0, versions are `0.1.N`, and any release may change the public API. Only the newest release gets fixes: a fault is fixed in the next release, not in an older one.

## See also

- [API reference](reference/api.md#stability-and-versioning)
- [Installation](getting-started/installation.md)
