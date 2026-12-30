# F-007: The OAS rate lattice, design

How the rules of [requirements.md](requirements.md) are met. Paths are under `quant-analytics/src/main/java/com/soliscode/quant/`.

Status: Built (#24); section 10, the generic analytics of a bond whose options do not depend on rates, Built (#59). Section 1 describes the code before #24. Where the build reads the design one way of two, the reading is marked *Built reading*. Since #74 (F-001 design section 22, decision D-8) `Bond.hasRateDependentOptions()` is `hasRateDependentOptions(OptionConvention)`, and the bond's analytics that chose by it (its OAS methods and analyses) are gone: the pricing engine's models apply R-22's rule (`LatticeModel.bdt()`, which values a bond with no rate-dependent option on the curve; `Scope.ALL` keeps the lattice for every bond), and the facade's OAS of such a bond is its z-spread from any quote. This record of what #24 and #59 built is not rewritten. Since #94 (F-002 design section 12) one class, `Bond`, replaces the bond classes and specs named here (`FixedCouponBond`, `ZeroCouponBond`, `InterestAtMaturityBond`, `AbstractBond`, `FixedRateBond`, `FloatingRateBond`, the municipal ones and the specs). What is said of them holds for a `Bond` of those terms, and F-002's section 12 says where each choice is.

## 1. The code as it stands

- **The lattice.** `model/lattice/AbstractLattice` builds a recombining binomial tree with one level per date, rooted at the first date. Node ids are given from the last level back, so the root has the largest id. `getNumberOfNodes()` returns the id of the last level's last node, which is that level's size less one, not the node count. `accept` visits depth first and reaches a node once per path to it. `RateLattice` calibrates the levels to its `ZeroRateCurve` in `initNodeRates`.
- **The calibration.** Each level is solved for its highest rate with Commons Math's `NewtonRaphsonSolver`, which keeps no bracket, at the yield solver's settings (`BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG`: an accuracy of 1e-5 and 20 evaluations). The lowest rate is floored at 0. A failure is rethrown as a bare `RuntimeException`. The solved function spaces the rates by e^{2σΔt·j}, but the rates set on the nodes afterwards are spaced by e^{2σj}, so the two agree only when Δt = 1. Neither is BDT's e^{2σ√Δt}. The target is `rateCurve.discountFactor(0.0, t, 0.0)`, with t in years from the lattice's root, which takes the root to be the curve's base date. Each node's "spot discount" is the plain average of its parents' spot discounts times its own one-step discount. From the fourth level on, the paths into a node's two parents differ in number, so the average is wrong and the level does not reprice the curve.
- **The walk.** `CashflowOASCalculations.PVRateLatticeVisitor` values the full schedule, not the buyer's cash flows. It reads its notionals from `CashflowCalculations.remainingNotionalPath`, which puts the original notional on the settlement date (#51). It takes cash flows and exercise dates from cursors built on `MappedListCursor`, which always scans from index 0 (soliscode/soliscode-common#12). It sizes its node table with `getNumberOfNodes()`, so every OAS through the lattice throws `IndexOutOfBoundsException`. It weights children ½ each whatever the model. When a step has no exercise, the children's value is never discounted to the node. Its full-redemption test `notionalFactor - 1.0 < NOTIONAL_TOLERANCE` is always true. Its exercise test compares the continuation with the price, without the accrued interest that the present value takes off (F-006 design section 2).
- **The exercise list.** The walk takes its evaluations from `EmbeddedOption.remainingEvaluationsForModel`. Unlike `remainingEvaluations`, which the present value uses, it leaves out a certain redemption that the convention excludes. On one date it keeps the options in the list's order, where `remainingEvaluations` puts the issuer's first (`WALK_ORDER`).
- **The root.** The curve overloads of `CashflowOASCalculations` and `AbstractBond.getLatticeFromScenario` build the lattice from `getCashflowDates()`, every payment date of the full schedule. So the root is the first payment date, and a bond settled after it is valued to that date.

## 2. What changes

| Part | Change | Requirement |
|------|--------|-------------|
| `AbstractLattice` | `getNumberOfNodes()` returns n(n+1)/2. The constructor copies the level dates (`List.copyOf`) before it checks them, and refuses dates that are not strictly increasing (R-08a). `getLevelDates()` returns that unmodifiable copy, so the dates checked, the dates valued and the dates reported are the same (R-01). The level times t_k stay year fractions from the root | R-01, R-02, R-08a |
| `LatticeNode` | Adds `double getBranchProbability(int child)`, the probability of the branch to `getChildren().get(child)`. `AbstractLatticeNode` holds the probabilities its lattice sets, ½ each until set | R-03 |
| `RateLattice` | Calibrated by state prices with BDT spacing, its own solver settings, a bracket and no floor (section 3). Its targets are the curve's discount factors from the root's date. Its branch probabilities are ½ for both branches (BDT). A protected constructor takes them instead as a `ToDoubleBiFunction<Integer, Integer>`, the probability of the first branch at (level, position), the second being 1 minus it; the public constructors pass ½. The calibration's state prices and the nodes' `getBranchProbability` both read it, and it is given before the lattice is built, so a subclass's probabilities need no state of its own during construction. A probability that is not finite or not in [0, 1] is refused with an `IllegalArgumentException` naming the level and position. A volatility that is negative or not finite at a level's date is refused (R-08a) | R-04 to R-09 |
| `RateLatticeNode` | Adds `getStatePrice()`, the node's Arrow-Debreu price. `getSpotDiscount()` keeps its name and becomes the expected discount factor from the root to the end of the node's step, given the node: state price × one-step discount ÷ weight. A last-level node has no step: its forward rate is 0, its discount 1, and its spot discount the state price ÷ weight, the expected discount factor to its own date | R-05 |
| `rate/Compounding` | Adds `default boolean allowsRate(double annualRate, double years, Frequency frequency)`: whether every discount factor at the rate over any time up to `years` is finite and positive. The default tests the factor over `years`; the library's compoundings override it with their domains, 1 + r/m > 0 for periodic and simple fraction, 1 + r·years > 0 for simple, 1 − r·years > 0 for simple discounting, and every r for continuous. `InterestRateBasis.allowsRate(rate, years)` passes its frequency | R-06, R-13a |
| `model/lattice/LatticeCalibrationException` | New, unchecked, with a `serialVersionUID`, thrown by `RateLattice` when a level cannot be calibrated | R-08 |
| `EmbeddedOption.remainingEvaluationsForModel` | Includes a certain redemption whatever the convention, and sorts by `WALK_ORDER`, as `remainingEvaluations` does. It is public, so `RELEASES.md` records it | R-15 |
| `CashflowOASCalculations` | The walk of section 5 replaces `PVRateLatticeVisitor`. The lattice is built (section 4) or checked (R-11). The analysis's average and maximum life follow section 6 | R-10 to R-18 |
| `CashflowCalculations` | Takes `interestAtRedemption` from `CashflowPresentValueCalculations` (package-private), so that both walks call one method. `remainingNotionalPath` is removed: it is package-private, and its users were the visitor and #50's `PrincipalScheduledOrderTest` (section 8) | R-12, R-14 |
| `AbstractBond.getLatticeFromScenario` | Takes the quote's trade and settlement dates, and builds the lattice as section 4 does. A lattice held in the scenario is checked by the calculation (R-11). Every OAS method of `AbstractBond` takes its lattice from it: the present value, price and analysis from an OAS, and, since #55, the OAS and its analysis from a price, which built theirs from the curve whatever the scenario held. Since #57 it reads the curve and volatility the quote names (an `OASQuote`'s, or a `PriceQuote`'s market's), and a held lattice under that curve's lattice symbol: the quote's market's `getDiscountLatticeSymbol()` for that market's discount curve, the curve's key for any other. It read the bond's market's symbols | R-10, R-11 |
| `CashflowCursor` | Unchanged and no longer used. Its Javadoc notes that it rests on `MappedListCursor` (D-4), and noted soliscode/soliscode-common#12 until #89 | D-4 |

`Lattice.accept` and `LatticeVisitor` stay as they are. The walk is a loop over levels, so it does not need them.

## 3. The calibration

The levels are d_0 < d_1 < … < d_n, with d_0 the root. t_k is the year fraction from d_0 to d_k on the curve basis's day count (the lattice's day count, as today), and Δ_k = t_{k+1} − t_k. Every interval in the lattice and the walk is measured this way, as a difference of times from the root, not as `yearFraction(d_k, d_{k+1})`: 30/360 ISDA is not additive (30 January to 28 February to 31 March counts 28 + 33 days, 30 January to 31 March 60), and the walk must discount over the same intervals the calibration solved. One step at rate r discounts by df(r, Δ_k) = `basis.discountFactor(r, Δ_k)`, the curve basis's compounding. Node (k, j) is at level k and position j = 0 … k.

- **Targets.** P_k = `curve.discountFactor(d_0, d_k)`: the curve's discount factor from the root's date, whatever the curve's base date (R-05).
- **Spacing.** r_{k,j} = x_k · c_{k,j}, with c_{k,j} = e^{(k − 2j) σ_k √h_k} and σ_k the volatility at d_k (`volatilityPath.getAtDate(d_k)`, as today). x_k is the level's central rate, the geometric mean of its rates, and the factors are symmetric about it, so x_k stays near the forward rate F_k at any depth and volatility, and an absolute accuracy in it is one doubles can resolve. (Solving for the highest rate, as today, puts the unknown at x·e^{kσ√h}: about 2.4e4 at level 59 of a semiannual lattice at σ = 0.3, where the spacing of doubles, 3.6e-12, is already above the accuracy.) For x_k > 0, j = 0 is the highest rate, as today. For x_k < 0 every rate at the level is negative, and j = 0 is the lowest: the mirror image of a lognormal level, the library's reading (R-06).
- **The step h_k.** For k ≥ 1, h_k = t_k / k, the mean step to level k. With branches ½, the variance of ln |r| across level k is k·(σ_k√h_k)² = σ_k² t_k, the lognormal variance at t_k that BDT's tree has. A lattice given other probabilities keeps the spacing, not that variance. For equal steps h_k = Δt, so adjacent rates are in BDT's ratio e^{2σ√Δt} (R-04). For unequal steps this is the library's reading, which BDT does not cover: it keeps each level's variance, and in exchange the spacing at a level is set by the mean step to it, not by the step into it. After a short first step (a settlement between coupon dates, which every lattice the library builds has) the next level's spacing is σ√h, a little less than σ√Δ over the full step.
- **State prices.** Q_{0,0} = 1. For k = 0 … n−1, x_k solves f(x) = Σ_j Q_{k,j} · df(x · c_{k,j}, Δ_k) − P_{k+1} = 0. Then Q_{k+1,i} = Σ_{parents j} Q_{k,j} · p_{j→i} · df(r_{k,j}, Δ_k). The weights (the probabilities of reaching each node) follow the same way, without the discount.
- **What the calibration needs of a compounding.** For the root to be unique, df(r, Δ) must be finite, positive and strictly decreasing in r on an interval of rates that holds 0. Every compounding the library has meets this: periodic, simple, continuous, simple discounting, and simple fraction, whose factor (1 + r/m)^w (1 + r f) is a product of factors that are positive and increasing on r > max(−m, −1/f). A `Compounding` of a caller's own may not; it is not refused. Whatever the compounding, the bracket holds a sign change of f, and any root in it reprices the curve (R-05), so the calibration's result meets R-05 for every compounding, and is the unique one for those that meet the condition.
- **The domain, and why f has one root.** The domain is an interval of x on which every df(x · c_{k,j}, Δ_k) is finite and positive. Each c_{k,j} is positive, and each df is strictly decreasing in its rate, so f is strictly decreasing on the domain. For periodic compounding at frequency m the domain is x > −m / c_max, with c_max = e^{kσ_k√h_k} the largest factor, and f tends to +∞ at its lower end and to −P_{k+1} as x grows. (Below it, over a step shorter than a period, the library's periodic compounding falls back to simple interest, where f stays positive; the bracket never goes there.) For simple compounding it is x > −1/(c_max Δ_k), with the same limits. For continuous compounding it is every x. For simple fraction compounding it is x > −m/c_max, as for periodic: the fraction's factor 1 + (r/m)·φ, with φ below 1, is positive wherever 1 + r/m is. For simple discounting, df = 1 − rΔ, it is x < 1/(c_max Δ_k), and f tends to +∞ as x falls; at the upper end only the highest node's factor reaches 0, so f tends to −P_{k+1} there for a one-node level only, and a deeper level at high volatility may have no root in the domain, which the calibration reports as a failure (R-08). For the other compoundings, with P_{k+1} finite and positive, f takes both signs on the domain, and there is exactly one root, which may be negative (R-06). At zero volatility every c_{k,j} is 1, so x_k is the curve's forward rate over the step (R-09).
- **The bracket.** It starts from a point s_k inside the domain: the forward rate F_k = `basis.impliedRate(P_k / P_{k+1}, Δ_k)` if every df is finite and positive there, else F_k halved toward 0 until they are (0 is always inside, where every df is 1), at most 60 times. On a negative-rate curve at depth F_k can lie below the domain's lower end, −m/c_max for periodic compounding (about −0.0046 at level 43 of a flat −0.5% semiannual curve at σ = 0.2, where F_k = −0.005). With δ = max(0.01, |s_k|), it tries [s_k − δ, s_k + δ], and doubles δ while f does not change sign. Once a point tried leaves the domain, the search bisects between it and the last point inside, so it approaches the domain's bound from inside (*Built reading:* the bisection keeps the outside point, so it closes in on the bound and not on the start; at level 47 of the flat −0.5% case the root is within 1e-7 of the bound), where f tends to +∞ at the lower end and to −P_{k+1} at the upper. At most 60 doublings and 60 midpoints on each side. f(lo) ≥ 0 ≥ f(hi) is then a bracket.
- **The solver.** `math.NewtonRaphsonWithBisectionSolver` (#8; `math.solver`'s until F-001's #69), which keeps the root within its bracket and throws `SolverException` when it does not converge, started from s_k. The calibration has its own `SolverConfig`, `RateLattice.CALIBRATION_SOLVER_CONFIG`: an absolute accuracy of 1e-12 in the rate and of 1e-12 on the discount factor (F-001 design section 12.4, #69), and 100 evaluations, in place of the yield solver's settings. f's derivative comes from `DerivativeStructure`, as today.
- **Failure (R-08).** `LatticeCalibrationException` is thrown when P_{k+1} is not finite and positive, when no bracket is found, or when the solver throws. Its message names the level k, its date d_k, the date of its target d_{k+1}, and P_{k+1}. It keeps the solver's exception as its cause; the first two cases have none.
- **Arguments (R-08a).** The checks come before any level is solved: level dates that are not strictly increasing (`levelDates`), and a volatility at a level's date that is negative or not finite (`volatilityPath`), each refused with an `IllegalArgumentException` naming the argument and the date. The root's volatility is checked too, though the root has one node.

## 4. The lattice the library builds (R-10)

`CashflowOASCalculations.latticeDates(cashflows, tradeDate, settleDate, options, convention, scenario)`, package-private, gives the dates, and `CashflowOASCalculations.lattice(cashflows, tradeDate, settleDate, options, convention, scenario, curve, volatility)` builds `new RateLattice(dates, curve, volatility)`. *Built reading:* `lattice` is public, since `AbstractBond`, in another package, builds the same lattice; the curve overloads call it too. The dates are:
- the settlement date;
- the scheduled dates of `cashflows.remaining(settleDate, scenario)`;
- the dates of the evaluations `EmbeddedOption.remainingEvaluationsForModel` gives on those dates, after the settlement date and on or before the last remaining payment date. An American option's dates are model dates, so they are there already. This adds a European or Bermudan date, and an American option's earliest exercise date, which that method adds.

The dates are distinct and sorted. A schedule with nothing left gives the one level, the settlement date.

## 5. The walk

`CashflowOASCalculations` values a schedule on a lattice by one private method over the algebra N (`double`, or `DerivativeStructure` in the OAS), which every public method uses.

**Checks (R-11).** The lattice's first date must be the settlement date, and its last date must not be before the last scheduled date of the remaining cash flows. *Built reading:* nor before the last evaluation in the walk, which may fall after the last scheduled date and on or before the last payment date; the lattices the library builds hold it. Otherwise `IllegalArgumentException("lattice: starts on <d_0> and ends on <d_n>; it must start on the settlement date <s> and reach the last cash flow, scheduled <c>")`.

**The OAS's discount factors (R-13a).** Before the walk, each node's rate plus the OAS is checked against the basis's domain over its step, `basis.allowsRate(r_{k,j} + OAS, Δ_k)`, and each cash flow's D(s → p) at the OAS must be finite and positive. A test of the factor alone is not enough: periodic compounding over an even number of periods gives a finite, positive factor for a rate below −100% a period. Otherwise `IllegalArgumentException("oas: <oas> gives a discount factor that is not finite and positive at the node of <d_k> with rate <r>")`. Inside the domain every factor over a sub-interval of the step is finite and positive too, for the library's compoundings: 1 + ρ/m > 0 does not depend on the time, and for simple compounding or discounting a shorter time keeps 1 ± ρτ positive. The calibration's own domain test uses `allowsRate` the same way. A price from an OAS throws it. An OAS solved from a price runs the walk at the solver's points, within the spread solver's bounds (`BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG`, −0.10 to 0.20). *Built reading, the user's decision of 2026-11-12 (#24's code review):* each of the solve's bounds is moved to the nearest OAS, toward 0, at which every node's rate, and every D(s → p), is in the domain, found by bisection between the configured bound and 0, when the configured bound is not, until the two ends are adjacent doubles (at most about 2,100 halvings from `Double.MAX_VALUE`, the bound of `SolverConfig(accuracy)`). On a lattice deep into a negative-rate curve the lowest rates near the domain's lower bound, and the configured −0.10 would be refused; under simple discounting, whose domain is bounded above, the configured 0.20 may be (Codex's code review). A price that needs an OAS beyond a moved bound, on that bound's side, is refused with `IllegalArgumentException("presentValue: … needs an OAS below …")` or `"… above …"`; otherwise the solver's own exception says the price is outside the configured range. Each library compounding's `allowsRate` also checks that the discount factor over the time is finite, so that a rate in the domain whose factor overflows is refused too; a factor that underflows to 0 is allowed, being right to a double's precision (the stand-in's round 4).

**Times.** τ(v) is the year fraction from d_0 to v on the lattice's day count, and an interval from v to w is τ(w) − τ(v) (section 3). df(ρ, v → w) = `basis.discountFactor(ρ, τ(w) − τ(v))`.

**Cash flows (R-12).** The cash flows are `cashflows.remaining(settleDate, scenario)`. The notional before each one is worked out as in `CashflowPresentValueCalculations.walk`: from the remaining schedule's notional, with the principal applied in `CashflowCalculations.scheduledOrder`. The notional outstanding on a date is the notional before the principal scheduled on it (`notionalAt` there). Each cash flow belongs to the step that holds its scheduled date: [d_k, d_{k+1}) for k < n, and the closed step [d_n, d_n] for the last level. Its value at a date v in its step is

  amount × df(ρ, v → s) × D(s → p)

with ρ the node's rate plus the OAS, s its scheduled date, p its payment date, and D(s → p) the curve's discount factor from s to p with the OAS added to its zero rates (`ZeroRateCurve.discountFactor(s, p, spread)`, 1 when p = s). A coupon that a business-day adjustment pays after its scheduled date is then common to both branches of an exercise on a date between the two, as in the present value (F-006 design section 2). At zero volatility the product is the curve's discount factor to p (D telescopes, `ZeroRateCurve.discountFactor` being P(base, p)/P(base, s) since #25), so R-16 holds whatever the adjustment.

**Exercise dates (R-15).** The evaluations are `remainingEvaluationsForModel(options, tradeDate, convention, lattice dates)`, kept if they fall after the settlement date and on or before the last remaining payment date (the present value's cut-off, `remaining.maxDate()`). Each belongs to the step that holds its date, the last level's step being closed. For each evaluation date u the walk works out once, since they do not depend on the node:
- N_u, the notional outstanding on u;
- a(u), the interest the exercise pays beyond its price, on N_u: `CashflowCalculations.interestAtRedemption`, the full coupon whose accrual ends on u and the accrued interest of the coupon whose accrual period holds u strictly inside;
- the exercise cash flow E, its cash amount on N_u, and the share q it redeems: 1 for a full redemption; E's notional over N_u, capped at 1, for a principal cash flow; 0 for one that is not principal, as in the present value.

**At a node (k, j) (R-13, R-14).** With ρ = r_{k,j} + OAS, and the step's end e = d_{k+1} for k < n:
1. V = Σ_i p_i · V(child i), the value at e of the cash flows scheduled from e on. A last-level node has V = 0 and e = d_n.
2. v_prev = e. For each evaluation in the step, from the last in the walk's order to the first (so, on a date, the holder's options before the issuer's, and the issuer decides on the value left to it):
   - V ← V · df(ρ, u → v_prev), then V ← V + the cash flows scheduled in [u, v_prev), valued at u. For the last level, with u = v_prev = d_n, that is the cash flows scheduled on d_n, the first time only. V is now the continuation at u.
   - v_prev ← u.
   - If N_u ≤ 0, go to the next evaluation.
   - The option is exercised if it is certain, or if `isExercised(asDouble(V) − a(u), strategy, original notional, N_u, scenario)`.
   - If it is exercised: payment = E's cash amount + q · a(u). A full redemption sets V = payment. Otherwise V = V · (1 − q) + payment.
   - Before the evaluations of its date, a delivery date u of a sinking fund is a stop too (`EmbeddedOption.deliveryDates`; F-002 design section 7; Built, #96): the cash flows added first are those scheduled after u, V is then the value of what remains after u's repayments, and u's own are added, each repayment at the lower of its price and the same notional's share of V. A walk without a delivery option has none, and is as it was.
3. V ← V · df(ρ, d_k → v_prev) + the cash flows scheduled in [d_k, v_prev), valued at d_k (for the last level, those on d_n if step 2 did not add them).

The root's V is the present value at settlement. The price is then the price convention's, with the accrued interest of `CashflowCalculations.accruedInterest`, as today. A full redemption's payment is valued at u, as in the present value.

**Bounds.** The walk visits each node once, O(n²) nodes. Each node handles the cash flows and evaluations of its own step, and the per-date values are worked out once, so the walk costs O(n² + n·(c + e)) for c cash flows and e evaluations, plus O(e·c) for the a(u).

## 6. Average and maximum life (R-18)

Each node carries, beside V, the expected sums L (principal × years) and M (principal), and the maximum life X, all undiscounted. Years are from the settlement date to the payment date on the curve's day count, as the z-spread's analysis measures them (`CashflowPresentValueCalculations` with `zeroCurve.getDayCount()`); an exercised redemption is measured to its exercise date, as there.
- From the children: L = Σ p_i L_i, M = Σ p_i M_i, and X = the largest X_i of a child with M_i > 0, else 0.
- A principal cash flow redeeming a, paid on p, adds a·t(p) to L and a to M, and makes X at least t(p).
- A full exercise at u sets L = N_u·t(u), M = N_u and X = t(u). A partial one sets L = L(1 − q) + q·N_u·t(u) and M = M(1 − q) + q·N_u, and makes X at least t(u).

The root gives the average life L/M (0 when M = 0) and the maximum life X.

## 7. Tolerances

- **The calibration** solves each level's central rate x_k to 1e-12, which doubles resolve near any rate below about 4 (ulp(4) ≈ 8.9e-16 × 4). A discount factor over at most 30 years then moves by at most about 3e-11 per unit, so a level reprices its target to 1e-10 relative; the tests use that.
- **Prices worked by hand to 40 digits** are compared to 1e-8 per 100. The calibration's error reaches a price through at most 30 years of discounting, about 3e-9 per 100, and the sums of doubles over a few hundred cash flows add much less. Where no calibration enters (zero volatility on a flat curve, where every x_k is the forward rate), 1e-10.
- **Against Fabozzi's printed values**, 5e-4, half a unit in the third decimal printed. The model's own value is 102.89855, so the test also holds it to the hand figure at 1e-8.
- **Against Carpenter's printed rates**, 1e-5 per unit of rate. They are printed to 0.001% (5e-6 of rounding), and her drifts to four figures. The tree calibrated to her zero curve differs from the printed rates by at most 4.8e-6.
- **An OAS solved from a price** is compared to the spread solver's accuracy, 1e-5 (`BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG`), as `OptionFreeOASAnalysisTest` does.

## 8. Tests

Each test cites its source in its Javadoc. The expected figures are a source's printed figures, or hand calculations done outside the code (Python `decimal`, 40 digits, the working in each figure's comment).

| Test | What it shows | Expected figures from |
|------|---------------|-----------------------|
| `RateLatticeCalibrationTest`: Carpenter's tree | The semiannual BDT tree at σ = 0.17, calibrated to 5.54%, 5.45%, 5.47% and 5.50%, gives the printed rate at each node, to 1e-5. Adjacent rates are in the ratio e^{2·0.17·√0.5} = 1.27178. The branch probabilities are ½ | Carpenter (requirements, Sources) |
| … unequal steps | A lattice with a first step of 0.25 years and then half-years: at each level, adjacent rates are in the ratio e^{2σ√(t_k/k)} | Section 3, by hand |
| … repricing | At each level, the state prices sum to the curve's discount factor from the root, to 1e-10 relative: on an upward curve over 30 semiannual levels, where the averaged spot discounts went wrong, and on a flat −0.5% curve (R-06). The curve's base date is before the root (R-05) | The curve's rates, by hand |
| … zero volatility | One rate per level, the forward rate | The curve, by hand |
| … failure and refusals | A curve with a zero rate of −300% semiannual at 0.75 years, level 2's time, where the discount factor (1 − 1.5)^{−1.5} is NaN, throws `LatticeCalibrationException` naming level 1, its date and level 2's date. A NaN or negative volatility, and level dates out of order, are refused with `IllegalArgumentException` (R-08a) | |
| … deep and volatile | A 30-year semiannual lattice (61 levels) on a flat 5% curve at σ = 0.3 builds, and every level reprices the curve to 1e-10 relative | The curve, by hand |
| … deep and negative | A 61-level semiannual lattice on a flat −0.5% curve at σ = 0.2, where the forward rates lie below the domain from level 43, builds and reprices the curve to 1e-10 relative | The curve, by hand |
| … node count | 1, 4 and 30 levels give 1, 10 and 465 nodes | n(n+1)/2 |
| `OASLatticeCallableTest`: Fabozzi's bond | On a lattice at 10% volatility calibrated to the zero curve bootstrapped by hand from par yields of 3.5%, 4.2%, 4.7% and 5.2% (annual), the 6.5% four-year bond is worth 104.643 option-free and 102.899 callable at 100 at the end of years 1, 2 and 3, to 5e-4, and 104.6430977… and 102.8985507… by hand, to 1e-8 | Fabozzi, through Stutz (requirements, Sources), and the hand calculation |
| … at an OAS | At OAS 35 bp the callable bond is worth 102.2180086347… and the option-free 103.3816368247…; at 50 bp 101.8820342500… and 102.8471833823…, to 1e-8. The OAS solved from 102.2180086347… is 0.0035, and from 101.8820342500… is 0.005, to 1e-5 (D-5) | Hand calculation on the same tree |
| `OASLatticeBulletTest` | A semiannual bullet settled between coupon dates is worth the curve's present value at zero OAS, at 0% and 20% volatility, to 1e-8 (R-17). At zero volatility on a flat curve, its OAS price at a spread s is Σ c·(1 + (y + s)/2)^{−2t}, to 1e-10 (R-09, R-13). Through `Bond.priceFromOAS`, settled after its first coupon, it is worth the hand-calculated value of the buyer's cash flows (R-10) | Hand calculation |
| `OASLatticeAmortizingTest` | #47's amortizing bond (5% on 100, 50 repaid on 15 January 2026, callable at 101 on 15 July 2026), on a flat 6% and a flat 2% curve, at zero volatility and zero OAS, settled on 15 July 2025 and 15 March 2026. The dirty prices are #47's figures, 99.0501…, 102.7105…, 50.0119… and 51.4078…, to 1e-10, and agree with the z-spread present value at zero spread (R-16) | #47's hand calculations |
| … the walk | At zero volatility, each to the hand figure and to the z-spread present value: a call on a principal payment's date redeems the notional before it (#47's figure); a partial call scales the continuation; a certain redemption (a pre-refunding) under `ALL_NEVER` is redeemed on its date; a put at 102 and a call at 98 on one date give the call (98 plus the coupon), in either list order; a call between coupon dates pays its price plus the accrued interest, and its date is a level. The average life and the maximum life, with and without a call exercised | By hand, and the present value |
| `OASLatticeRefusalTest` | A lattice that starts before the settlement date, or ends before the last cash flow, is refused (R-11). A price from an OAS of −2.5 on a semiannual lattice whose rates are near 5% is refused, naming the OAS (R-13a). A lattice's dates do not change when the list it was built from changes, and the list it returns cannot be changed (R-01) | |
| `OASLatticeProbabilityTest` | A test subclass of `RateLattice` with branch probabilities 0.3 and 0.7 is calibrated so that its state prices reprice the curve, and a three-year bond callable at par after one year, at zero OAS, is worth the value worked by hand on that tree, which differs from its value with ½. An option-free bond would not show it: any calibrated tree reprices it (R-03) | Hand calculation |
| `PrincipalScheduledOrderTest` (#50) | `assertPathAgrees` read `remainingNotionalPath`, which is removed. It now checks that the OAS present value on a flat 0% curve at zero volatility, which is undiscounted, is the undiscounted present value the test already uses, for each of #50's schedules, so the walk applies the principal in scheduled order | #50's figures |

`RateLatticeTest`'s figures, from a three-year annual tree, keep their values: the first three levels calibrate the same way before and after. `OptionFreeOASAnalysisTest` keeps its figures.

## 9. Results that change (R-19)

`RELEASES.md` records:
- the OAS through the lattice runs, values only the buyer's cash flows from the settlement date, and tests exercise as the present value does;
- `RateLattice`'s rates at steps other than one year, and from its fourth level on, are BDT's, calibrated to the curve from the root's date, and may be negative; its own solver settings;
- `getNumberOfNodes()`, `getBranchProbability` and `getStatePrice`, and the new meaning of `getSpotDiscount()`;
- `LatticeCalibrationException`, and the arguments `RateLattice` refuses;
- `Compounding.allowsRate` and `InterestRateBasis.allowsRate`, `RateLattice`'s protected constructor with branch probabilities, and `AbstractLattice`'s copied level dates;
- an OAS outside the basis's domain refused (R-13a);
- `remainingEvaluationsForModel`'s certain redemptions and order;
- lattices refused by the OAS calculations;
- `CashflowCalculations.remainingNotionalPath` removed (package-private, so not public API).

## 10. The generic analytics of a bond whose options do not depend on rates (R-20 to R-25, #59)

Since #52 the generic analytics of `AbstractBond` value a bond on the lattice when `hasOptions()` is true, so a bond holding any option needs a volatility in the scenario, even when its convention never lets a value decide an exercise: `OptionConventions.ALL_NEVER` (`US_TREASURY`), an `ALWAYS` call, or a pre-refunding alone. Once the convention is applied, such a bond's cash flows are fixed. The present value with options applies the same exercise rules on the curve (F-006 design section 2) as the lattice applies at each node (R-14), with the two exceptions of R-23 and R-25: an American partial call under `ALWAYS_PROPORTIONAL`, which the lattice exercises at each of its dates and the present value at its earliest (under `ALWAYS_FULL` the share is 1, and both walks redeem the bond at the earliest date), and the redemption date after a partial call of the whole notional.

### 10.1 Which options depend on rates (R-20)

Both walks decide an exercise by `option.isCertain() || option.isExercised(value, strategy, …)` (`CashflowPresentValueCalculations`, `CashflowOASCalculations`' walk), on the evaluations of options that are remaining at the trade date: not defeased, and not past their last notice date (`isRemaining`). For the library's types, `isExercised` reads the value only under an `OPTIMAL` policy:

| Option | `NEVER` | `ALWAYS` | `OPTIMAL` |
|--------|---------|----------|-----------|
| `EmbeddedFullCallOption` | false | true | value > price × notional share |
| `EmbeddedPartialCallOption` | false | true | value > price × notional share |
| `EmbeddedPutOption` (its `isExercised` is final) | false | true | value < price × notional share |
| `EmbeddedPrerefunding`, `EmbeddedMandatoryTender` (final full calls, certain, never defeased: their constructors pass `false`) | exercised on their date: `isCertain()` comes first | | |

A defeased call, partial call or put is not remaining, so neither walk evaluates it. The partial portion of a strategy (`NONE`, `PROPORTIONAL`, `FULL`) sets the cash flow on exercise, not whether it is exercised, so `OPTIMAL_PROPORTIONAL` and `OPTIMAL_FULL` depend on rates, and `ALWAYS_PROPORTIONAL` and `ALWAYS_FULL` do not. A strategy's policy is one of the three of `ExercisePolicy`, so the table covers every `ExerciseStrategy`.

`EmbeddedOption` gains:

```java
/// Whether the option's exercise under a strategy depends on the value of the bond, and so on rates (F-007 R-20).
public boolean isExerciseRateDependent(final ExerciseStrategy strategy) {
    Objects.requireNonNull(strategy, "strategy");
    return !isCertain() && !isDefeased();
}
```

The overrides, with the same null check:
- `EmbeddedPutOption`: `!isCertain() && !isDefeased() && strategy.isOptimal()`. Its `isExercised` is final, so this holds for any subclass.
- `EmbeddedFullCallOption` and `EmbeddedPartialCallOption`: the same, but only for the class itself; for a subclass, the default (D-7), since a subclass may override `isExercised`. The full call's two final subclasses, `EmbeddedPrerefunding` and `EmbeddedMandatoryTender`, are certain, so the default gives them false:

```java
final boolean dependent = super.isExerciseRateDependent(strategy);
return getClass() == EmbeddedFullCallOption.class ? dependent && strategy.isOptimal() : dependent;
```

A caller's subclass that knows its exercise does not read its value under some policy overrides `isExerciseRateDependent` to say so. The Javadoc of `isExercised` says that an override of it that reads the value or the scenario must keep `isExerciseRateDependent` true for the policies under which it does.

`EmbeddedOption` also gains `isConsideredBy(OptionConvention convention, List<EmbeddedOption> options)`: `isCertain() || convention.includeOption(this, options)`. `remainingEvaluations`, `remainingEvaluationsForModel` and `OptionConvention.includedOptions` call it in place of their own copies of that test, so the two walks and the bond (10.2) read one filter.

### 10.2 The bond (R-21)

`Bond` gains a default method, so that a caller's own implementation of `Bond` does not break (D-6):

```java
default boolean hasRateDependentOptions() {
    final OptionConvention convention = getOptionConvention();
    final List<EmbeddedOption> options = getOptions();
    return options.stream().anyMatch(option -> !option.isDefeased() && option.isConsideredBy(convention, options)
            && option.isExerciseRateDependent(convention.getStrategyForOption(option)));
}
```

It considers the options the walks would at any trade date, a superset of those a walk evaluates at a given one (R-21): no rate-dependent option a walk exercises is left out. Under `ALWAYS`, `CustomOptionConvention.includeOption` includes only the first option of each type that is not certain, and the walks evaluate only it, so a later one is not counted; both pass the full option list, so a defeased first option of a type keeps the later ones out of both.

### 10.3 The branches (R-22, R-23)

In `AbstractBond`, the ten branches that read `hasOptions()` (#52) read `hasRateDependentOptions()`. Their arms are otherwise unchanged, but for `oasAnalysisFromQuote`'s:
- **The `OASQuote` arm without rate-dependent options**, which priced from the z-spread and solved the spread back from that price, takes the z-spread analysis at the quoted spread, `priceAnalysisFromZSpread(oasQuote.asZSpreadQuote(), scenario)`, with the quote's volatility symbol. Its OAS is then the quoted spread exactly, where the solve gave it to 1e-5.
- **The `ZSpreadQuote` arm**, which went to the lattice for every bond, branches too (D-8). With rate-dependent options it is as before. Without them it takes `priceAnalysisFromZSpread(zSpreadQuote, scenario)`, with the quote's market's volatility symbol.

Both go through a private `optionFreeOASAnalysis(ZSpreadAnalysis analysis, Symbol<FactorPath<Double>> volatility, Scenario scenario)`. It reads the volatility with `scenario.getFactor`, null when the scenario has none, and builds `new OASAnalysis(analysis, volatility, maxLife)` with `maxLife`, the larger of 0 and `analysis.getZeroCurve().getDayCount().yearFraction(analysis.getSettleDate(), analysis.getPriceToDate())` (R-23; settled after the redemption date, 30/360 would count back): on the curve's day count, to the date the z-spread analysis redeems the bond, the call date for a bond called under `ALWAYS`. `priceAnalysisFromZSpread` does not refuse a settlement on or after the last cash flow; the solve did (#54), so such an analysis now returns the z-spread analysis's zero value.

The Javadoc that names the choice between the lattice and the curve follows it: `Bond.hasOptions()` and the new `hasRateDependentOptions()`; `Bond.zSpreadFromQuote`, `oasFromQuote` and `oasAnalysisFromQuote` (the last for both quotes); and the `OASAnalysis(ZSpreadAnalysis, …)` constructor, for bonds with no options whose exercise depends on rates.

### 10.4 Tests

`RateIndependentOptionsBondTest`, in `instrument`, on Fabozzi's bond as #52's `OptionPathBondTest` builds it: 6.5% annual coupons on 100 from 15 January 2026 to 15 January 2030, 30/360, on the zero curve bootstrapped from par yields of 3.5%, 4.2%, 4.7% and 5.2%, compounded annually on 30/360, traded on 14 January 2026 and settled on 15 January with no accrued interest. Its yield basis is Actual/360, so that the curve's day count and the yield basis's differ: 1,461 days to maturity give 4.0583… years on the yield basis and 4 on the curve. The scenario holds the curve and no volatility.

| Test | What it shows | Expected figures from |
|------|---------------|-----------------------|
| `isExerciseRateDependent` | For a full call, a partial call and a put, each of the seven strategies: true exactly when the policy is `OPTIMAL`. A pre-refunding and a mandatory tender: false under every strategy. A defeased call: false. A test subclass of `EmbeddedOption`, and one of `EmbeddedFullCallOption`: true under every strategy, and false when certain or defeased. A null strategy is refused, naming it | The table of 10.1 |
| `hasRateDependentOptions` | The bond callable at 100 at years 1 to 3: true under `ALL_OPTIMAL` and `ONLY_OPTIMAL_CALLS`; false under `ALL_NEVER`, `ALL_ALWAYS` and `FIRST_CALL`. A put under `ONLY_OPTIMAL_CALLS`, which excludes it: false. A pre-refunding alone under `ALL_OPTIMAL`: false; with an undefeased call: true. A defeased call under `ALL_OPTIMAL`: false. A test convention that includes an `OPTIMAL` call through `includeOption` and overrides `includedOptions` to return none: true. A bond with no options: false. `hasOptions()` is true for each bond that holds an option | R-20, R-21 |
| Never called (`ALL_NEVER`) | Each of the eleven analytics of R-22 succeeds with no volatility in the scenario. The present value at a zero spread is 104.6430977313102204750173021899835804268, and at 35 bp the present value and price from the `OASQuote` 103.3818143216127239863301796568470256297. The yield and z-spread of the `OASQuote` are those of that price, through `yieldFromPrice` and `zSpreadFromPrice`. The OAS of a z-spread quote is the z-spread quoted, exactly, and its analysis's price is that z-spread's. The OAS analysis of the `OASQuote` gives the quoted OAS exactly and the maximum life 4 (the curve's 30/360, not the yield basis's 4.0583…) | Python `decimal`, 60 digits: Σ 6.5 (1 + z_n + s)^{−n} + 100 (1 + z_4 + s)^{−4} on the bootstrapped zeros z_n |
| Called at year 1 (`FIRST_CALL`) | As above: the present value at a zero spread is 106.5 / 1.035 = 102.8985507246376811594202898550724637681, and at 35 bp 106.5 / 1.0385 = 102.5517573423206547905633124699085219066. The OAS analysis's maximum life is 1, to the call date | By hand |
| No cash flow left | Under `ALL_NEVER`, settled on the maturity date: `oasAnalysisFromQuote` of an `OASQuote` and of a `ZSpreadQuote` returns a zero present value and price (R-23) | By definition: no cash flow is scheduled after the settlement date (`CashflowSchedule.remaining`) |
| Lattice kept | Under `ALL_OPTIMAL` the bond still takes the lattice: with no volatility in the scenario each analytic throws `Scenario.requireFactor`'s `MissingFactorException`, which carries the volatility's symbol (`getFactorKey()`, a `NoSuchElementException` until #56); #52's `OptionPathBondTest` passes unchanged | R-22 |
| Methods named for OAS | Under `ALL_NEVER`, at 10% volatility, `presentValueFromOAS` and `priceAnalysisFromOAS` at 35 bp value on the lattice: 103.3816368247004049983630787375529483599, the option-free figure of `OASLatticeCallableTest`, which differs from the curve's 103.3818143216… (R-25). `oasFromPrice` of that figure is 35 bp. Each throws without the volatility | #24's hand figure |
| Option-free bond, `ZSpreadQuote` | A bond with no options: `oasAnalysisFromQuote` of a `ZSpreadQuote` needs no volatility, and its OAS is the z-spread quoted | R-22, D-8 |

Tolerances: 1e-10 per 100 against the curve's hand figures, where no lattice enters (a few powers and sums of doubles, as section 7 has it for zero volatility); 1e-8 against #24's lattice figure; exact (0) for a spread the analysis carries from its quote; and for a yield or spread solved from a price, its solver's 1e-5, as `OptionPathBondTest` has it.

### 10.5 Results that change (R-25)

`RELEASES.md` records, against the code before T-0052, since no release has been made:
- `Bond.hasRateDependentOptions()`, `EmbeddedOption.isExerciseRateDependent` and `EmbeddedOption.isConsideredBy`, new;
- that a bond whose options do not depend on rates takes the curve through the analytics of R-22 and needs no volatility, so that an `OASQuote` on it is read as a z-spread, which differs from the lattice's OAS value at a nonzero spread (103.3818 against 103.3816 for Fabozzi's bond never called, at 35 bp), and that an American partial call under `ALWAYS_PROPORTIONAL` is valued as the present value exercises it, once;
- that `oasAnalysisFromQuote` of a `ZSpreadQuote` gives the quoted z-spread as the OAS for such a bond and for a bond without options, where it solved on the lattice;
- that the OAS analysis on the curve gives the spread quoted, not one solved back to 1e-5, its maximum life on the curve's day count to the redemption date (0 when settled after it), not on the yield basis's to maturity, and a zero value when no cash flow remains, where it refused.

T-0052's entry under `## Unreleased` is amended to match: its analytics take the OAS path, its `oasFromQuote` of a `ZSpreadQuote` solves on the lattice, and its scenario needs a volatility for a bond with options whose exercise depends on rates (T-0059), not "whatever its option convention".
