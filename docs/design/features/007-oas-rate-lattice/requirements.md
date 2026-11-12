# F-007: The OAS rate lattice, requirements

What the option-adjusted spread (OAS) calculations and the binomial rate lattice under them must do, and the source of each rule. Label `quant::F-007`. It serves goal 1 of [constitution.md](../../system/constitution.md) section 3 (a zero-volatility tree matching discounting, R-09 and R-16) and the second quality requirement of its section 6, "Bonds with embedded options get every analytic", for the OAS. The design is in [design.md](design.md).

Status: Built (#24). F-004 (#37) designs the option models to come, Hull-White and a corrected BDT behind one model interface. It builds on this lattice or replaces it.

## The rule

The OAS of a bond is the spread that, added to every short rate of a lattice calibrated to the discount curve, prices the bond with its embedded options. This is one calculation over the bond's cash flows, its option schedule (its embedded options and option convention) and the lattice. It does not know what kind of bond or option it values ([java-conventions.md](../../reference/java-conventions.md), "Public API"). It applies at each node the rules that the present value with options applies at settlement (F-006 design section 2, [CashflowPresentValueCalculations](../../../../quant-analytics/src/main/java/com/soliscode/quant/calc/CashflowPresentValueCalculations.java)), so that at zero volatility and zero OAS on a curve, the OAS price is the curve's present value with options.

The user's decisions (#24, 2026-11-11):
- **D-1.** #24 keeps the lattice: its walk, its calibration, its root on the settlement date and its tests. The generic option path of `Bond` is #52, the z-spread methods #53, and the refusals when no cash flows remain #54.
- **D-2.** The design is this feature, F-007.
- **D-3.** A lattice that a caller gives the OAS calculations (as an argument, or held in the scenario) is refused if it does not start on the settlement date, or ends before the last cash flow. Today such a lattice gives a wrong value without saying so.
- **D-4.** The OAS walk does not use soliscode-common's `MappedListCursor`, whose `findIndex` always scans from index 0 (soliscode/soliscode-common#12). `CashflowCursor` stays in the library.
- **D-5.** No source read for this task prints an OAS for a tree example, so the callable bond's test checks the published price, and OAS figures worked by hand on the same tree. The acceptance criterion "a callable bond's OAS and price against a published worked example" is met with a published price, and an OAS worked by hand.

## Sources

| Subject | Source | What it gives |
|---------|--------|---------------|
| The BDT model | F. Black, E. Derman and W. Toy, "A One-Factor Model of Interest Rates and Its Application to Treasury Bond Options", *Financial Analysts Journal* 46(1), 1990, pp. 33–39 | A lognormal short rate on a recombining binomial tree with branch probabilities ½, calibrated to the term structure. With a short-rate volatility σ over a step of length Δt, adjacent rates at a level are in the ratio e^{2σ√Δt} |
| A BDT tree at semiannual steps | J. Carpenter, "Fixed Income Financial Engineering", lecture notes, NYU Stern, pp. 2–8 (https://pages.stern.nyu.edu/~jcarpen0/courses/b403333/15fineng.pdf), and "Bond Option Models", pp. 2–5 (https://pages.stern.nyu.edu/~jcarpen0/pdfs/Debtpdfs/16Bond.pdf). The readings they cite are Tuckman and Serrat, *Fixed Income Securities*, chapters 8–12, and Veronesi, *Fixed Income Securities*, chapters 10–11 | BDT with constant volatility σ = 0.17 and h = 0.5, calibrated to zero rates 5.54%, 5.45%, 5.47% and 5.50% at 0.5 to 2 years, compounded semiannually. The tree's short rates are printed to 0.001%: 5.54; 6.004, 4.721; 6.915, 5.437, 4.275; 7.864, 6.184, 4.862, 3.823. One step discounts by 1/(1 + r/2) |
| Calibration by state prices | J. Hull, *Options, Futures, and Other Derivatives*, the chapters on interest-rate trees (forward induction with Arrow-Debreu prices); F. Jamshidian, "Forward Induction and Construction of Yield Curve Diffusion Models", *Journal of Fixed Income* 1(1), 1991 | At each level, the sum over the nodes of the state price times the node's one-step discount factor is the curve's discount factor to the next level. The state prices of the next level follow from those of this one |
| A callable bond on a tree | F. J. Fabozzi's example of a 6.5% four-year annual-pay bond, on a tree with 10% volatility calibrated to on-the-run par yields of 3.5%, 4.2%, 4.7% and 5.2%, as the CFA Institute curriculum reading "Valuation and Analysis of Bonds with Embedded Options" carries it. The values are confirmed by P. Stutz, "CFA Level II Fixed Income Review", CFA Society Los Angeles, October 2024, slide 24 (https://www.cfala.org/files/PStutz_L2_Fixed_Income_24(2).pdf): "call option = 104.643 − 102.899 = 1.744" | The option-free value 104.643, and the value callable at 100 at the end of years 1, 2 and 3, 102.899. The tree's rates are corroborated by a Schweser answer key for the same reading (the 4.4448% and 6.1660% nodes) |

No source read for this task prints the Fabozzi example's tree or states its inputs. The inputs (the par yields, the volatility, the call schedule) are those of Fabozzi's example as it is widely taught. The test calibrates its own tree to them. That tree reproduces the two published values to the three decimals printed, which confirms the inputs. No published OAS for the example was found, so the OAS figures are worked by hand on that tree (D-5, design section 8).

## Requirements

### The lattice

- **R-01. Levels and root.** A lattice has a level at each of its dates, in increasing order. Its first date is the date it values to: its root. A lattice keeps its own copy of the dates, and the list it returns cannot be changed. Built for an OAS, its first date is the settlement date (R-10).
- **R-02. Node count.** A lattice of n levels has n(n+1)/2 nodes, and says so.
- **R-03. Branch probabilities from the model.** Each node gives the probability of each of its branches. The walk weights each child by its branch probability. The rate lattice's branches each have probability ½ (BDT).
- **R-04. BDT spacing.** At each level the short rates are lognormal and evenly spaced. Adjacent rates are in the ratio e^{2σ√h}, with σ the volatility at the level's date. For steps of equal length Δt, h = Δt, BDT's spacing, for any Δt. Steps of unequal length are allowed. For them h is the library's reading, which keeps the variance of the log rate at each level at σ²t (design section 3), as BDT's does for equal steps.
- **R-05. Calibration reprices the curve.** For each level k after the root, the sum of the level's state prices is the curve's discount factor from the root to the level's date, to the calibration's accuracy (design section 3). The curve may be based on another date than the root: the discount factor is the curve's from the root's date.
- **R-06. Negative rates.** The calibration allows negative short rates, with no floor at zero, wherever the rate basis's discount factor is finite and positive. A lattice calibrated to a curve with negative rates reprices it as R-05 says. A level whose rates are negative is the mirror image of a lognormal one: every rate has the same sign, with the same ratios between them. This is the library's reading: BDT's rates are positive.
- **R-07. Bracketed solver.** Each level is solved by a solver that keeps its root within a bracket, which the calibration finds first and bounds.
- **R-08. Calibration failure.** If a level cannot be calibrated, the lattice is not built. A typed exception names the level and its date, and keeps the solver's exception as its cause where there is one. A bare `RuntimeException` is never thrown.
- **R-08a. Invalid arguments.** Level dates that are not strictly increasing, and a volatility that is negative or not finite at a level's date, are refused with an `IllegalArgumentException` that names the argument and the date.
- **R-09. Zero volatility.** At zero volatility, each level's short rate is the curve's forward rate over its step, and the lattice discounts as the curve does.

### The OAS

- **R-10. Rooted at settlement.** The lattices the library builds for an OAS (`CashflowOASCalculations`' curve overloads, and `AbstractBond`'s lattice when the scenario holds none) start on the settlement date. Their other levels are the scheduled dates of the cash flows the buyer receives, and the exercise dates in the walk.
- **R-11. Lattices refused (D-3).** A lattice given to an OAS calculation that does not start on the settlement date, or whose last level is before the last scheduled date of the cash flows the buyer receives, is refused with an `IllegalArgumentException` that names the lattice and the dates.
- **R-12. The buyer's cash flows.** The OAS values only the cash flows the buyer receives, `CashflowSchedule.remaining`'s, scheduled after the settlement date. Each is paid on the notional outstanding before it, from the notional at settlement, with the principal applied in the order of its scheduled dates, as the present value pays them (#47, #50).
- **R-13a. The OAS's discount factors.** An OAS at which a node's rate plus the OAS is outside the rate basis's domain over the node's step (where a discount factor over part of the step would not be finite and positive) is refused with an `IllegalArgumentException` that names the OAS, the node's date and its rate.
- **R-13. The walk.** The value at each node is the probability-weighted value of its children, discounted to the node at the node's short rate plus the OAS, plus the cash flows scheduled in the node's step. Every level is discounted, whether or not an option is exercised in its step.
- **R-14. Exercise at a node.** On an exercise date, the walk applies the present value's rules (F-006 design section 2), with the node's continuation value in place of the present value at settlement:
  - the continuation holds the cash flows scheduled on or after the exercise date, the coupon on it among them;
  - the value the option is tested on is the continuation's value at the date less the interest the exercise pays beyond its price;
  - a certain redemption is exercised on its date;
  - an option is exercised only when that is strictly better for the side that holds it;
  - a full redemption replaces the continuation with its payment;
  - a partial redemption scales the continuation by the share of the notional left and adds its payment;
  - on a date with a call and a put, the call is decided first, as in the present value (F-006 design section 3.5).
- **R-15. Exercise dates.** The evaluations in the walk are those `EmbeddedOption.remainingEvaluationsForModel` gives for the trade date, the option convention and the lattice's dates, after the settlement date and on or before the last cash flow's payment date, as in the present value. Like `remainingEvaluations`, it includes a certain redemption whatever the convention, and orders the issuer's options before the holder's on a date. A European or Bermudan option is evaluated on its exercise dates, as in the present value. An American option is evaluated on every lattice date from its earliest exercise date to its expiration, both included (`AmericanOptionStyle.getEvaluationsForModel`, which stopped before the expiration until Codex's review of #24), where the present value evaluates it on its earliest exercise date only: that is the model's reading of an American option, and it is kept.
- **R-16. Agreement with the present value.** At zero volatility and zero OAS, the OAS present value of a bond with no options, or with European, Bermudan or certain options, is its present value on the lattice's curve with the same options (`CashflowZSpreadCalculations` at zero spread), to within 1e-10 per 100, for the lattices the library builds (R-10). American options differ by R-15.
- **R-17. Option-free bond at any volatility.** At zero OAS, the OAS present value of a bond with no options is its present value on the curve, at any volatility, to the calibration's accuracy.
- **R-18. Average and maximum life.** The OAS analysis reports the average life: the expected principal-weighted mean time from settlement to the principal payments' payment dates, exercised redemptions at their exercise dates included, in years of the curve's day count, as the z-spread's analysis measures it (F-006 design section 6). It also reports the maximum life: the latest such time, on any path, at which principal is paid.
- **R-19. Results.** `RELEASES.md` records each change in results.
