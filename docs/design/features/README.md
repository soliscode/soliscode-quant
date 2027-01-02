# Features

The code imported on 2026-11-03 is described by the system documents ([constitution](../system/constitution.md), [architecture](../system/architecture.md)), not by features. The design review of 2026-11-03 named five features (#23); each is designed in its task, which writes its folder. A sixth, F-006, came from #29, which built an earlier version of it; #43 redesigned and built it. F-001's folder is written (#34), and F-001 is Partly built: the solver contract (#69), and the compiled cash flows and the primitive path (#70); F-002's folder is written (#35), and F-002 is Partly built: two fixes to the code it builds on (#91), what the engine and the markets gain for it (#92), and the terms and the cash-flow generator for fixed, zero-coupon and interest-at-maturity legs (#93), the one bond class made from them (#94), floating-rate notes (#95), amortizing and sinking-fund bonds (#96), perpetual and fixed-to-float bonds (#97), inflation-linked bonds (#98), interest-rate swaps (#99), and the check of goal 3 with the guide to adding an instrument (#100); F-003 to F-005 have no folder yet; F-006's is written, and F-006 is Built (#43). A seventh, F-007, came from #24, which designed and built it. An eighth, F-008, comes from #62.

| Feature | Folder | Label | Task | Goals (constitution section 3) |
|---------|--------|-------|------|------|
| F-001, the pricing engine | [`001-pricing-engine/`](001-pricing-engine/) | `quant::F-001` | #34 | 1, 2, 3, 4 |
| F-002, instruments built from parts | [`002-instrument-composition/`](002-instrument-composition/) | `quant::F-002` | #35 | 3, 4 |
| F-003, curves and the zero-OAS fit | `003-curves-and-zero-oas-fit/` | `quant::F-003` | #36 | 1, 2, 5 |
| F-004, option models | `004-option-models/` | `quant::F-004` | #37 | 1, 2 |
| F-005, portfolio analytics | `005-portfolio/` | `quant::F-005` | #38 | 4 |
| F-006, market yield conventions | [`006-market-yield-conventions/`](006-market-yield-conventions/) | `quant::F-006` | #43 (Built; first built in #29) | section 6 |
| F-007, the OAS rate lattice | [`007-oas-rate-lattice/`](007-oas-rate-lattice/) | `quant::F-007` | #24 (Built); R-20 to R-25 Built (#59) | 1, section 6 |
| F-008, holiday calendars | [`008-holiday-calendars/`](008-holiday-calendars/) | `quant::F-008` | #62 (Built: #63, #64, #65, #66), #101 (Built) | section 4.2 |

The architectural decisions they build on are in [architecture.md](../system/architecture.md) section 6.

A task that adds or changes behaviour worth its own design starts a feature folder, `NNN-<kebab-name>/`, numbered from `001`, with two files:

- **`requirements.md`**: what the feature must do and why. Each rule is numbered `R-01`, `R-02`, and so on, and is one a test could check. It names its sources: the published convention, the paper, or the user's decision. A rule that changes later keeps its number, and the text says what changed and when.
- **`design.md`**: how the code meets the requirements. The types and where they live (module and package), the public API, the algorithm, with its precision, tolerances and convergence, the edge cases and what the caller sees for each, and the tests, with where their expected figures come from. Each part is marked Built, Partly built or Designed.

The feature's design is reviewed before its code (the `soliscode:codex-review` skill, "Design"). Its task's issue links the folder, and the folder never holds a to-do list.

**Labels.** Feature F-NNN has the GitHub label `quant::F-NNN`, this repository's own (the user's decision, #23). Every task that designs or builds a feature carries its label. A new feature takes the next number, and its label is made in the project with the feature's name as its description (`gh label create quant::F-NNN --description "Feature NNN: <name>" --color 6699cc`, the colour of the others).

Each feature's requirements say which goals of constitution section 3 it serves and give its testable "strong means" criteria, and meet the requirements of constitution section 6.
