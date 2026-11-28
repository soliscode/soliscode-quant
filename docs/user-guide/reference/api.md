# API reference

The complete API reference is the Javadoc, generated from the source code. The newest release's is at:

### [SolisCode Quant API reference](https://soliscode.gitlab.io/soliscode-quant/latest/)

The Javadoc of each of the newest three releases is at `https://soliscode.gitlab.io/soliscode-quant/<version>/`, such as `https://soliscode.gitlab.io/soliscode-quant/0.1.2/` for 0.1.2; an older release's leaves the site. `https://soliscode.gitlab.io/soliscode-quant/` lists the versions the site keeps.

The project is private, so its Pages site is for its members only: you must be signed in to GitLab as a member, or the link sends you to the sign-in page.

## Packages

Every package is under `com.soliscode.quant`; the names below leave that out.

### Instruments and their cash flows

| Package | Purpose |
|---|---|
| [`instrument`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/instrument/package-summary.html) | The bonds: fixed-coupon, zero-coupon and interest-at-maturity bonds, built in a market, and the specifications they are built from |
| [`instrument.us.municipal`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/instrument/us/municipal/package-summary.html) | The US municipal note and zero-coupon bond |
| [`instrument.spec`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/instrument/spec/package-summary.html), [`instrument.spec.us.municipal`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/instrument/spec/us/municipal/package-summary.html) | The named bond specifications (`BondSpecs`), and the municipal one |
| [`cashflows`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/cashflows/package-summary.html) | Coupons, principal payments and cash-flow schedules, which a calculation reads whatever the instrument |
| [`option`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/option/package-summary.html) | Embedded calls and puts, their exercise styles (American, Bermudan, European), and the option conventions that say which are exercised |
| [`schedule`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/schedule/package-summary.html) | Periodic date schedules, such as a bond's coupon dates |

### Markets and quotes

| Package | Purpose |
|---|---|
| [`market`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/market/package-summary.html) | Markets and their conventions: the yield basis, price convention, settlement and the yield calculation's rules (`MarketConvention`) |
| [`market.catalog`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/market/catalog/package-summary.html) | The named markets, `Markets`: the default markets and each US bond market |
| [`market.us`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/market/us/package-summary.html) | The US Treasury, corporate, agency and municipal bond markets |
| [`market.quote`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/market/quote/package-summary.html) | Quotes: a price, a yield, a benchmark spread, a z-spread or an OAS, on a trade date |

### Rates, curves and models

| Package | Purpose |
|---|---|
| [`rate`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/rate/package-summary.html) | Interest rates, their bases and compounding |
| [`model`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/model/package-summary.html) | Scenarios, the market data a calculation reads: curves, rate paths and volatilities, each under a symbol |
| [`model.curve`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/model/curve/package-summary.html), [`model.curve.interpolate`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/model/curve/interpolate/package-summary.html) | Rate curves, among them the zero-rate curve that discounts, and their interpolation |
| [`model.lattice`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/model/lattice/package-summary.html) | The Black-Derman-Toy rate lattice, for the option-adjusted spread |
| [`model.termstructure`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/model/termstructure/package-summary.html) | Term structures, and the bootstrap of a curve from bonds |
| `pricing` | The pricing engine: `PricingEngine.analyze` and its measures, contexts and models. It is on `main` and comes in the next release, so the newest release's Javadoc has no page for it yet |

### Calculations and numerics

| Package | Purpose |
|---|---|
| [`calc`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/calc/package-summary.html) | The calculations the bonds and the engine run on. It is not public API from the next release, where the engine takes its place ([F-001](../../design/features/001-pricing-engine/requirements.md), D-1) |
| [`math.solver`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/math/solver/package-summary.html) | The solver's settings (`SolverConfig`) and its failure (`SolverException`) |
| [`math`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/math/package-summary.html), [`math.algebra`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/math/algebra/package-summary.html) | The solvers and the numeric support they use. They are not public API from the next release, with `calc` (F-001, D-5) |

### Dates and calendars

| Package | Purpose |
|---|---|
| [`time`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/time/package-summary.html) | Dates, frequencies and periods |
| [`time.daycount`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/time/daycount/package-summary.html) | Day counts, such as Actual/Actual (ICMA) and 30/360 |
| [`time.calendar`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/time/calendar/package-summary.html), [`time.calendar.catalog`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/time/calendar/catalog/package-summary.html) | Holiday calendars, and the named ones (`Calendars`); the regions' calendars are in `time.calendar.us`, `.americas`, `.europe`, `.asiapacific` and `.africa`, and the holidays several regions share in `time.calendar.western` |
| [`time.adjust`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/time/adjust/package-summary.html) | Business-day adjustments, such as following and preceding |
| [`time.series`](https://soliscode.gitlab.io/soliscode-quant/latest/com/soliscode/quant/time/series/package-summary.html) | Time series keyed by date |

## Stability and versioning

- Every public class and member in the Javadoc is **public API**, except in a package named `internal`, such as `com.soliscode.example.internal`. An `internal` package is for the use of the package tree that holds it, and may change in any release. The SolisCode build fails a SolisCode library's code that uses one from outside that tree; your own code should not use one either. SolisCode Quant has no `internal` package; `calc`, `math` and `math.algebra` leave the public API in the next release, as the table says, though the Java module system does not enforce it until `module-info.java` comes (the jar is an automatic module, which exports every package). This is on `main` already, where a test fails when a public signature of the API names one of their types or a Hipparchus type. The jar's module name is `com.soliscode.quant`.
- Before 1.0.0, versions are `0.1.N`, and **any release may change the public API**. [RELEASES.md](../../../RELEASES.md) lists each change, and [Upgrading](../upgrading.md) says what you must do.
- A deprecated class or member is marked `@Deprecated(since = "<version>", forRemoval = <true or false>)`. Its Javadoc names what to use instead. `forRemoval = true` means a later release removes it.

## Building the reference locally

From the root of a clone:

```sh
mvn -B package site
```

The Javadoc is in `target/site/en/apidocs/`, as [build-and-test.md](../../design/reference/build-and-test.md#site-and-reports) says. Open `target/site/en/apidocs/index.html`. Built from `main`, it has the `pricing` package too.

## See also

- [Configuration](configuration.md)
- [Error messages](errors.md)
