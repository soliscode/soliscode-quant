# Glossary

**Accrued interest**
: The part of the current coupon earned since the last coupon date, which the buyer pays the seller at settlement. Each market's day count measures it. See [F-006](../design/features/006-market-yield-conventions/requirements.md).

**Clean price**
: A price that leaves out the accrued interest, as the US bond markets quote. The present value is the clean price plus the accrued interest.

**Coupon**
: A bond's periodic interest payment, at its coupon rate on the notional, paid each period of its schedule.

**Day count**
: The rule that turns two dates into a fraction of a year, such as Actual/Actual (ICMA) or 30/360. Each day count's Javadoc cites its source.

**Dirty price**
: A price that includes the accrued interest: the present value at settlement.

**Discount curve**
: A curve of zero rates, by time, that discounts each cash flow to settlement. A z-spread and an OAS are measured over it.

**Discount margin**
: What a floating-rate note's yield is above its index, the index held at its rate for settlement and the interest compounded from one payment to the next. See [F-002](../design/features/002-instrument-composition/requirements.md), R-33, and 31 CFR 356 Appendix B, section IV, for the US Treasury's formula.

**Embedded option**
: A call or put that is part of a bond: the issuer's right to redeem it early, or the holder's to sell it back, on dates its exercise style sets.

**Index ratio**
: The level of a price index for a date over its level at the bond's base, which each payment of an index-linked bond is multiplied by. See [Configuration](reference/configuration.md#an-index-linked-bond).

**Market**
: The conventions and defaults of the market a bond trades in: its yield basis, coupon basis, price convention, calendar, settlement delay and market convention. A bond takes each setting from its market where it is not given one. See [Configuration](reference/configuration.md#the-market).

**Market convention**
: The rules of a market's price-to-yield calculation: the date each cash flow is discounted to, the basis of a bond's final period, the zero-coupon convention and the solver's settings. See [F-006](../design/features/006-market-yield-conventions/requirements.md).

**Option convention**
: The rule that says which of a bond's embedded options a calculation exercises, and how: never, at the first call, or wherever exercise is optimal, say. A callable's yield is to the redemption its convention chooses.

**Option-adjusted spread (OAS)**
: The spread over a rate lattice's short rates that gives a bond with embedded options its price, with each option exercised where the lattice says it is optimal. See [F-007](../design/features/007-oas-rate-lattice/requirements.md).

**Par rate**
: The fixed rate at which an interest-rate swap is worth nothing, or, of two floating legs, the spread. See [Configuration](reference/configuration.md#an-interest-rate-swap).

**Perpetual bond**
: A bond with no maturity, which pays its coupon for ever unless the issuer calls it. See [Configuration](reference/configuration.md#a-perpetual-or-fixed-to-float-bond).

**Present value**
: The value of a bond's remaining cash flows at settlement, discounted at a yield or on a curve. It includes the accrued interest.

**Quote**
: A price, a yield, a benchmark spread, a z-spread or an OAS for a bond, on a trade date, in a market that sets its settlement date.

**Real yield**
: The yield of an index-linked bond before the inflation that its index adds.

**Scenario**
: The market data a calculation reads: curves, rate paths, price indices and volatilities, each held under a symbol. A price from a yield needs none, so `Scenario.empty()` does for it.

**Settlement date**
: The date a trade is paid for and the bond delivered, a number of business days after the trade date that its market sets. Prices and yields are at settlement.

**Sinking fund**
: A schedule by which an issuer retires part of a bond issue before its maturity. Its payments may come with the right to deliver bonds in place of cash, or to pay more than is due. See [Configuration](reference/configuration.md#an-amortizing-or-sinking-fund-bond).

**Swap**
: An exchange of interest on one notional, which is not itself paid: a fixed rate against an index, or one index against another. See [Configuration](reference/configuration.md#an-interest-rate-swap).

**Yield**
: The single rate that, on the bond's yield basis, discounts its cash flows to its price: the yield to maturity, or to the call or put its option convention chooses. See [First steps](getting-started/first-steps.md).

**Yield basis**
: The day count, compounding and frequency a yield is quoted on, such as Actual/Actual (ICMA), compounded semiannually, for US Treasuries.

**Yield to worst**
: The lowest yield over the redemptions a bond's options allow: maturity and each call date, the later on a tie. The rule is MSRB Rule G-15(a)(i)(A)(5) and FINRA Regulatory Notice 08-52, as `Bond.yieldToWorstFromQuote`'s Javadoc cites them; [F-006's design](../design/features/006-market-yield-conventions/design.md), section 12, is how the library computes it.

**Z-spread**
: The constant spread over a discount curve's zero rates that discounts a bond's cash flows to its price.

## See also

- [The SolisCode parent's glossary](https://github.com/soliscode/soliscode-parent/blob/v1.1.0/docs/guide/09-glossary.md)
- [Error reference](reference/errors.md)
