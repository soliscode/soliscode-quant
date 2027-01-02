# F-002: the sources of the conventions

What each convention in [requirements.md](requirements.md) and [design.md](design.md) rests on, collected on 2026-12-28 for #35, with addresses, quotations and worked figures. Four parts:
- **A**, structures: inflation-linked bonds, floating-rate notes, swaps, perpetual and sinking-fund bonds, ex-coupon interest;
- **B**, the Americas, and the United States types that F-006 does not cover;
- **C**, Europe and the international bond market;
- **D**, Asia-Pacific, Africa and the Gulf.

Each part says how it marks what was read in a primary source, what was read in a secondary one, what was seen only in a search extract, and what was not found. **Only what is marked read or verified may be cited in code.** An extract or an UNVERIFIED item is a lead: the catalogue treats it as having no source (R-44). Where a site refused automated reading, a person reads it before the convention is built. The Australian debt office's page on indexed bonds was read from the Internet Archive's copy of 2024 (part A, 1.9), so its figures are checked against the live page too.

The US conventions of F-006 are in [its sources](../006-market-yield-conventions/sources.md). For fixed-to-floating notes and preferred shares no source is listed: their terms are set by each issue.

---

## Part A. Structures

All sources read 2026-12-28 unless marked. Status words:
- **VERIFIED**: read in the source cited.
- **EXTRACT**: seen only in a search engine's extract; the page itself was not read (blocked or not opened). Treat as a lead, not as evidence.
- **SECONDARY**: textbook, vendor or teaching material.
- **UNVERIFIED**: not found in any source read.
- **recomputed**: the published example was reproduced independently from the formula given here.

Notation: `^` power, `Π` product, `Σ` sum, `[ ]` grouping. "Ref(d)" is a reference index for day d, "IR" the index ratio.

---

### 0. What breaks a simple parameterised model (read this first)

1. **The reference index is not always "3-month lag, linear from the 1st".** Japan interpolates from the 10th to the 10th. Sweden interpolates on a 30-day month. Old UK linkers (8-month lag) use one month's RPI with no interpolation. Australia uses a quarterly index and a two-quarter average. Brazil and Chile accrue geometrically. The interpolation is a strategy, not a `lagMonths` number.
2. **Rounding differs, and it is per stage.** US, Germany, Italy: truncate to 6 decimals, then round to 5. UK (3-month): round to nearest 5, no truncation. Canada: carry to 6, round to 5. Japan: index to 3 decimals, ratio to 5. Sweden: ratio not rounded, nominal coupon rounded. Brazil: a table mixing truncation and rounding.
3. **The floor has three shapes.** Principal only (US, DE, SE, JP from 2013); none (UK, Canada, JGBi before 2013, Swedish loan 3102); principal and every coupon with a ratcheting base (BTP Italia). In the US the final coupon is *not* floored although the principal beside it is.
4. **BTP Italia pays the inflation uplift out every six months** and redeems at nominal. Its base resets each period, and after deflation stays at the highest base used. A single base index per bond cannot describe it.
5. **The quoted price is not always real.** UK 8-month and Australian prices are nominal. UK 8-month yields also need an assumed inflation rate (3%).
6. **A UK 3-month linker becomes a nominal bond** once the RPI fixing its redemption is published: the price/yield formula changes to a nominal yield.
7. **TIPS (and all Appendix B notes) discount the first partial period with simple interest**, not v^(r/s). UK, Sweden and Mexico compound it.
8. **Udibonos (UDI) and Chilean UF bonds use a unit of account**, not a ratio to a base index of the bond.
9. **Ex-dividend: settlement ON the ex-dividend date is still cum dividend** in the DMO's formula.
10. **RFR observation shift: which days weight, and which days accrue, are separate choices.** Lookback, shift, lockout and payment delay combine, and the last period can differ (payment delay plus rate cut-off).
11. **Floors on floaters sit in at least four places**: daily rate; daily rate + spread (US Treasury FRN); period rate; whole coupon (ARRC).
12. **The EUR swap's floating tenor depends on maturity** (3M for 1 year, 6M beyond, for the ICE Swap Rate), so "the EUR convention" is not one record.
13. **With a payment lag, the par rate's discount factor is at the payment date**, not the period end.
14. **The DMO's undated-gilt rule changed between editions** (whether yield above/below coupon selects the redemption date).

---

### 1. Inflation-linked bonds

#### Summary

| Bond | Index | Lag, interpolation | Rounding | Floor | Quotation | Status |
|---|---|---|---|---|---|---|
| US TIPS | CPI-U NSA | 3m, daily linear | trunc 6 → round 5 | principal only | real | VERIFIED |
| UK, from 2005 | RPI | 3m, daily linear | round 5 | none | real | VERIFIED |
| UK, older | RPI | 8m, none | per gilt (4 dp down, or 6 dp) | none stated | nominal | VERIFIED |
| Germany | euro HICP ex tobacco | 3m, daily linear | trunc 6 → round 5 | principal only | real (EXTRACT) | VERIFIED |
| France OATi / OAT€i | French CPI ex tobacco / euro HICP ex tobacco | 3m, daily linear (EXTRACT) | trunc 6 → round 5 (EXTRACT) | principal at par (VERIFIED) | UNVERIFIED | mixed |
| Italy BTP€i | euro HICP ex tobacco | UNVERIFIED | UNVERIFIED | principal at par (VERIFIED in outline, French report) | UNVERIFIED | mixed |
| Italy BTP Italia | FOI ex tobacco | 3m, daily linear | trunc 6 → round 5 | principal and coupon, ratchet | real, own accrual | VERIFIED |
| Canada RRB | CPI | 3m, daily linear | carry 6 → round 5 | none | UNVERIFIED | VERIFIED terms |
| Australia TIB | CPI (quarterly) | two-quarter average | p 2 dp, price 3 dp | UNVERIFIED | nominal | VERIFIED |
| Japan JGBi | CPI ex fresh food | 3m, 10th to 10th | index 3, ratio 5 | principal, issues from 2013 | UNVERIFIED | VERIFIED |
| Sweden | CPI | 3m, 30-day month | ratio unrounded | principal, except loan 3102 | real yield | VERIFIED |
| Brazil NTN-B | IPCA | 15th to 15th, geometric, projected | table | UNVERIFIED | % of VNA, full | VERIFIED |
| Mexico Udibono | UDI | unit of account | see 1.12 | UNVERIFIED | clean, in UDI | VERIFIED |
| Chile UF | CPI | previous month, geometric, 10th to 9th | 2 dp | UNVERIFIED | UNVERIFIED | UF VERIFIED, bond not |
| Colombia UVR | CPI | EXTRACT only | UNVERIFIED | UNVERIFIED | UNVERIFIED | UNVERIFIED |
| Israel | CPI | UNVERIFIED | UNVERIFIED | UNVERIFIED | UNVERIFIED | UNVERIFIED |

#### 1.1 US TIPS — VERIFIED

- **Source:** 31 CFR Part 356, Appendix B, and §356.30(b). US Department of the Treasury, in the eCFR. https://www.ecfr.gov/current/title-31/subtitle-B/chapter-II/subchapter-A/part-356/appendix-Appendix%20B%20to%20Part%20356 ; also https://www.law.cornell.edu/cfr/text/31/appendix-B_to_part_356

**Index.** Non-seasonally-adjusted CPI-U.

    RefCPI(Date) = RefCPI_M + [(t − 1)/D] × [RefCPI_{M+1} − RefCPI_M]
    IR(Date)     = RefCPI(Date) / RefCPI(IssueDate)

- D: days in the month of Date. t: calendar day of Date.
- RefCPI_M: Ref CPI for the first day of Date's month = CPI for the third preceding month. RefCPI_{M+1}: the same for the next month.
- Base: the issue date, but "when the dated date is different from the original issue date, the denominator is the Ref CPI applicable for the dated date."
- **Erratum in the source:** one definition in section III prints a minus before [(t−1)/D]. The formula in section I.B and every example use plus.
- Rounding: "we truncate calculations with regard to the Ref CPI and the Index Ratio for a specific date to six decimal places, and round to five decimal places."
- Revisions: the CPI first published is used. After a rebasing, the original base is used for as long as it is published.
- CPI not published in time: CPI_M = CPI_{M−1} × [CPI_{M−1}/CPI_{M−13}]^(1/12); generally CPI_M = CPI_{M−N} × [CPI_{M−N}/CPI_{M−N−12}]^(N/12). The figure so computed is kept.

*Example (recomputed).* CPI Jan 1996 154.40, Feb 154.90; D = 30.

| Date | raw | truncated | Ref CPI |
|---|---|---|---|
| 15 Apr 1996 | 154.633333333 | 154.633333 | 154.63333 |
| 16 Apr 1996 | 154.65 | 154.650000 | 154.65000 |

IR on 16 April for issue on 15 April = 154.65000/154.63333 = 1.000107803 → 1.000107 → **1.00011**.

**Coupon.** Half the annual rate × inflation-adjusted principal on the payment date, whatever the number of days.
*Example:* 3 7/8% note issued 15 Jan 1999, Ref CPI 164 → 166.2, $100,000 par: adjusted principal $101,341; interest 101,341 × .019375 = **$1,963.48**. (The adjusted principal is rounded to the dollar first; unrounded it gives 1,963.49.)

**Price from real yield.**

    P    = [C/2 + (C/2)·a + 100·v^n] / [1 + (r/s)(i/2)]  −  [(s − r)/s]·(C/2)
    v    = 1/(1 + i/2)
    a    = (1 − v^n)/(i/2)          (= n when i = 0)
    Padj = P × IR
    A    = [(s − r)/s]·(C/2)
    Aadj = A × IR
    SA   = Padj + Aadj

- P: real clean price per 100. C: annual real coupon per 100. i: annual real yield, semiannual. n: full semiannual periods from issue to maturity, less 1 if the issue date is a coupon date. r: days from settlement to next coupon. s: days in the current semiannual period. A: real accrued. SA: settlement amount per 100.
- P, Padj, A and Aadj are rounded to 6 decimals in the examples.
- **The stub is simple interest**: the divisor is 1 + (r/s)(i/2). Compounding it in example B would give 99.801134 in place of 99.797017.

*Example A (recomputed).* C = 3.875, i = .03898, n = 19, r = s = 181, IR = 1: v^n = .692984572, a = 15.752459107, **P = 99.811030**, SA = 99.811030.

*Example B, reopening (recomputed).* 3 5/8%, issued 15 Jan 1998, reopened 15 Oct 1998; i = .0365, n = 18, r = 92, s = 184; IR = 163.29032/161.55484 = 1.01074; v^n = .722138438, a = 15.225291068. P = 100.703267 − .906250 = **99.797017**; Padj = **100.868837**; A = .906250; Aadj = **.915983**; SA = **101.784820**.

**Floor, §356.30(b).** If the inflation-adjusted principal at maturity is below par, an additional amount makes it up to par. And: "Regardless of whether or not we pay an additional amount, we will base the final interest payment on the inflation-adjusted principal at maturity." So the floor covers principal only. For a stripped security it goes to the principal component's holder.

**Payment date.** A non-business day moves to the next business day, with no extra interest.

#### 1.2 UK index-linked gilts, 3-month lag (first issued from April 2005) — VERIFIED

- **Source:** *Formulae for Calculating Gilt Prices from Yields*, 4th edition, 18 December 2024. UK Debt Management Office. https://www.dmo.gov.uk/media/334d05fo/yldeqns_v4.pdf

**Index.** RPI.

    RefRPI(d) = RefRPI_M + [(t − 1)/D] × [RefRPI_{M+1} − RefRPI_M]      rounded to nearest 5 dp
    IR(d)     = RefRPI(d) / RefRPI(first issue date)                    rounded to nearest 5 dp

- RefRPI_M is the RPI of the third month before. There is no truncation step.
- *Example (recomputed):* 20 July 2001: 173.1 + (19/31)(174.2 − 173.1) = **173.77419**.

**Price from real yield** (real dirty price per £100, n ≥ 1):

    P = w^(r/s) × [ d1 + d2·w + (c·w²/(2(1 − w)))·(1 − w^(n−1)) + 100·w^n ]
    P = w^(r/s) × [ d1 + 100 ]                                             (n = 0)
    w = 1/(1 + ρ/2)

- ρ: real yield, semiannual. c: annual real coupon. d1, d2: real cash flows on the next and next-but-one quasi-coupon dates (d1 = 0 in the ex-dividend period). r: days settlement to next quasi-coupon date (r = s when settling on one). s: days in that full period. n: full periods from the next quasi-coupon date to redemption.

**After the RPI fixing the redemption is published**, one nominal flow remains and the yield is nominal:

    P(real) = [1/IR(settlement)] × v^(r/s) × (D_last + R),   v = 1/(1 + y/2)

**Amounts.** Inflation-adjusted clean = real clean × IR, unrounded. Accrued = real accrued × IR. Coupon = (c/2) × IR(payment date), nearest 6 dp per £100. Redemption = 100 × IR, nearest 6 dp.

**No floor:** "in the UK no deflation floor will be applied when calculating the redemption payment".

No numerical price example is published in the paper.

#### 1.3 UK index-linked gilts, 8-month lag — VERIFIED (formulas checked against the page images)

- **Source:** the same paper, pages 6 to 8. First edition: https://www.dmo.gov.uk/media/gxraurqc/yldeqns_v1.pdf

**Accrued interest** (section 3, (1)(i), "All gilts excluding index-linked gilts with a 3-month indexation lag", read 2026-12-31): (t/s) × d1, or (t/s − 1) × d1 after the ex-dividend date, with d1 the "Next dividend per £100 nominal of the gilt, as published". So it is on the coupon's own index, not settlement's.

**Index.** One month's RPI, no interpolation. Base RPI: "relating to the month eight months prior to the month of first issue of the gilt" (first issued in November → March's RPI). Coupon = (c/2) × RPI(8 months before the payment month)/RPI_B. Each gilt has its own rounding: 4⅛% IL 2030 down to 4 dp, others nearest 6 dp.

**Price: nominal, dirty, per £100.** Two or more flows left:

    P = [ d1 + d2·(u·w) + (a·c·w²/(2(1 − w)))·(1 − w^(n−1)) ]·(u·w)^(r/s)  +  100·a·u^(r/s)·w^(r/s + n)      n ≥ 1

    w = 1/(1 + ρ/2)
    u = (1/(1 + π))^(1/2) = (1/1.03)^(1/2)
    a = (RPI_L/RPI_B)·u^(2k/12)

- ρ: real yield. **π: assumed annual inflation = 0.03.** d1, d2: *nominal* flows on the next two quasi-coupon dates. RPI_L: latest published RPI. k: months from the RPI that defines the next dividend to the latest published one (January and April → k = 3).

One flow left, its RPI not published before the penultimate ex-dividend date:

    P = (100 + c/2)·(a/u)·(u·w)^(r/s + α)

- α = 1 when settling in the penultimate ex-dividend period; 0 on or after the penultimate quasi-coupon date.

All flows known (y is then a nominal yield, v = 1/(1 + y/2)):

    P = v^(r/s + α)·(d_last + R)      or      P = (d_pen + (d_last + R)·v)·v^(r/s)

Estimates for later flows: d_{i+1} = (c/2)(a/u^i), R = 100·a/u^n, unrounded.

**Inconsistency in the paper:** for one flow with α = 0 the formula above has a/u, but the estimate R = 100·a/u^n has n = 0 there, and so a. Both cannot hold, and they differ by 1/u (1.49%). The library follows the estimate.

Revised RPI: first publication for dividends and accrued; the revised figure for RPI_L in the price/yield formula.

Floor: none is mentioned for these gilts. The "no deflation floor" sentence was read in the 3-month context.

#### 1.4 Germany, Bund/ei and Bobl/ei — VERIFIED

- **Source:** *Terms and conditions of issue, inflation-linked Federal securities*, July 2009 and 2015. Federal Republic of Germany, Finance Agency.
  https://www.deutsche-finanzagentur.de/fileadmin/user_upload/Institutionelle-investoren/emissionsbedingungen/en/Emissionsbedingungen_ILB_2009-07_en.pdf (and the `ILB_2015_en.pdf` file beside it)

    Ref(d, M) = HICP_{M−3} + [(d − 1)/D] × [HICP_{M−2} − HICP_{M−3}]
    IR = Ref(d, M) / base index

- Unrevised euro-area HICP excluding tobacco. The base index is announced in the invitation to bid.
- Rounding, both values: "truncated to the sixth decimal place and then rounded to the nearest fifth decimal place".
- Annual coupon = IR(payment date) × nominal interest. Accrued: Act/Act.
- Floor: "Should the Redemption Amount so calculated be less than the aggregate principal amount, the Redemption Amount shall equal the aggregate principal amount". Coupons are not floored.
- Missing index: HICP_{P−1} × (HICP_{P−1}/HICP_{P−13})^(1/12). A provisional index is used, with no later correction. After a rebasing the series is adjusted so that the coefficient does not change.
- EXTRACT: quotation as a real clean price multiplied by the ratio at settlement; no new issues since 2024.
- Worked example: none found.

#### 1.5 France, OATi and OAT€i — mostly EXTRACT

The sites of Agence France Trésor and Légifrance refused automated reading (403).

- VERIFIED, from the French National Assembly's finance committee report no. 1314, *Rapport d'information* https://www.assemblee-nationale.fr/dyn/16/rapports/cion_fin/l16b1314_rapport-information.pdf : "le remboursement du capital des OAT indexées est garanti à leur valeur nominale". It says the same floor exists for the US, Germany, Spain and Italy, and in Japan for bonds created from 2013. Coupon dates: 25 July or 1 March by line.
- EXTRACT, AFT pages https://www.aft.gouv.fr/en/node/502 (OAT€i) and /539 (OATi): "The daily benchmark is calculated by linear interpolation between the HICP for the month M-3 and the HICP for the month M-2". OATi uses the French CPI excluding tobacco. Base: the reference on the issue date.
- EXTRACT, order of 13 April 2006 (BTAN€i) https://www.legifrance.gouv.fr/jorf/article_jo/JORFARTI000002264600 : rounded to 5 dp after truncation at the 6th.
- UNVERIFIED: accrued rule, price rounding, whether coupons are explicitly unfloored, any worked example.

#### 1.6 Italy, BTP Italia — VERIFIED

- **Sources:** Ministry of Economy and Finance issue decree, November 2022 issue, Art. 4, in Borsa Italiana's notice: https://www.borsaitaliana.it/obbligazioni/btp-italia/btpitaliaxviiitassominimo.pdf ; May 2025 decree: https://www.borsaitaliana.it/obbligazioni/avvisocopy.pdf . The Ministry's calculation sheet (2012), hosted by the University of Ferrara: https://www.unife.it/economia/economia/insegnamenti/matematica-finanziaria-l-z/archivio-materiali-anni-precedenti/materiali-corso-a-a-2016-2017/materiale-didattico/scheda-btp-italia-calcolo

    NI(d, m) = FOI_{m−3} + [(d − 1)/D] × [FOI_{m−2} − FOI_{m−3}]
    CI(d, m) = NI(d, m) / NI(previous coupon date)
    Coupon      = (rate/2) × N × max(CI, 1)
    Revaluation = N × max(CI − 1, 0)          paid with each coupon

- FOI: Italian consumer prices for blue- and white-collar families, excluding tobacco, unrevised. Both NI and CI are "troncato alla sesta cifra decimale e arrotondato alla quinta".
- **The base ratchets:** after a period of deflation the next CI is measured from the highest index used before, not from the last coupon date.
- Redemption at nominal, since uplift has already been paid. A loyalty premium goes to retail holders from issue to maturity (0.4% in 2012).
- Missing index: FOI_{m−1} × (FOI_{m−1}/FOI_{m−13})^(1/12).
- **Where the floor applies** (read 2026-12-31, Art. 4): "Nel caso in cui il Coefficiente di Indicizzazione della data di pagamento di una cedola di un semestre sia inferiore all'unità … il Coefficiente di Indicizzazione è posto uguale a uno". The paragraph on the secondary market takes "il "Coefficiente di Indicizzazione" relativo al giorno di regolamento dello scambio" and gives no floor for it.
- Secondary market, per nominal: accrued interest = (accrued per 100, 5 dp) × CI × nominal/100. Accrued revaluation = **real price** × (CI − 1) × nominal/100: it depends on the traded price.

*Example, index:* FOI Dec 2011 104.0, Jan 2012 104.4, issue 1 Mar 2012. 2 March: NI 104.01290, CI 1.00012. 15 March: NI 104.18065, CI 1.00174.
**Inconsistency in the sheet:** for 20 March it states €1,001.36 on €1,000; the formula gives CI 1.00236, so €1,002.36. Probably a misprint. Don't use it as a test figure.

*Example, inflation* (€1,000, 2% real):

| Date | CI | Coupon | Revaluation | Total |
|---|---|---|---|---|
| 1 Sep 2012 | 1.00673 | 10.07 | 6.73 | 16.80 |
| 1 Mar 2013 | 1.01337 | 10.13 | 13.37 | 23.50 |

*Example, deflation and ratchet:*

| Date | NI | CI | Coupon | Revaluation | Total |
|---|---|---|---|---|---|
| 1 Sep 2012 | 103.6 | .99615 → 1 | 10.00 | 0 | 10.00 |
| 1 Mar 2013 | 105.0 | 1.00962 (base 104.0) | 10.10 | 9.62 | 19.72 |
| 1 Sep 2013 | 104.7 | → 1 | 10.00 | 0 | 10.00 |
| 1 Mar 2014 | 106.1 | 1.01048 (base 105.0) | 10.10 | 10.48 | 20.58 |

*Example, accrued:* to 20 March 2014, 19/184 days, CI 1.00227: 1.03 + 2.27 = **3.30**.

#### 1.7 Italy, BTP€i — formula UNVERIFIED

- VERIFIED, Bank of Italy https://www.bancaditalia.it/compiti/operazioni-mef/btp-indicizzati/index.html ("Interessi BTP indicizzati"): the semiannual interest is the coupon rate × minimum denomination (€1,000) × the indexation coefficient for the coupon payment day. The principal floor: the French report in 1.5.
- The issue decrees read (Gazzetta Ufficiale, 31 Jan and 31 Mar 2026) refer the formula to a framework decree that was not found.
- EXTRACT, SECONDARY: 5 dp rounding; redemption not below nominal. UNVERIFIED: interpolation, truncation, accrued, quotation.

#### 1.8 Canada, Real Return Bonds — VERIFIED (terms)

- **Source:** *Legal Terms and Conditions: Real Return Bonds*, Department of Finance Canada. https://www.canada.ca/en/department-finance/programs/financial-sector-policy/securities/legal-terms-conditions-domestic-debt-securities/real-return-bonds.html (read through a page-reading tool, so check quotes before citing them)
- Index and interpolation as in 1.1, with the Canadian CPI. Carried to 6 dp and rounded to 5. Base: Ref CPI on the issue date.
- Coupon = half the rate × (principal + inflation compensation). Short periods use a 365-day year.
- **No floor:** the final payment includes the inflation compensation "(whether positive or negative)".
- Revised CPI: "the originally published figure will apply". Rebasing by a published conversion factor. A non-business day pays the next business day without interest.
- UNVERIFIED: the market's price/yield formula, worked example.

#### 1.9 Australia, Treasury Indexed Bonds — VERIFIED (floor not)

- **Source:** *Treasury Indexed Bonds*, Australian Office of Financial Management. https://www.aofm.gov.au/securities/treasury-indexed-bonds , read as the Internet Archive's 2024 copy (https://web.archive.org/web/2024/https://www.aofm.gov.au/securities/treasury-indexed-bonds) because the live site timed out.

    P = v^(f/d) × [ g(1 + a_n) + 100·v^n ] × K_t·(1 + p/100)^(−f/d) / 100        cum interest
    P = v^(f/d) × [ g·a_n      + 100·v^n ] × K_t·(1 + p/100)^(−f/d) / 100        ex interest

    v = 1/(1 + i),  i = real yield % / 400,  a_n = (1 − v^n)/i
    p = (100/2)·[CPI_t/CPI_{t−2} − 1]          rounded to 2 dp
    K_t = K_{t−1}·(1 + p/100)

- P: **nominal dirty** price per 100. f: days settlement to next interest date. d: days in the quarter ending on it. g: annual coupon/4. n: full quarters from next interest date to maturity. K_t: nominal value at the next interest date (100 at issue). CPI_t, CPI_{t−2}: a quarterly CPI and the one two quarters before; t ends two quarters before the quarter of the next interest date. p is the average quarterly change over those two quarters.
- Quoted and traded on real yield. P rounded to 3 dp, but not in the final ex-interest period. Record date: eight days before interest.

*Example (recomputed):* 1.25% 21 Aug 2040, yield 0.10%.

| Settlement | f | d | n | CPI | p | K | P |
|---|---|---|---|---|---|---|---|
| 15 Sep 2019, cum | 67 | 92 | 83 | 114.1 → 114.8 | .31 | 107.12 → 107.45 | **132.835** |
| 15 Nov 2019, ex | 6 | 92 | 83 | as above | .31 | 107.45 | **132.794** |

*The chain of K (recomputed 2026-12-31):* the all-groups CPI, September 2014 to June 2019: 106.4, 106.6, 106.8, 107.5, 108.0, 108.4, 108.2, 108.6, 109.4, 110.0, 110.5, 110.7, 111.4, 112.1, 112.6, 113.0, 113.5, 114.1, 114.1, 114.8 (2011-12 = 100). These are recalled, not read: the Bureau of Statistics' pages did not answer. They were checked against the Reserve Bank's table G1, series GCPIAG, https://www.rba.gov.au/statistics/tables/csv/g1-data.csv , which is on September 2025 = 100: one factor, about 1.4399, gives all twenty at 1 decimal. From K = 100 on 21 May 2015, with p and K rounded to 2 decimals, they give 107.12 and 107.45. With K not rounded they give 107.137 and 107.469.

- Maturity: "investors receive the adjusted capital value". **Floor: UNVERIFIED.** AFMA's 2026 comments on the draft memorandum for a new monthly-CPI line say that "it appears that there is no coupon deflation floor", which says nothing on the principal or on the existing lines (https://fxglobalcoderegister.afma.com.au/policy/submissions/2026/r41-26-aofm-tibmi-im-afma-member-comments.pdf). That new line will need a second convention for one issuer.

#### 1.10 Japan, JGBi — VERIFIED

- **Source:** *Reference index and indexation coefficient*, Ministry of Finance. https://www.mof.go.jp/english/policy/jgbs/topics/bond/10year_inflation/coefficient.htm and …/index.htm

Index: CPI excluding fresh food. **Anchor day: the 10th.**

    n = 10 of month m:  Ref = CPI_{m−3}
    n > 10:  Ref = Ref(10 m) + [Ref(10 m+1) − Ref(10 m)] × (n − 10)/(days from 11 m to 10 m+1)
    n < 10:  the same between the 10th of m−1 and the 10th of m
    IR = Ref(d)/Ref(base)

- Ref rounded to 3 dp, IR to 5 dp. (EXTRACT: 3 dp for issues before 2016.)
- Base: Ref on the 10th of the issue month, or of the month six months before the first coupon's month when the first period is under six months. A reopening keeps the original.
- Rebasing: linked through ratios, rounded only at the end. Base year 2025 from 11 September 2026.
- **Floor:** principal, for issues "in and after 2013" only: "Deflation Floor has no effect on interests during the maturing period or at maturity."
- UNVERIFIED: price quotation and accrued.

#### 1.11 Sweden — VERIFIED

- **Sources**, Swedish National Debt Office: *Calculation examples for inflation-linked bonds* (2023) https://www.riksgalden.se/globalassets/dokument_eng/debt/calculation/inflation-linked-bonds-2023.pdf ; and, in the same document library, the general terms and the note on the rescaling factor.

    Ref(d) = CPI_{M−3} + [(day − 1)/30] × [CPI_{M−2} − CPI_{M−3}]       (the 31st counts as the 30th)
    IF     = Ref(d)/base index                                          not rounded
    Price  = IF × Σ real flow_k/(1 + y)^(d/360 + k)                     dirty, per 100
    Accrued = IF × (360 − d)/360 × coupon
    Clean  = Price − Accrued                                            rounded to 3 dp

- Annual coupon, 30E/360, T+2. d: 30E/360 days to the next coupon. The nominal coupon in percent is rounded to 5 dp, the amount to the krona. Quoted on real yield.
- Floor: "All loans except 3102 have deflation protection": principal × max(1, IF). Coupons are not floored.
- Rebasing: factor 3.3592 on the CPI with base 2020.
- If the index is not published 10 banking days before, the higher of two estimates is used.

*Example (recomputed):* loan 3111, 0.125%, base 310.75, matures 1 June 2032; settle 15 March 2023; IF = (395.96 + (14/30)(391.50 − 395.96))/310.75 = 1.267510; y = 0.180%, d = 76, 9 further years. Price **126.239673**, accrued **.124991**, clean **126.115**; SEK 100 million costs **126,239,991**. Coupon 1 June 2022, Ref 359.80: SEK 144,730.
**Inconsistency in the source:** its list of inputs shows 321.74 and 321.97; the calculation uses 395.96 and 391.50.

#### 1.12 Others, in brief

**Brazil, NTN-B — VERIFIED.** *Metodologia de Cálculo* (29 April 2024), National Treasury. https://cdn.tesouro.gov.br/sistemas-internos/apex/producao/sistemas/thot/arquivos/publicacoes/26310_1658601/Metodologia%20de%20Calculo%20-%20290424.pdf

    VNA(settle) = VNA(last 15th) × (1 + projected IPCA)^(pr)      pr = calendar days since the 15th / days between the 15ths
    Quote %     = Σ 100(1.06^0.5 − 1)/(1 + y)^(du/252) + 100/(1 + y)^(du_N/252)
    Price       = Quote/100 × VNA

- VNA: R$1,000 at 15 July 2000, raised by IPCA. du: business days, settlement included, payment excluded. The quote includes accrued.
- **Needs a projected index** for the running month, a market input.
- Rounding: semiannual interest round 6; projection round 2; discounted flows round 10; pro-rata factor trunc 14; accumulated index trunc 16; rate trunc 6; VNA trunc 6; unit price trunc 6; day exponent trunc 14; quote trunc 4; money trunc 2.
- *Example (recomputed):* maturity 15 Aug 2010, settle 21 May 2008, 8.29%, projection .46%: VNA 1,726.926459 → 1,728.461136 (6/31 days); du 61, 190, 314, 439, 564; PVs 2.8998535976, 2.7840057610, 2.6770128972, 2.5733184988, 86.1471473965; quote **97.0813**; price **1,678.012540**.
- Floor: none mentioned, UNVERIFIED.

**Mexico, Udibonos — VERIFIED.** *Descripción técnica*, Banco de México. https://www.banxico.org.mx/elib/mercado-valores-gub/OEBPS/Rsc/anexo0201.pdf (also a copy at https://apps.utel.edu.mx/recursos/files/r161r/w22172w/UDIBONOS_de_desarrollo.pdf)

    P = [ C + C·(1/R − 1/(R(1 + R)^(K−1))) + 100/(1 + R)^(K−1) ] / (1 + R)^(1 − d/182)  −  C·d/182
    C = 100·182·TC/360,   R = r·182/360

- P: clean, in UDI, 5 dp. TC: annual coupon. r: yield. K: coupons left. d: days accrued. Accrued = 100·d·TC/360. 182-day coupons, Act/360.
- Paid in pesos at the UDI value of the settlement or payment day: a unit of account, with no base index.
- *Example (recomputed):* 8% issued 18 Jan 2001, 3,640 days; settle 8 Feb 2001 (d = 21, K = 20), 8.25%: **98.30596** clean; 98.77262 with accrued (recomputed 98.772629).

**Chile, UF — VERIFIED (unit only).** *Unidad de Fomento methodology*, Central Bank of Chile. https://si3.bcentral.cl/estadisticas/Principal1/Metodologias/EMF/UF_EN.pdf

    f    = (1 + ΔCPI_{t−1}/100)^(1/D)
    UF_d = UF_last × f^d          rounded to 2 dp

- D: days from the 10th of month t to the 9th of the next. ΔCPI_{t−1}: the previous month's CPI change. d = 1…D. UF_last: last published UF, 2 dp. No revisions.
- UNVERIFIED: terms and pricing of Chile's UF bonds.

**Colombia, UVR — UNVERIFIED.** The central bank's pages were missing or behind a bot check. EXTRACT: previous calendar month's CPI change; Resolution 13 of 2000.

**Israel, CPI-linked — UNVERIFIED.** No terms found.

---

### 2. Floating-rate notes

#### 2.1 Discount margin

**US Treasury FRN — VERIFIED.** 31 CFR 356 Appendix B, sections I.C and IV (link in 1.1).

New issue:

    P = Σ_{i=1..N} [ 100·(T_i − T_{i−1})/360·max(r + s, 0) ] / Π_{k=1..i} [1 + (T_k − T_{k−1})/360·(r + m)]
        + 100 / Π_{k=1..N} [1 + (T_k − T_{k−1})/360·(r + m)]

Reopening, settling at T0 inside a period that began at T_{−1}:

    AI  = 100·(1/360)·Σ_{j = T−1 … T0−1} max(r_j + s, 0)
    P_D = AI/[1 + (T_1 − T_0)/360·(r + m)] + the sums above
    P_C = P_D − AI

- r: index rate, held flat for every future period. s: spread. m: discount margin. T_i: payment dates. r_j: index on past day j.
- Index: 13-week bill High Rate D converted to simple interest: r = D/(1 − (ΔT/360)·D), 9 dp. Example (91 days): .095% → .095022819%; .105% → .105027876%.
- Quarterly, Act/360, two-business-day lockout, "zero-percent minimum daily interest accrual rate": the floor acts **daily on index plus spread**.

*Examples (recomputed):* periods of 92, 92, 89, 92, 92, 92, 89, 92 days from 31 July 2012.

| | r | s | m | Result |
|---|---|---|---|---|
| A, new | .095022819% | .120% | .120% | P = $100.000000 (A_1 = .054950312, B_1 = 1.000549503) |
| B, new, negative | .095022819% | −.150% | −.150% | coupons 0; B_1 = .999859503; P = 100/.998885730 = **$100.111551** |
| C, reopened 31 Aug 2012 | .105027876% | .120% | .100% | AI = .019432992; P_D = **$100.058173**; P_C = **$100.038740** |

**UK Floating Rate Gilts — VERIFIED** (historical; page image checked). DMO paper, 1st edition, 8 June 1998, page 16. https://www.dmo.gov.uk/media/gxraurqc/yldeqns_v1.pdf

    P = d1/[1 + (m + y)q/36500]
        + 1/[1 + (m + y)q/36500] × { Σ_{k=1..n} [r_k(L + D)/365] / Π_{j=1..k}[1 + r_j(L + y)/36500]
                                      + 100 / Π_{j=1..n}[1 + r_j(L + y)/36500] }

- P: dirty price, 6 dp. y: discount margin, %. L: latest LIBID, %, 5 dp. m: latest q-day LIBID ("set m = L"). D: quoted margin, %. q: days to next coupon. r_k: days in the kth later period. d1: next coupon (already fixed).
- Both sources agree on the form: project flat, discount at index + margin, simple within a period, compounded across periods. The UK form allows a different index for the stub.
- **When a rate left out by the lockout comes in — VERIFIED** (read 2026-12-30). On the day after the payment, not on it. Example C's table 2 has 31 July 2012, the dated date, at the rate of the auction of 23 July, and the auction of 30 July from 1 August. The Treasury's published accruals agree: *FRN Daily Indexes*, https://fiscaldata.treasury.gov/datasets/frn-daily-indexes/ , for the note 91282CMJ7 (dated 31 January 2025, spread 0.098%), has the auction of Monday 28 April 2025 (high rate 4.200%, index 4.245068477%) from 1 May, the day after the payment of 30 April, and that of 28 July (4.235%, 4.280826846%) from 1 August, after the payment of 31 July. Every other change from February to 5 August 2025 is on the day after its auction. Its accrued interest per 100 is 1.075713577 for 31 January to 30 April and 1.121592762 for 30 April to 31 July, each day's rounded to 9 decimals.

#### 2.2 Simple margin — UNVERIFIED

No authoritative source was read. The vendor page found refused reading. Don't implement it from memory without a source.

#### 2.3 Compounded-in-arrears RFR

**Formula — VERIFIED.** ISDA, *Documenting RFR derivatives using different approaches*, 27 April 2021, https://www.isda.org/a/nlzTE ; ARRC conventions matrix (below).

    Rate = [ Π_{i=1..d0} (1 + R_i·n_i/B) − 1 ] × B/d

- d0: business days in the period. R_i: rate for business day i. n_i: calendar days from day i to the next business day (or period end if earlier). d: calendar days in the period. B: 360 (SOFR, €STR) or 365 (SONIA, TONA).
- ISDA: if the period starts on a non-business day, that first calendar day is i = 1 and there are d0 + 1 terms.

| Variant | Rate used | Weight n_i, d |
|---|---|---|
| Plain (OIS) | R_i | calculation period |
| Lookback without shift ("lag") | R_{i−p} | calculation period |
| Observation shift | R of the observation period, both ends moved back p days | **observation period**, for n_i, d0 and d |
| Lockout | R_i, held at the cut-off day's rate for the last s days | calculation period |

- ISDA's defaults are five days. Lockout: "if s is one, there is effectively no lockout"; cash products may count s + 1 for the same thing.
- With a shift the *annualised* rate comes from the observation period, and is applied to the days of the **interest period**. The ARRC lists observation-period days as an alternative.
- A published index can be used only with observation shift: Rate = (Index_end/Index_start − 1) × B/d.

**SOFR FRNs — VERIFIED.** ARRC: *SOFR Floating Rate Notes Conventions Matrix* (Aug 2019) https://www.newyorkfed.org/medialibrary/Microsites/arrc/files/2019/ARRC_SOFR_FRN_Conventions_Matrix.pdf ; *Appendix* (Nov 2019) https://www.newyorkfed.org/medialibrary/Microsites/arrc/files/2019/ARRC_SOFR_FRN_Matrix_Appendix.pdf ; *Comparison Chart* https://www.newyorkfed.org/medialibrary/Microsites/arrc/files/2019/ARRC_FRN_WG_Comparison_Chart.pdf
- Act/360, Modified Following, adjusted; the final period's interest is not adjusted. Rate rounded to the nearest 0.00001 of a point.
- Observation shift example terms: 2 US Government Securities business days. Lookback example: 5.
- Payment delay: pay 2 business days after period end, **but** the last period pays at maturity, with a rate cut-off 2 business days before.
- Margin added after compounding.
- Floor in the sample terms: 0% per interest period, on compounded SOFR plus margin. The matrix lists four places: coupon; period rate; each daily rate; daily rate plus margin (simple average only).
- Early market practice, same document: 2018–19 notes mostly simple average, 1-day lookback, 2-day lockout.

**SONIA FRNs — VERIFIED.** Working Group on Sterling Risk-Free Reference Rates, statement on SONIA conventions. https://www.bankofengland.co.uk/-/media/boe/files/markets/benchmarks/statement-and-summary-of-responses-to-sonia-conventions-discussion-paper.pdf
- Bonds: compounded in arrears, **5-day lag without shift**, 4 dp, margin added after, Act/365.

**€STR FRNs — UNVERIFIED** (lookback, floor, rounding). Only the ECB's index rules were read.

**Floor in swaps — VERIFIED (ISDA):** a daily capped or floored rate is a separate option; the standard OIS compounding option has no daily floor.

**Published compounding examples (all recomputed)**

| Source | Inputs | Published result |
|---|---|---|
| ARRC, *A User's Guide to SOFR* (2019), Table A1 https://www.newyorkfed.org/medialibrary/Microsites/arrc/files/2019/Users_Guide_to_SOFR.pdf | $1m, 7–14 Jan 2019; 2.41, 2.42, 2.45, 2.43, 2.41 (×3 days) %, Act/360 | simple $470.56 (2.4200%); compound balance $1,000,470.63 (recomputed 470.637) |
| NY Fed, SOFR Index https://www.newyorkfed.org/markets/reference-rates/additional-information-about-reference-rates | from 2 Apr 2018: 1.80, 1.83, 1.74, 1.75, 1.75 (×3) % | 1.00005000, 1.00010084, 1.00014917, 1.00019779, 1.00034365 (8 dp; averages 5 dp) |
| Bank of England, compounded SONIA response (2020), Annex 1 https://www.bankofengland.co.uk/-/media/boe/files/paper/2020/supporting-rfr-transition-through-the-provision-of-compounded-sonia-summary-and-response | 6–13 Jan 2020: .7124, .7120, .7124, .7123, .7117 (×3) %; index 101.14238727 → 101.15619931 | (ratio − 1) × 365/7 = .7121% |
| ECB, compounded €STR rules https://ecb.eu/paym/interest_rate_benchmarks/WG_euro_risk-free_rates/shared/pdf/ecb.Compounded_euro_short-term_rate_calculation_rules.en.pdf | index 99.80028570 (11 Feb 2020) → 99.77488944 (28 Feb), 17 days, Act/360 | −.53888% (index 8 dp, rate 5 dp) |
| Osaka Exchange, TONA conventions https://www.jpx.co.jp/english/derivatives/products/interest-rate/3m-tona-futures/TONA%20Conventions%20(Calculation%20Methodology)%20and%20Example%20of%20Schedule.pdf | 15 Sep – 14 Dec 2021, 91 days, 61 daily rates, Act/365 | −.0305% (4 dp) |

#### 2.4 EURIBOR term-rate FRNs — VERIFIED for Italy's CCTeu

- Bank of Italy, *Tassi CCT e CCTeu* https://www.bancaditalia.it/compiti/operazioni-mef/cct-ccteu/index.html : "L'Euribor di riferimento è quello pubblicato alle ore 11:00 di due giorni precedenti la data di godimento delle cedole." So: set in advance, two days before the period starts. The page says "giorni"; it doesn't say TARGET days. For swaps the two TARGET days are explicit (section 3).
- Coupon: 6M EURIBOR plus margin, turned into a semiannual rate on actual days over the commercial (360-day) year, rounded to 3 dp.
- Floor: on the **whole coupon**. Decree in Gazzetta Ufficiale, 6 May 2025 https://www.gazzettaufficiale.it/eli/gu/2025/05/06/103/sg/pdf : a negative result means "la cedola corrispondente sarà posta pari a zero". Same rule in the Ministry's circular of 21 March 2016: https://www.dirittobancario.it/wp-content/uploads/sites/default/files/allegati/circolare_ministero_delleconomia_e_delle_finanze_21_marzo_2016.pdf
- *Example, decree:* the second coupon of the CCTeu with a 1.1% margin is 1.7% for the half-year (accrued rate quoted 3.344% a year).
- UNVERIFIED: a general source (ICMA) for corporate EURIBOR FRNs.

---

### 3. Interest-rate swaps

#### 3.1 Conventions

| | Fixed leg | Floating leg | Spot | Payment lag | Calendar | Adjustment |
|---|---|---|---|---|---|---|
| USD SOFR OIS | annual, Act/360 | annual, Act/360 | T+2 | 2 bd | see note | see note |
| GBP SONIA OIS | annual, Act/365F | annual, Act/365F | **T+0** | **none** | London | ModFol |
| EUR €STR OIS | annual, Act/360 | annual, Act/360 | T+2 (note) | 1 bd | TARGET (note) | ModFol (note) |
| JPY TONA OIS | annual, Act/365F | annual, Act/365F | T+2 | 2 bd | Tokyo | ModFol |
| CHF SARON OIS | annual, Act/360 | annual, Act/360 | T+2 | 2 bd | Zurich | ModFol |
| EUR EURIBOR IRS | annual, 30/360 | semiannual, 6M, Act/360 | T+2 | none | TARGET | ModFol |

"Annual" for tenors over a year; a shorter OIS pays once at maturity (UNVERIFIED as a quoted rule).

**Sources**
- TP ICAP, IRP MTF contract templates (a trading venue's terms), for GBP, JPY, CHF, EUR IRS, and the older USD Fed Funds and EUR EONIA swaps: `https://tpicap.com/coexpartners/sites/g/files/escbpb136/files/2024-05/IRP%20MET%20TEMPLATE%20GBP%20OIS.pdf`, and the same address with `JPY` or `CHF`. SONIA's start: "Market standard is Trade Date". Read again on 2027-01-01 for #99 (GBP, JPY, CHF), on both legs of each: "Calc Period End Dates Adjustment: Modified Following", so interest accrues to the adjusted date; "Rolls on: On the same day of the month as the Termination Date"; "Eff Date Adjustment: None"; payments annual; and "Fixing Dates: 0 [London, Tokyo or Zurich] Business Days prior to each Reset Date". The EUR and USD templates were not at the addresses tried that day.
- **SOFR:** FCA PS25/2, Table 1, https://www.fca.org.uk/publication/policy/ps25-2.pdf (T+2, annual, Act/360 both legs); the ARRC comparison chart (2.3) for the 2-day delay. Note: New York and ModFol were read in the Fed Funds template, not in one for SOFR. The SOFR fixing calendar is US Government Securities.
- **€STR:** LCH, *Product Eligibility EUR* (Oct 2019) https://www.lseg.com/content/dam/post-trade/en_us/documents/lch/resources/product-eligibility-eur.pdf for the 1-day lag and floating Act/360; ICE for the fixed leg. T+2, TARGET and ModFol come from the EONIA template that €STR replaced. Payment lags also: ARRC cross-currency paper (Jan 2020), "OIS transactions have differing payment lags (e.g. T + 2 for USD and T + 1 for EUR)".
- **TONA:** JSCC eligibility rules https://www.jpx.co.jp/jscc/en/rule/cimhll00000001ow-att/03e_MattersPrescribedasRequirementsforEligibleIRSTransactions.pdf confirm the 2-day payment offset and Act/365F.
- **Fixed-leg day counts:** ICE Benchmark Administration, ICE Swap Rate https://status.ice.com/iba/ice-swap-rate . SOFR Act/360, SONIA Act/365, €STR Act/360, EURIBOR 30/360, all annual.
- **EURIBOR:** fixing two TARGET days before each reset: TP ICAP, "2 Target Business Days prior to each Reset Date"; LCH, "Fixing T-2". **ICE: the 1-year rate uses 3M EURIBOR, longer tenors 6M.** Regulation (EU) 2017/2417, annex, Table 1 https://www.legislation.gov.uk/eur/2017/2417/annex allows 30/360 or Act/360, 3M or 6M, T+2.

#### 3.2 Par swap rate, multi-curve — VERIFIED (academic)

- **Source:** M. Bianchetti, *Two Curves, One Price*, arXiv:0905.2770, eqs 44, 60, 63–65. https://arxiv.org/pdf/0905.2770

    S = Σ_{i=1..n} P_d(t, T_i)·τ_f(T_{i−1}, T_i)·F_f(t; T_{i−1}, T_i)  /  Σ_{j=1..m} P_d(t, S_j)·τ_d(S_{j−1}, S_j)

    F_f(t; T_{i−1}, T_i) = [ P_f(t, T_{i−1})/P_f(t, T_i) − 1 ] / τ_f(T_{i−1}, T_i)

- P_d: discount curve. P_f: projection curve of the floating tenor. T_i: floating dates. S_j: fixed dates. τ: year fractions in each leg's day count. F_f: forward rate.
- The paper also multiplies each forward by a quanto adjustment, which market practice sets to 1.
- On one curve (P_d = P_f, same dates) the numerator telescopes to P(t, T_0) − P(t, T_n).
- Derived, not in the source: with a payment lag P_d is taken at the payment date while the forward keeps its accrual dates, so the telescoping no longer holds.
- Published numerical example: none extracted.

---

### 4. Perpetual and undated bonds

#### 4.1 Undated gilts — VERIFIED

- **Sources:** DMO paper, 3rd edition, 16 March 2005, pp. 17–19 https://www.dmo.gov.uk/media/1sljygul/yldeqns.pdf ; 1st edition, 8 June 1998 https://www.dmo.gov.uk/media/gxraurqc/yldeqns_v1.pdf . The 4th edition drops them, as no longer in issue.

No redemption assumed ("infinite cash flow"):

    P = v^(r/s) × [ d1 + d2·v + c·v²/(f(1 − v)) ],     v = 1/(1 + y/f)

- P: dirty price per £100. f: 2, or 4 for the gilts that paid quarterly. c: annual coupon. d1, d2, r, s as in 1.2.

Redemption date notified or assumed, not on a quasi-coupon date:

    P = v^(r/s) × [ d1 + d2·v + (c·v²/(f(1 − v)))(1 − v^(n−1)) + (100 + d_f)·v^n·v^(t/u) ]
    P = v^(r/s) × [ d1 + (100 + d_f)·v^(t/u) ]        n = 0, a quasi-coupon date still to come
    P = (100 + d_f)·v^(t*/u)                          no quasi-coupon date before redemption

- d_f: final broken-period dividend. t: days from the last quasi-coupon date to redemption. t*: days from settlement to redemption. u: days in the full period containing redemption.

**Which one, the editions differ:**
- 3rd (2005): with no notice given, "it is assumed that the gilt will not be redeemed and the infinite cash flow formula should be used …, irrespective of whether the nominal redemption yield y is greater than or less than the coupon".
- 1st (1998): before the first redeemable date (less the notice, usually three months), y ≥ coupon → infinite, y < coupon → redeemed at the earliest date. After it: infinite.

No numerical example in the paper.

#### 4.2 Perpetual corporates — UNVERIFIED

- No ICMA, ISDA or other standard was found that fixes how a perpetual's yield is quoted. EXTRACT, commentary only: quoted to the first call; one issuer's example, price 73, is 10.7% to first call and 4.9% to perpetuity.
- VERIFIED, nearest rule: MSRB Rule G-15 (5.) for municipal bonds computes to the lower of an "in whole" call or maturity.
- The formula of 4.1 with f coupons a year serves "yield to perpetuity" as mathematics. That the market uses it is UNVERIFIED.

---

### 5. Sinking-fund and amortizing bonds

- **Average life — SECONDARY.** *Fixed Income Mathematics*, section 9.2, Touro University Pressbooks. https://touro.pressbooks.pub/fixedincomemathematics/chapter/bond-price-sensitivities-average-life/ : "the weighted average number of years that the principal is outstanding, where the dollar amounts serve as the weights."

      AL = Σ_i t_i·R_i / Σ_i R_i          R_i: principal repaid at t_i, in years

  *Example (recomputed):* $100m, repaid 5, 5, 10, 10, 20, 50 ($m) in years 5 to 10: 885/100 = **8.85 years**.

- **Yield to average life — VERIFIED that it is market practice and is not required.** MSRB Rule G-15 interpretations https://www.msrb.org/Rules-and-Interpretations/MSRB-Rules/General/Rule-G-15 . Dealers "frequently effect transactions on a basis of 'yield to average life'". But: "Sinking funds do not represent 'in whole' call features. Accordingly, MSRB confirmation requirements do not require dealers to compute yield … to a sinking fund call date or to compute a 'yield to average life'". The interpretation of 15 August 1989: ignore the sinking fund and use stated maturity. For bonds that prepay principal no yield is required, and one shown must explain its method.
- **Its formula** (treat the bond as a bullet at the average life) is UNVERIFIED, including how the date is rounded. EXTRACT: S&P's iBoxx methodologies use the average life as the workout date of sinking-fund and amortizing bonds; the *iBoxx Bond Calculus* document likely has the formula, but the site refused reading.
- **Yield on the scheduled cash flows:** no separate source. It is the ordinary redemption yield over dated flows.
- **Issuer's delivery option — VERIFIED (one indenture).** Kentucky Power Company indenture, sections 3.04–3.06, filed with the Kentucky Public Service Commission https://psc.ky.gov/pscecf/2016-00345/jkrosquist@aep.com/10262016024813/KPCO_APP_EX__A_E_102616.pdf (scanned text). The company "may deliver Outstanding Securities of a series (other than any previously called for redemption)" and may credit securities already redeemed, "in satisfaction of all or any part of any mandatory sinking fund payment". Each is credited at the sinking-fund redemption price, and the cash payment falls accordingly. So below that price the issuer buys in the market.
- **Optional extra payment (doubling option) — partly.** The same indenture separates a "mandatory sinking fund payment" from "any payment in excess", an "optional sinking fund payment"; the amount is each series' terms. EXTRACT: a 1997 Financial Security Assurance debenture form allows an additional amount each year, not cumulative. A right to pay exactly double: UNVERIFIED.
- **"Equivalent life":** UNVERIFIED.

---

### 6. Ex-coupon accrued interest (UK gilts) — VERIFIED

- **Source:** DMO paper, 4th edition, section 3 (link in 1.2).

    AI = (t/s) × d1            "if the settlement date occurs on or before the ex-dividend date"
    AI = ((t/s) − 1) × d1      "if the settlement date occurs after the ex-dividend date"

- t: days from the previous quasi-coupon date to settlement (0 on it). s: days in the full quasi-coupon period. d1: the next dividend per £100. The second form is negative: the seller, who keeps the coupon, pays the buyer.
- "The ex-dividend date for all gilts is currently the date seven business days before the dividend date."
- **Therefore the first settlement without the coupon is the first business day after the ex-dividend date**, six business days before the dividend date. The ex-dividend date itself is the last cum-dividend settlement date.
- Test it on both sides: ex-dividend date (positive accrued) and the next business day (negative).
- The length can change for one payment. EXTRACT, a DMO notice: six business days for the 22 September 2022 dividends. Make the ex-dividend date overridable.
- Index-linked, 3-month: the real accrued by the same rule with c/2, × IR(settlement).

First dividend periods, with t* the days from issue to settlement:

| Period | On or before the ex-dividend date | After it |
|---|---|---|
| Short | (t*/s)(c/2) | ((t* − r)/s)(c/2) |
| Long, settling in its first part | (t*/s1)(c/2) | not applicable |
| Long, settling in its second part | (r1/s1 + r2/s2)(c/2) | (r2/s2 − 1)(c/2) |

- r (short): days from issue to the first dividend. r1: days from issue to the next quasi-coupon date; s1: days in the full quasi-coupon period containing the issue date. r2: days from that quasi-coupon date to settlement; s2: days in the second full period.
- First dividend: standard c/f; short (r/s)(c/2); long (r/s + 1)(c/2), where r/s is the part-period; nearest 6 dp.
- The accrued amount is rounded to the nearest penny on the nominal traded, not per £100. Actual/actual applies from 1 November 1998.
- Quasi-coupon dates on non-business days "are not 'bumped'": accrual and discounting ignore the payment moving.
- Other markets count differently: Australian TIBs use a record date eight days before (1.9).
- No numerical accrued example is published in the paper.

---

## Part B. The Americas

Sources read 2026-12-28. The text of canada.ca came through a page-reading tool, so check a quotation there before citing it. Labels:
- **UNVERIFIED**: not found in a source actually read.
- **Excerpt**: seen only as a search-engine excerpt, not in the document. A lead, not verified.
- **Derived**: inferred from a verified text or formula.
- **[S]**: secondary source.

### 1. Canada

| | Government of Canada | Real Return Bond | Treasury bill | Province (one Ontario issue) |
|---|---|---|---|---|
| Currency | CAD | CAD, CPI-indexed | CAD | CAD |
| Coupon | semi-annual, equal | semi-annual, real x index ratio | none | semi-annual, "30/360 (Equal Payments)" [C5] |
| Settlement accrued | **Actual/365 (Canadian Bond)** | same, on real principal | none | irregular periods "ACT/365C" [C5] |
| Accrued inside the price formula | **Actual/Actual (bond)** | same (derived) | n/a | as Canada [C1] |
| Yield | semi-annual compounding, act/act fraction | real yield, same formula | simple, act/365 | as Canada [C1] |
| Last coupon period | **simple, act/365** | UNVERIFIED | simple | as Canada [C1] |
| Quote | clean, % of par | real clean price | **yield** | clean |
| Settlement | "most debt" T+1 [C6]; by type UNVERIFIED | UNVERIFIED | T+0 (excerpt) | T+1 (excerpt) |
| Calendar | federal **and Ontario** holidays [C3] | same | same [C4] | cities UNVERIFIED |
| Payment adjustment | following, no extra interest | same | same | Following |
| End of month | UNVERIFIED | UNVERIFIED | n/a | UNVERIFIED |

**Actual/365 (Canadian Bond)** (C1 6.1; f = coupons a year, DCS = days last coupon to settlement, DCC = days in the period):
- DCS < 365/f: `AI = 100 x CPN x DCS/365`
- DCS > 365/f: `AI = 100 x CPN x (1/f - (DCC - DCS)/365)`
- Test (C1), 5% semi, last coupon 1 Aug 2005: settle 1 Dec 2005, 1.6712; settle 31 Jan 2006, 2.4863.
- "While actual/actual accrued is used for extracting a clean price from a dirty price, accrued interest for settlement purposes is calculated in Canada using the actual/365 (Canadian Bond) method for quarterly and semi-annual pay securities."
- **Monthly pay**: "accrued interest on monthly-pay securities should be calculated using the actual/actual method".
- Long coupons: split into quasi-coupon periods and sum. Odd coupons are *paid* on Actual/365 (Canadian Bond) but enter the price formula on actual/actual.

**Last period** (C1 10.10.1): "The market convention in Canada is to quote a money market equivalent yield on bonds that are in their last coupon period." `P + AI = (CP + CM)/(1 + YME x DSM/365)`, AI the actual/365 accrued.

**Bill** (C1 10.10.4; C2 agrees): `P = 100/(1 + R x DSM/365)`, `R = (100-P)/P x 365/DSM`. A yield, not a discount rate.

**Rounding** (C1 app. 2). Bonds: "accurate to seven (7) places after the decimal, rounding to six (6) decimals"; principal from full precision, rounded to the cent. Money market: "round prices to three (3) decimals, and to round yields to two (2) decimal places"; principal from the rounded price. RRB reference CPI and index ratio: 5 dp.

**Ex-coupon.** C1 states none; accrual includes the period's first day and excludes settlement, so the coupon date is the first settlement without the coupon (derived). CIRO rule 4803(7)-(8) has "and interest" and "less interest" windows for registered-form bonds, amended for T+1 (excerpt: "and interest" from the coupon date to one business day before the transfer books close, inclusive). Rule text and scope UNVERIFIED.

**Disagreement.** C2 calls accrued "actual over 365 basis" but its formula, as the tool reported it, is C/2 x days/days in period.

Business day (C3): "a day other than a Saturday or a Sunday or a day recognized as a holiday by the laws of Canada or of the Province of Ontario". Odd interest (C3): "calculated on the basis of a 365-day year".

- C1 *Canadian Conventions in Fixed Income Markets*, release 1.3, IIAC, undated, https://iiac.ca/wp-content/uploads/Canadian-Conventions-in-FI-Markets-Release-1.3.pdf
- C2 *Determining Bond and Treasury Bill Prices and Yields*, Department of Finance Canada, https://www.canada.ca/en/department-finance/programs/financial-sector-policy/securities/securities-technical-guide/determining-bond-treasury-bill-prices-yields.html
- C3 *Legal Terms and Conditions, Nominal Bonds*, Department of Finance, https://www.canada.ca/en/department-finance/programs/financial-sector-policy/securities/legal-terms-conditions-domestic-debt-securities/nominal-bonds.html (and `real-return-bonds.html` beside it)
- C4 same, `treasury-bills.html`
- C5 *Bond Issue Details DMTN242*, Ontario Financing Authority, https://ofina.on.ca/pdf/bond_issue_details_DMTN242_to_R18.pdf
- C6 CIRO Bulletin 23-0150, OSC copy, https://osc.gov.on.ca/sites/default/files/2023-10/ciro_20231026_rule_23-0150.pdf ("For most debt securities, the regular settlement date is T+1", from 27 May 2024)

---

### 2. Brazil

| | LTN | NTN-F | NTN-B | LFT |
|---|---|---|---|---|
| Currency, index | BRL | BRL | BRL, IPCA principal | BRL, Selic principal |
| Coupon | none | semi-annual, 10% a year | semi-annual, 6% a year on VNA | none |
| Amount per coupon | | **1.10^0.5 - 1 = 4.880885%** | **1.06^0.5 - 1 = 2.956301%** | |
| Accrued interest | none | none separated | none separated | none |
| Yield | annual effective, **business days/252** | same | same, real | same, spread to Selic |
| Last period | no simple-interest switch | same | same | same |
| Quote | yield; PU is dirty | same | yield; cotação % of VNA | same |
| Face | 1,000 | 1,000 | 1,000 at 15/07/2000 | 1,000 at 01/07/2000 |
| Settlement | UNVERIFIED (B1 examples: next day) | same | same | same |
| Payment adjustment, ex-coupon | UNVERIFIED | UNVERIFIED | UNVERIFIED | UNVERIFIED |

- LTN `1000/(1+y)^(du/252)`. NTN-F: coupons `1000 x (1.1^0.5 - 1)` and 1000, each over `(1+y)^(du_i/252)`. NTN-B cotação: the same on 100 with 1.06; `PU = cotação x VNA`. LFT cotação `100/(1+y)^(du/252)`.
- du: business days, settlement **inclusive**, payment **exclusive** (B1, B2). Moving a non-business payment date forward does not change du (derived).
- **First coupon always full** (B2; B3 in near-identical words): "o primeiro cupom de juros a ser pago contemplará a taxa integral definida para seis meses, independente da data de emissão do título".

**Truncate (T) and round (A)**, applied at each step (B1 table 3; B2 p. 10):

| Step | LTN | NTN-F | NTN-B | LFT |
|---|---|---|---|---|
| du/252 exponent | T14 | T14 | T14 | T14 |
| Coupon | | A5 | A6 | |
| Discounted flow | | A9 | A10 | |
| Cotação % | | | T4 | T4 |
| VNA | | | T6 | T6 |
| Accumulated Selic factor | | | | A16 |
| Index projection; its exponent | | | A2; T14 | |
| PU | T6 | T6 | T6 | T6 |
| Money | T2 | T2 | T2 | T2 |

Tests (B1, settle 21/05/2008): LTN 01/07/2010, du 532, 14.36%: 753.315323. NTN-F 01/01/2014, 13.66%: 903.075616. NTN-B 15/08/2010, 8.29%: cotação 97.0813, VNA 1728.461136, PU 1678.012540. LFT 07/03/2014, -0.02%, du 1459: 100.1158, PU 3455.211852.

**Disagreements**
- Yield: B1 table 3 says 6 dp, its NTN-B and NTN-F worked formulas mark T-4; B2 says T-4.
- **NTN-B VNA between the 15ths: B1 prorates by calendar days ("nº dias corridos"), B2 (Nov 2023) by business days.** The price differs. The user decided for B2 as the default (requirements D-8).

**Calendar** (B4 art. 6): not business days are "os sábados, domingos e feriados de âmbito nacional, bem como: I - a segunda-feira e a terça-feira de Carnaval; e II - o dia dedicado a Corpus Christi". ANBIMA's 2026 list (B5) fits it and includes 20 November. Computable; statute can add days. From which year 20 November counts: UNVERIFIED.

- B1 *Metodologia de Cálculo dos Títulos Públicos Federais Ofertados nos Leilões Primários*, Tesouro Nacional (examples from 2008; file name suggests April 2024), https://cdn.tesouro.gov.br/sistemas-internos/apex/producao/sistemas/thot/arquivos/publicacoes/26310_1658601/Metodologia%20de%20Calculo%20-%20290424.pdf
- B2 *Metodologia ANBIMA de Precificação de Títulos Públicos Federais*, Nov 2023, https://www.anbima.com.br/data/files/A0/02/CC/70/8FEFC8104606BDC8B82BA2A8/Metodologias%20ANBIMA%20de%20Precificacao%20Titulos%20Publicos.pdf
- B3 Decreto 12.814/2026, https://www.planalto.gov.br/ccivil_03/_ato2023-2026/2026/decreto/d12814.htm (excerpt: it revoked Decreto 11.301/2022)
- B4 Resolução CMN 4.880/2020, text read from the bank's JSON API (the human page returned almost no text), https://www.bcb.gov.br/api/conteudo/app/normativos/exibenormativo?p1=Resolu%C3%A7%C3%A3o%20CMN&p2=4880
- B5 https://www.anbima.com.br/feriados/fer_nacionais/2026.asp

---

### 3. Mexico

| | Cetes | Bonos M, MS | Udibonos | Bondes D, G |
|---|---|---|---|---|
| Face | MXN 10 | MXN 100 | 100 UDI, paid in MXN at the day's UDI | MXN 100 |
| Coupon | none | **every 182 days** | every 182 days | every 28 days, daily compounded |
| Accrual | none | actual/360 | actual/360 | actual/360 |
| Coupon amount | | **VN x days x TC/360** | same, in UDI | same |
| Yield | simple, act/360 | per 182 days, R = y x 182/360 | same, real | per 28 days, rate + spread |
| Last period | one flow | no simple-interest switch | same | same |
| Quote | yield or discount | yield; auctions on clean price | same | auctions on clean price; spread |
| Rounding | price 7 dp; rates 1/10,000 | clean 5 dp, accrued 12 dp | same | clean 5 dp, accrued 12 dp |
| Settlement | T+2 (about 2014) | same | same | same |
| Ex-coupon | n/a | none stated | none stated | none stated |

- Bonos (M2): K coupons left, d days elapsed, `P = [C + C(1/R - 1/(R(1+R)^(K-1))) + VN/(1+R)^(K-1)]/(1+R)^(1-d/182) - C d/182`; coupon and R truncated to 12 dp. Test: 7%, d = 56, 1036 days left, y = 8%: clean 97.45968, dirty 98.54857.
- Cetes (M1): `P = VN/(1 + r t/360)` or `VN(1 - b t/360)`, `b = r/(1 + r t/360)`. "es convención del mercado redondear a diezmilésimas las tasas de rendimiento y descuento, esto origina que el precio de un CETE calculado a partir del rendimiento difiera en algunos decimales".
- **Dates** (M1): "cada 182 días o al plazo que sustituya a éste en caso de días inhábiles". No month-end rule can apply. Interest is on days "efectivamente transcurridos", so a moved date changes the coupon (derived).
- **Moves go backwards first** (M3, auction settlement): "settled on the closest previous or following working day (preferably the previous day)". Whether coupons and maturities move the same way: UNVERIFIED.
- Settlement (M4): "Agreed upon operations are settled on the second working day after the transaction". Current practice UNVERIFIED.
- Bondes G compound every calendar day, repeating the last published rate on non-business days.
- **Calendar** (M5): CNBV publishes the closing days **each year**. 2027: 1 Jan; first Monday Feb; third Monday March; 25, 26 March; 1 May; 16 Sept; 2 Nov; third Monday Nov; 12, 25 Dec; it may order more. The pattern looks computable, the notice is what binds.

- M1 Banxico, technical appendices, https://www.banxico.org.mx/elib/mercado-valores-gub/OEBPS/Rsc/anexo0201.pdf
- M2 Banxico, *Descripción Técnica*: BONOS MS https://www.banxico.org.mx/mercados/d/%7B0DF27D75-5CEF-B312-8B0A-AF2A0A8FDED6%7D.pdf ; BONDES G https://www.banxico.org.mx/mercados/d/%7B94E63C96-8826-C50E-F3AD-FE98D22778B3%7D.pdf
- M3 https://www.banxico.org.mx/elib/mercado-valores-gub-en/OEBPS/Text/iien.html
- M4 https://www.banxico.org.mx/elib/mercado-valores-gub-en/OEBPS/Text/iven.html
- M5 https://sidof.segob.gob.mx/notas/docFuente/5805364

---

### 4. Chile

| | BTP | BTU |
|---|---|---|
| Currency | CLP | UF, paid in CLP at the payment date's UF |
| Coupon | semi-annual, simple, **30/360** | same |
| Yield | **365-day base** (L2); compounding UNVERIFIED | same |
| Quote | auctions by discount, rate, or price as % of "valor par" (L3) | same |
| Payment adjustment | next bank business day, no extra interest | same |
| Valor par definition, rounding, last period, settlement, ex-coupon, month end | **UNVERIFIED** | **UNVERIFIED** |

- L1 8(h): "calculado en forma simple sobre la base de períodos semestrales de 180 días y de años de 360 días". 8(j): "el día hábil bancario inmediatamente siguiente".
- L2: "BTP [T]: Resultado de las subastas de Bonos en Pesos emitidos por la Tesorería General de la República, tasa base 365 días".
- A price cannot be computed from these sources until "valor par" is defined.

**Holidays** are set by statute (L4): Ley 2.977 (fixed dates, Good Friday and Saturday), Ley 19.668 (29 June and 12 October to Mondays; L5: Tuesday to Thursday to that week's Monday, Friday to the next), Ley 20.299 (31 October), Ley 20.983 (17 Sept and 2 Jan in given cases), Ley 21.357 (the **winter solstice**, an astronomical date). Mostly computable; election and census days and one-off laws are not. Full list UNVERIFIED.
**31 December** is a bank holiday again under Ley 21.791 of December 2025 (L6: branches do not serve the public). Whether it is a non-business day for payments: UNVERIFIED.

- L1 Decreto 647/2026, https://www.diariooficial.interior.gob.cl/publicaciones/2026/07/25/44508/01/2845231.pdf
- L2 *Notas Informativo Diario*, Banco Central de Chile, https://si3.bcentral.cl/estadisticas/Diario1/aplicaciones/Informativo/NOTAS_INFORMATIVO_DIARIO.pdf
- L3 *Reglamento Operativo*, Banco Central de Chile, 2022, https://www.diariooficial.interior.gob.cl/publicaciones/2022/06/10/43275/01/2141501.pdf
- L4 Dirección del Trabajo, https://www.dt.gob.cl/legislacion/1611/w3-article-126661.html
- L5 Ley 19.668 [S, text in force to 2007], https://chile.justia.com/nacionales/leyes/ley-n-19-668/gdoc
- L6 CMF, https://www.cmfchile.cl/portal/prensa/625/w4-article-115290.html

---

### 5. Colombia

| | TES fixed, COP | TES UVR | TES short term |
|---|---|---|---|
| Currency | COP | UVR, paid at the settlement day's UVR | COP |
| Coupon | **annual** | annual | none |
| Day count | **365/365, 29 February never counted** | same | days/365 |
| Yield | annual effective | same | annual effective, compound under a year too |
| Last period | no simple-interest switch | same | n/a |
| Price | **dirty**, 3 dp; yield 3 dp | same | 3 dp |
| Settlement | auction: same day; secondary UNVERIFIED | same | same |
| Payment adjustment | no interest for the delay past a non-business day | same | same |
| Ex-coupon | UNVERIFIED | UNVERIFIED | n/a |

- O1: "empleando como base de conteo 365/365 ... excepto para el mes de febrero, que corresponderá a veintiocho (28) días, inclusive para años bisiestos".
- `Price = sum_{k=1..N} 100c/(1+i)^((k-1)+n/365) + 100/(1+i)^((N-1)+n/365)`, n = days to the next coupon. Whether n skips 29 February is not said.
- **Currency of the rule.** 3463/2023 and 4211/2019 were read and agree. Later resolutions replaced them (2025: 1902, 1996, 2218), and only fragments of two could be read, which confirm the 3-decimal price for short-term TES. The day-count article now in force: UNVERIFIED.

**Holidays**: Ley 51 de 1983 (O3), computable; ten holidays, "cuando no caigan en día lunes se trasladarán al lunes siguiente". A new holiday, 9 July, observed 13 July in 2026, is reported [S, O4]; statute UNVERIFIED. For TES a non-business day is one on which Banco de la República or the Ministry does not provide service (O1).

- O1 Resolución 3463/2023, https://www.banrep.gov.co/sites/default/files/reglamentacion/archivos/Resolucion_3463_diciembre_29_2023.pdf
- O2 Resolución 4211/2019, https://banrep.gov.co/sites/default/files/reglamentacion/archivos/Resolucion_4211_14_11_2019.PDF
- O3 https://cancilleria.gov.co/sites/default/files/Normograma/docs/ley_0051_1983.htm
- O4 https://www.portafolio.co/tendencias/sociales/nuevo-festivo-en-colombia-por-que-se-conmemora-el-9-de-julio-pero-se-descansaria-el-lunes-495525
- Fragments [S]: https://vlex.com.co/vid/resolucion-numero-2218-2025-1090650069 , https://vlex.com.co/vid/resolucion-numero-1902-2025-1088471152

---

### 6. Peru (Bonos Soberanos)

**Three day counts in one bond.**

| | Fixed | VAC (inflation) |
|---|---|---|
| Currency, face | PEN 1,000 | same, x index factor (at least 8 dp) |
| Coupon | i/n, **30/360**; semi-annual (derived from P3) | same x factor |
| Accrued | C x elapsed/period days, **Actual/Actual** | not separately stated |
| Yield | annual effective, **Actual/360** | same |
| Last period | no simple-interest switch | same |
| Price | clean = dirty - accrued; 4 dp | same |
| Settlement | auction: date in the notice; secondary UNVERIFIED (MEF prices are at T+0) | same |
| Payment adjustment | first business day after, no compensation | same |
| End of month | UNVERIFIED | UNVERIFIED |

- P1 1.18: `P = C/(1+r)^(t1/360) + ... + (C+F)/(1+r)^(tn/360)`, "Base del cálculo Actual/360"; 1.16 "Actual/Actual"; 1.11 "Base de cálculo 30/360".
- **Recomputed** against MEF's prices for 30 Sep 2026 (P3), semi-annual coupons on 12 Feb and 12 Aug: the five bonds tried (2029, 2031, 2034, 2037, 2040) match to 4 decimals with /360 and miss by 0.13 to 0.78 with /365. E.g. 5.40% Aug 2034 at 6.3529%: 94.1947.
- **Entitlement** (P2 1.21): holders from trades "liquidadas hasta un día hábil antes de la fecha de redención. De modo análogo, se procederá con el pago de cupones". The first settlement without the coupon is the coupon date (derived); a coupon date that is not a business day is not addressed.
- RM 059-2017-EF/52 restated 1.17 and 1.21 and kept the 360-day year.

**Holidays**: DL 713 art. 6 as amended by Ley 31788 (P4): fixed dates plus Holy Thursday and Friday, none moved. P5 counts 16 with 23 July, which P4 omits, and reports a bill to move some to Mondays. Bank practice on extra days: UNVERIFIED.

- P1 *Reglamento de Bonos Soberanos*, DS 309-2016-EF Annex II, https://mef.gob.pe/contenidos/deuda_publ/normativa/Anexo_2_Reglamento_de_Bonos_Soberanos_DS309_2016EF.pdf ; 2017 text https://cdn.www.gob.pe/uploads/document/file/2394131/Reglamento_Bonos_Soberanos_2017.pdf.pdf
- P2 https://cdn.www.gob.pe/uploads/document/file/261494/RM059_2017EF52.pdf.pdf
- P3 https://www.mef.gob.pe/contenidos/english/report/2026/Daily_09_30_26.pdf
- P4 https://leyes.congreso.gob.pe/Documentos/2021_2026/ADLP/Texto_Consolidado/31788-TXM.pdf
- P5 El Peruano, https://elperuano.pe/noticia/303063-feriados-decision-sobre-traslado-de-descansos-debe-garantizar-la-previsibilidad-del-calendario-laboral

---

### 7. Argentina and Uruguay (partial)

**Argentina.** Terms are set issue by issue. Read: Resolución Conjunta 63/2025 (A1), capitalising peso bills: monthly effective rate, compounded monthly, 30/360, all paid at maturity. Everything else UNVERIFIED. Holidays, Ley 27.399 (A2): movable ones go to the previous Monday from Tuesday or Wednesday, the next from Thursday or Friday; and the Executive may "fijar anualmente hasta tres (3) días feriados o no laborables", so the list is **not fully computable**. Bank holidays UNVERIFIED.

**Uruguay.** One UI note read (U1, Serie 33): 3.00%, semi-annual 22 June and 22 December, bullet. Day count, yield, settlement UNVERIFIED. Holidays, Ley 16.805 (U2): the same Monday rule, with exceptions (Carnival, Tourism Week, 1 and 6 Jan, 1 May, 19 June, 18 July, 25 Aug, 2 Nov, 25 Dec). Computable. Bank holidays UNVERIFIED.

- A1 https://www.argentina.gob.ar/normativa/nacional/norma-421383/texto
- A2 https://www.argentina.gob.ar/normativa/nacional/ley-27399-281835/texto
- U1 https://deuda.mef.gub.uy/32343/14/areas/licitacion-de-notas-del-tesoro-en-ui.html
- U2 https://www.impo.com.uy/bases/leyes/16805-1996

---

### 8. United States: the types that are not ordinary

#### 8.1 Treasury floating rate notes

| | |
|---|---|
| Coupon | quarterly, the sum of **daily** accruals |
| Index | 13-week bill High Rate, converted to simple act/360, 9 dp |
| Rate | index + spread, **each day floored at zero**; actual/360 |
| Pricing | discount margin, index held at today's value, compounded per quarter |
| Rounding | accrued 5 dp per $1,000; no explicit price rule found for FRNs |
| Payment | next day the Federal Reserve is open, "without additional interest" (T2) |
| Secondary settlement | T+1: "Once executed, U.S. Treasury security transactions typically settle the following business day", said of the market whose securities the paragraph before names, TIPS and FRNs among them (T5, p. 7). It holds for TIPS too |
| Ex-coupon, end of month | UNVERIFIED (example dates are month ends) |

- **Lockout** (T1 I.C.3): "the rate determined in a 13-week bill auction that takes place in the two-business-day period prior to a settlement date or interest payment date will be excluded from the calculation of accrued interest". It applies to settlement dates too, so accrued depends on when you settle. And: "Any changes in the index rate that would otherwise have occurred during this two-business-day period" occur "on the first calendar day following the end of the period". A rate takes effect "on the calendar day following each auction" (I.C.2). The first sentence alone would keep an auction three business days before payment, whose rate takes effect inside the period. The Treasury's FAQ settles it: an auction "whose rate becomes effective during the lockout period will be excluded" (T6). So neither business day takes a new rate.
- T1 IV: `a = 100 max(r+s,0)/360`, `A_i = a(T_i - T_{i-1})`, plus 100 at maturity, `B_i = 1 + (r+m)(T_i - T_{i-1})/360`, `P = sum A_i/prod B_k`. Reopening: accrued `100/360 x sum max(r_j+s,0)` joins the first flow; clean = dirty - accrued.
- Test: High Rate 0.095% gives index 0.095022819%; s = 0.120% gives a = 0.000597286, and 0.054950312 for 92 days.

#### 8.2 STRIPS

- T3: FRNs cannot be stripped. Interest components with one maturity date are fungible with each other, not with principal components.
- Yield, by analogy: Treasury's price for its non-marketable zeros that mirror a STRIPS uses n full semi-annual periods, r days to the next semi-annual date, s days in that period (T4). The equation was an image I could not read; `P = F/(1+i/2)^(n+r/s)` is derived.
- Quoting, settlement and last-period rule for marketable STRIPS: UNVERIFIED.
- TIPS interest components: adjusted value `Par(C/2)(100/RefCPI at dated date)`, payment x RefCPI/100, each to 2 dp, no intermediate rounding (T1 V).

#### 8.3 Corporate SOFR floaters (ARRC)

Recommendations, not rules; R1 (2019): "no single market structure has yet emerged".

| | Lookback | Observation shift | Payment delay |
|---|---|---|---|
| Illustrative days | 5 | 2 | 2 |
| Rate and weight | rate from 5 days before, weight of the interest-period day | both from the shifted period | both from the interest period |
| Lockout | none | none | last 2 days, **final** period only |
| Paid | period end | period end | 2 days later, except at maturity |
| SOFR Index usable | no | yes | UNVERIFIED |

- All (R2): illustrative quarterly; actual/360; margin outside the compounding; compounded rate to 0.00001%; period floor 0%; **Modified Following, adjusted**, except the final date, paid next business day with no extra accrual. Rate days are SIFMA's US Government Securities Business Days; payment days add New York banking days.
- R1 also describes an older style: simple average, one-day lookback, lockout of two or more days every period. Among lookbacks it prefers the observation shift.
- Secondary settlement: "typically" T+2 in R1; FINRA 11620(a), amended 28 May 2024, stops interest at the first business day after the trade.

#### 8.6 FINRA 11620(c)

Delivery "between the record date ... and the interest payment date": "a deduction equivalent to the full amount of the interest to be paid shall be made on settlement".

- T1 31 CFR 356 app. B, https://www.law.cornell.edu/cfr/text/31/appendix-B_to_part_356 ; T2 https://www.law.cornell.edu/cfr/text/31/356.30 ; T3 https://www.law.cornell.edu/cfr/text/31/356.31
- T4 Treasury Financial Manual, https://tfx.treasury.gov/system/files/2024-05/Appendix-1-2-4300.pdf
- T5 *White Paper on Clearing and Settlement in the Secondary Market for U.S. Treasury Securities*, Treasury Market Practices Group, 2019 (dated by its file name). https://www.newyorkfed.org/medialibrary/Microsites/tmpg/files/CS_FinalPaper_071119.pdf
- T6 *Frequently Asked Questions on Floating Rate Notes*, Treasury, read 2026-12-28. https://www.treasurydirect.gov/laws-and-regulations/auction-regulations-uoc/frn-faq/
- R1 https://www.newyorkfed.org/medialibrary/Microsites/arrc/files/2019/ARRC_SOFR_FRN_Conventions_Matrix.pdf
- R2 https://www.newyorkfed.org/medialibrary/Microsites/arrc/files/2019/ARRC_SOFR_FRN_Matrix_Appendix.pdf
- https://www.finra.org/rules-guidance/rulebooks/finra-rules/11620 ; https://www.finra.org/rules-guidance/rulebooks/finra-rules/11140

---

### 9. What a simple parameterised model would get wrong

1. Several day counts in one bond: Peru (three), Canada (settlement accrued and formula accrued), Chile (coupon and yield).
2. Coupon not rate/frequency: Brazil `(1+i)^0.5 - 1`; Mexico rate x days/360.
3. Yield compounding not the coupon frequency: annual effective with semi-annual coupons in Brazil and Peru.
4. Periods in days: Mexico, 182 and 28.
5. A calendar inside the yield day count: Brazil.
6. Rounding inside the formula, some steps truncated, others rounded: Brazil, Mexico.
7. Dirty native price: Brazil, Colombia.
8. Simple last period only in Canada among the formulas read.
9. 29 February skipped: Colombia.
10. Dates that move backwards: Mexico (primary settlement).
11. Terms that change during life: fixed-to-floating, resets.
12. Accrued that depends on the settlement date: Treasury FRN lockout.

---

## Part C. Europe and Eurobonds

All sources were read on **2026-12-28** unless the line says otherwise.

**Status marks**
- **[P]**: read in a primary source (issuer, debt office, central bank, exchange, statute, ICMA/ISDA).
- **[S]**: read in a secondary source (clearing-house market guide, vendor guide, mirror of a primary document).
- **[I]**: inferred, or worked, from a source that was read; the source does not say it in words.
- **UNVERIFIED**: not found in a source actually read. Where a figure follows, it was seen only in a web-search extract and must not be cited.

"First settlement without the coupon" is the first settlement date on which the buyer does *not* get the next coupon. BD = business day.

### 1. Summary: the ex-coupon boundary

| Market | Entitlement rule | First settlement without the coupon | Accrued in the window | Status |
|---|---|---|---|---|
| UK gilts | ex-date = 7 BD before the dividend date | BD **after** the ex-date (settling *on* it still gets the coupon) | negative | [P] |
| Ireland | register at close, BD before payment | the payment date | no window | [P], last column [I] |
| Other euro area, EU, EFSF, ESM | EU corporate-events standard: record date = BD before payment, no ex-date for securities in nominal | the payment date | no window | [P] generic, [I] per market |
| Switzerland | record date = payment date -1; "ex coupon" on the payment date | the payment date | no window | [S] + [P] |
| Denmark | record date = payment date -1 | the payment date | no window | [S] |
| Romania (RON) | reference date = one day before payment | the payment date | no window | [P], [I] |
| Romania (foreign currency) | reference date = 3 days before payment | 2 days before payment | UNVERIFIED | [P], [I] |
| Norway | holder at close, 2 Banking Days before the coupon date | 1 Banking Day before the coupon date | UNVERIFIED | [P], [I] |
| Hungary | 2nd working day before actual payment is the last with the coupon | 1 working day before payment | coupon disregarded; negative accrued not stated | [P] |
| Czechia, 2025 and later issues read | holder on the 3rd BD before payment | 2 BD before payment | UNVERIFIED | [P], [I] |
| Czechia, older issues read | fixed record date about one month before | day after that date | UNVERIFIED | [P], [I] |
| Poland | per-series record date: 2 BD (PS, DS, NZ, some WS), 3 BD (WZ, PP, some WS) | BD after the record date | UNVERIFIED | [P] dates, [I] counts |
| Sweden | CSD "Date of Record", number not in the terms; "usually five days" before | day after the record date | UNVERIFIED | [P]/[S] |
| Turkey | record date = payment date -1; ex-date = payment date on exchange | the payment date | no window | [S] |
| Israel | ex-date = record date, usually 15 days before payment | UNVERIFIED whether on or after | UNVERIFIED | [S] |
| Eurobonds, global notes | record date = BD before payment | the payment date | no window | [S], [I] |

### 2. Cross-market sources

#### 2.1 EFC table T.V "Market conventions"
Economic and Financial Committee, Sub-Committee on EU Government Bonds and Bills Markets, responses of 2019 (published 2020-01), [P, supplied by the debt offices]:
<https://economic-financial-committee.europa.eu/system/files/2020-01/5%20-%20Market%20conventions.pdf>

| State | Bills: day count; primary / secondary settlement | Bonds: day count; primary / secondary settlement; coupon |
|---|---|---|
| AT, FI, FR, DE, NL | ACT/360; T+2 / T+2 | ACT/ACT; T+2 / T+2; annual |
| IE | ACT/360, quoted in yield; mostly T+2 | ACT/ACT; mostly T+2; mostly annual |
| IT | ACT/360; T+2 / T+2 | ACT/ACT; T+2 / T+2; semi-annual |
| PT | ACT/360; T+2 / T+2 | ACT/ACT; auctions T+2, syndications T+5 / T+2; annual |
| ES | ACT/360, 3 decimals; T+3 / T+2 | ACT/ACT; T+3 or T+5 / T+2; annual |
| ESM, EFSF | ACT/360; T+2 / T+2 | ACT/ACT; auctions T+2, syndications T+5 / T+2; annual |
| CZ | ACT/360; T+1 / T+0 | ACT/ACT, 30E/360, ACT/360; T+2 / T+2; semi-annual, annual |
| DK | ACT/360; T+2 / T+2 | ACT/ACT; T+2 / T+2; annual |
| HU | ACT/360; T+2 to T+6 / T+2 | ACT/ACT, floaters ACT/360; mostly T+4 / T+2; annual |
| PL | ACT/360; T+2 / T+2 | ACT/ACT; T+2 / T+2; semi-annual, annual |
| RO | ACT/360; T+2 / T+0 to n | ACT/ACT; T+2 / T+0 to n; semi-annual, annual |
| SE | ACT/360, quoted in **yield**; T+2 | **30E/360**, quoted in **yield**; T+2; annual |
| UK | ACT/365; T+1 | ACT/ACT; T+1; semi-annual |

No legible row for Belgium or Greece. The table is seven years old: a later issue document wins over it.

#### 2.2 Record date and ex-date in the EU
ECB, AMI-SeCo, *T+1 Corporate Events guide*, March 2026 [P]:
<https://www.ecb.europa.eu/press/intro/publications/pdf/ecb.amiseco202603_t1corporateevents.en.pdf>
> "The ex-date is only applicable to securities in units (e.g. shares)"
> "the payment date should be one day after the record date"

Government bonds are held in nominal, so they have no ex-date. A trade settled on the record date still gets the coupon [I].

#### 2.3 The euro bond market since 1999
ISDA memo BS:9951.1 (1998) [P]: <https://www.isda.org/c_and_a/pdf/mktc1198.pdf>
> "Day Count Basis: Actual/actual; Quotation Basis: Decimals; Business Days: TARGET operating days"

It covers the 11 first-wave states, refers to ISMA rule 251, and describes short and long first and last periods through notional periods.

#### 2.4 TARGET closing days
ECB [P]: <https://www.ecb.europa.eu/paym/target/t2/html/index.en.html>. Saturdays, Sundays, 1 January, Good Friday, Easter Monday, 1 May, 25 and 26 December.

#### 2.5 The change to T+1 on 11 October 2027
- UK policy note [P]: <https://www.gov.uk/government/publications/accelerated-settlement-t1/policy-note-mandating-t1-settlement-in-the-uk>: "mandate T+1 as the standard settlement period in the UK from 11 October 2027". The taskforce's temporary exemption for Eurobonds "was not considered necessary", because the EU moves on the same date.
- EU: the same date is in the ECB guide of 2.2 [P]. The regulation, (EU) 2025/2075, was seen only in a search extract; EUR-Lex returned an empty page.
- So every T+2 below for an EU market has an end date. Whether each non-EU market (Switzerland, Norway) follows is UNVERIFIED.

---

### 3. United Kingdom

| Item | Conventional gilts | Treasury bills |
|---|---|---|
| Currency | GBP | GBP |
| Coupon | semi-annual [P] | none |
| Accrual | ACT/ACT on the quasi-coupon period [P] | n/a |
| Yield | semi-annual compounding on quasi-coupon dates, **compound in the last period too** [P] | simple, ACT/365 [P] |
| Quote | clean; the formulae's P is dirty [P] | yield, 3 decimals |
| Settlement | T+1 [P] | T+1 [P, EFC] |
| Payment day | next BD, amount unadjusted [P] | UNVERIFIED |
| Ex-dividend | 7 BD before; accrued goes negative [P] | n/a |
| End-of-month rule | UNVERIFIED | n/a |

**Sources**
1. *Formulae for Calculating Gilt Prices from Yields*, 4th ed., DMO, 18 December 2024: <https://www.dmo.gov.uk/media/334d05fo/yldeqns_v4.pdf>
   - Accrued is t/s x d1 "if the settlement date occurs on or before the ex-dividend date", and (t/s - 1) x d1 if "after the ex-dividend date".
   - "The ex-dividend date for all gilts is currently the date seven business days before the dividend date".
   - "Cash flows and quasi-coupon dates which are due to occur on non-business days are not adjusted (i.e. are not 'bumped')".
   - Last period (n = 0): P = v^(r/s) (d1 + 100).
   - Short first dividend c/2 x r/s; long first (1 + r/s) c/2; 6 decimals.
2. *About Gilts*, DMO: <https://dmo.gov.uk/responsibilities/gilt-market/about-gilts>
   - "for a payment due on 31 January 2025 the ex-dividend date is 22 January 2025". Usable as a test case.
   - "any trade settling after the ex-dividend date … does not carry entitlement".
   - "If a payment falls due on a non-business day, it is made on the next business day".
3. *Convention changes*, DMO: <https://www.dmo.gov.uk/media/cp1linix/convention_changes.pdf>. ACT/ACT from 1 November 1998 (ACT/365 before); the 21-day special ex-dividend period ended on 31 July 1998.
4. *Gilt operational notice*, DMO, April 2026: <https://www.dmo.gov.uk/media/1grjjk40/opnot010426.pdf>: "in accordance with the T+1 convention in the gilt market".
5. *Cash management operational notice*, DMO, 28 March 2024: <https://dmo.gov.uk/media/ogqlg1di/cmopnot280324.pdf>. Bill price **P = N / (1 + y n / 36500)**, y in percent, n calendar days from settlement to maturity, proceeds to the nearest penny.
6. Holidays: Banking and Financial Dealings Act 1971, Schedule 1: <https://www.legislation.gov.uk/ukpga/1971/80/schedule/1>; current dates <https://www.gov.uk/bank-holidays>.
7. FTSE Russell calculation guide v2.1, March 2026 [S]: "When a bond is trading ex-dividend the accrued interest turns negative."

### 4. Germany (Bund, Bobl, Schatz, Bubill)

| Item | Bund, Bobl, Schatz | Bubill |
|---|---|---|
| Currency; coupon | EUR; annual in arrears [P] | EUR; none |
| Accrual | ACT/ACT (365 or 366) [P] | ACT/360 [P] |
| Yield | UNVERIFIED (compounding and last period) | formula wording UNVERIFIED |
| Quote | UNVERIFIED in an issuer text | UNVERIFIED |
| Settlement | T+2 [P, EFC] | T+2 [P, EFC] |
| Payment day | next BD, no further interest [P] | same [P] |
| Business day | TARGET and Clearstream Frankfurt operating (defined in the CAC section) [P] | same |
| Ex-coupon | none; section 2.2 [I] | n/a |
| End-of-month rule | UNVERIFIED | n/a |

**Source:** *Issuance terms for Federal securities*, Federal Ministry of Finance / Bundesbank: <https://www.bundesbank.de/en/service/federal-securities/issue-terms/issue-terms-618982>
> "exact-day method … the actual number of days in the relevant interest period (act/365 or act/366), and for Treasury discount paper … by the act/360 method"
> "such payment will not be made until the next day which is a Business Day, and no further interest shall be paid"

Auction settlement at T+1 from 11 October 2027: UNVERIFIED (search extract of a Finance Agency release).

### 5. France (OAT, BTF)

The debt office's site (aft.gouv.fr) refused automated reading (403), so this section rests on the EFC table and section 2.

| Item | OAT | BTF |
|---|---|---|
| Currency; coupon | EUR; annual [P, EFC] | EUR; none |
| Accrual | ACT/ACT [P, EFC] | ACT/360 [P, EFC] |
| Settlement | T+2 [P, EFC] | T+2 [P, EFC] |
| Yield, last period, payment day, end-of-month rule | UNVERIFIED | bill formula UNVERIFIED |
| Quote | UNVERIFIED (extract: clean, percent, 2 decimals) | UNVERIFIED |
| Ex-coupon | none; section 2.2 [I] | n/a |

**Someone should open the AFT pages in a browser before this section is relied on.**

### 6. Italy (BTP, BOT, CTZ, CCTeu)

| Item | BTP | CCTeu | BOT |
|---|---|---|---|
| Coupon | semi-annual, two equal halves [P] | semi-annual, 6-month Euribor + spread, rate x days/360 [P] | none |
| Accrual | ACT/ACT in the period [P] | ACT/360 [P] | ACT/360 [P] |
| Yield | day basis ACT/ACT [P]; compounding (annual or semi-annual) and last period UNVERIFIED | UNVERIFIED | simple, 360-day year [P] |
| Quote | clean, accrued added [I from the accrued document] | same | UNVERIFIED |
| Settlement | T+2, primary and secondary [P] | T+2 [P] | T+2 [P] |
| Payment day | next working day, no added accrued [P] | **sources disagree**, below | UNVERIFIED |
| Ex-coupon | none; section 2.2 [I] | same | n/a |

All values EUR. **CTZ:** the MEF no longer lists it among its current securities; conventions UNVERIFIED.

**Sources (Ministry of Economy and Finance, Treasury Department)**
- BTP: <https://www.dt.mef.gov.it/it/debito_pubblico/titoli_di_stato/quali_sono_titoli/btp/>: "Due giorni lavorativi, sia sul mercato primario che sul mercato secondario"; "Giorni effettivi/giorni effettivi per il calcolo del rendimento e dei dietimi".
- *Metodo di calcolo dei dietimi e delle cedole*: <https://www.dt.mef.gov.it/export/sites/sitodt/modules/documenti_it/debito_pubblico/titoli_di_stato/Metodo_di_calcolo_dei_dietimi_e_delle_cedole_dei_titoli_di_Stato.pdf>
  - "Se il pagamento della cedola coincide con un giorno festivo, sarà regolato il giorno lavorativo seguente senza l'aggiunta di dietimi".
  - Test case: 0.03/2 x 92/182 = 7.582418 per 1000. Primary accrued has 6 decimals per 1000; secondary has 5 per 100.
- CCTeu: <https://www.dt.mef.gov.it/it/debito_pubblico/titoli_di_stato/quali_sono_titoli/ccteu/>: "Giorni effettivi/360 (Modified Following Business Day Convention – unadjusted)".
- **Disagreement:** the accrued document gives plain *following* for coupons, the current CCTeu page *modified following*. The page is the current and specific one.
- BOT: <https://www.dt.mef.gov.it/export/sites/sitodt/modules/documenti_it/debito_pubblico/titoli_di_stato/BOT_-_Buoni_Ordinari_del_Tesoro_.pdf>; example issue decree <https://www.dt.mef.gov.it/export/sites/sitodt/modules/documenti_it/debito_pubblico/normativa_spalla_destra/Esempio_decreto_di_emissione_BOT.pdf>: "capitalizzazione semplice riferita all'anno di 360 giorni".

### 7. Spain (Bonos, Obligaciones, Letras)

| Item | Bonos, Obligaciones | Letras |
|---|---|---|
| Currency; coupon | EUR; annual [P, EFC] | EUR; none |
| Accrual | ACT/ACT: C = I x dc/dt, 2 decimals [P] | n/a |
| Yield | annual effective, compound in the last period too [P] | **simple ACT/360 up to one calendar year, compound over 360 beyond** [P] |
| Quote | clean ("ex-cupón") [P] | UNVERIFIED |
| Settlement | secondary T+2; primary T+3 / T+5 [P, EFC] | secondary T+2; primary T+3 [P, EFC] |
| Yield dates | theoretical dates, but the **final redemption uses the actual payment date** [P] | n/a |
| Payment day, calendar, end-of-month rule | UNVERIFIED | UNVERIFIED |
| Ex-coupon | none; section 2.2 [I] | n/a |

**Source:** Orden ECM/2/2026, art. 14, BOE 13 January 2026: <https://www.boe.es/boe/dias/2026/01/13/pdfs/BOE-A-2026-678.pdf>
- Letras: P = 100 / (1 + i d/360), or P = 100 / (1 + i)^(d/360) for a term over one natural year.
- Bonds: P = sum Fi / (1 + r)^(qi + di/Bi) - C, and R = ((1 + r)^n - 1) x 100.
> "Las fechas de vencimiento serán aquellas fechas teóricas…, excepto para el vencimiento … correspondiente a la fecha de amortización final de la emisión, en que se tomará como fecha de vencimiento la fecha real de pago"

Letras resolution of 2026: <https://www.boe.es/diario_boe/txt.php?id=BOE-A-2026-830>.

### 8. Netherlands (DSL, DTC)

| Item | DSL | DTC |
|---|---|---|
| Currency; coupon | EUR; annual [P, EFC] | EUR; none |
| Accrual | ACT/ACT ICMA [P] | ACT/360 [P] |
| Yield | UNVERIFIED | simple: price = nominal / (1 + r d / 36000) [P] |
| Settlement | T+2 since 6 October 2014 [P] | T+2 [P, EFC] |
| Payment day | next day on which TARGET **and equensWorldline** operate [P] | same [P] |
| Quote, end-of-month rule | UNVERIFIED | UNVERIFIED |
| Ex-coupon | none; section 2.2 [I] | n/a |

**Sources (Dutch State Treasury Agency)**
- Prospectus, DSL 15 July 2030: <https://english.dsta.nl/documents/2020/03/06/dsl-due-15-july-2030-dda>: "Interest will be calculated in accordance with section 250 of the ICMA Statutes… on an actual/actual basis".
- Prospectus, DTC 28 May 2027: <https://english.dsta.nl/documents/2026/12/09/dtc-28-may-2027>: "The uniform allotment interest rate multiplied by the actual number of days remaining until the date of redemption and divided by a factor of 36,000, plus 1".
- Settlement: <https://english.dsta.nl/subjects/settlement>.

### 9. Belgium (OLO, Treasury certificates)

| Item | OLO | Treasury certificate |
|---|---|---|
| Currency; coupon | EUR; annual [I: other lengths are called atypical] | EUR; none |
| Accrual | I = Y x i/100 x n/b, ACT/ACT; floating OLO n/360 [P] | ACT/360 [P] |
| Yield | UNVERIFIED | simple: C = Y / (1 + i/100 x n/360) [P] |
| Settlement | 2nd TARGET day after the auction [P]; secondary UNVERIFIED | T+2 [P] |
| Payment day, quote, end-of-month rule | UNVERIFIED | UNVERIFIED |
| Ex-coupon | none; section 2.2 [I] | n/a |

**Sources (Belgian Debt Agency):** OLO manual, August 2024: <https://www.debtagency.be/sites/default/files/content/download/files/procedure_olos_en.pdf>; certificates manual: <https://www.debtagency.be/sites/default/files/content/download/files/procedure_tcs_en.pdf>. Atypical coupons follow the Ministerial Decree of 12 December 2000, art. 2 §§3-4 (cited there, not read).

### 10. Austria (RAGB, ATB)

| Item | RAGB | ATB |
|---|---|---|
| Currency; coupon | EUR; annual [P] | EUR; none (programme allows other currencies: UNVERIFIED) |
| Accrual | ACT/ACT ICMA; floaters ACT/360, following [P] | ACT/360 [P, EFC only] |
| Yield | UNVERIFIED | formula UNVERIFIED |
| Settlement | T+2 [P, EFC] | auction T+2 [P] |
| Payment day | next BD, no further interest [P] | next Banking Day |
| Business day | clearing system + TARGET [P] | TARGET **and Vienna** [P] |
| Ex-coupon | none; section 2.2 [I] | n/a |
| Quote, end-of-month rule | UNVERIFIED | UNVERIFIED |

**Sources (OeBFA / OeKB), terms of 23 August 2023**
- Bonds: <https://www.oekb.at/en/dam/jcr:2263f121-b05d-4241-89d2-269f969c39e6/General%20Terms%20and%20Conditions%20of%20Austrian%20Government%20Bonds%20and%20Conditions%20of%20the%20Strip%20Programme%20from%2023%20August%202023.pdf>: "Interest Actual/Actual (ICMA) … payable annually in arrears".
- Bills: <https://www.oekb.at/en/dam/jcr:09f5d228-c829-45a2-92ec-635d6b4a7c77/ATB_General%20Terms%20and%20Conditions_2023_08_23_EN.pdf>.

### 11. Finland (RFGB, RFTB)

| Item | Serial bonds | Treasury bills |
|---|---|---|
| Currency; coupon | EUR; annual [P] | EUR and others; none |
| Accrual | ACT/ACT [P] | ACT/360 or ACT/365 **by currency** [P] |
| Yield | UNVERIFIED | simple: P1 = P0 / (1 + r1 t1/T) [P] |
| Settlement | auctions T+2, new syndicated bonds T+5 [P] | usually T+2 [P] |
| Payment day | UNVERIFIED | next day that is both a Helsinki BD **and** a TARGET day [P] |
| Ex-coupon | none; section 2.2 [I] | n/a |
| Quote, end-of-month rule | UNVERIFIED | UNVERIFIED |

**Sources (State Treasury):** <https://www.treasuryfinland.fi/funding/instruments/>; bill memorandum: <https://cdn.valtiokonttori.fi/wordpress/sites/5/2025/11/Treasury-bill-program_information-memorandum.pdf>.

### 12. Ireland

| Item | Treasury bonds | Treasury bills |
|---|---|---|
| Currency; coupon | EUR; annual, short first coupon used [P] | EUR; none |
| Accrual | ACT/ACT ICMA, unadjusted [P] | ACT/360 [P, EFC] |
| Yield | UNVERIFIED | quoted in yield [P, EFC]; formula UNVERIFIED (memorandum 403) |
| Settlement | T+2 [P]; syndication T+5 [P] | mostly T+2 [P, EFC] |
| Payment day | following, TARGET [P] | UNVERIFIED |
| Entitlement | register at close on the BD before payment [P] | n/a |
| Quote, end-of-month rule | UNVERIFIED | UNVERIFIED |

**Sources (NTMA)**
- Offering circular, 3.10% 2036: <https://www.ntma.ie/uploads/general/Final-Offering-Circular-3.10-Treasury-Bond-2036.pdf>: "'actual/actual ICMA' … with no adjustment to the interest calculations where 18 June is not a business day"; "as at close of business on the business day preceding the interest payment date".
- Term sheet, 14 January 2026: <https://www.ntma.ie/uploads/general/Final-Bond-Termsheet-Ireland-EUR-10yr.pdf>: "Settlement Date: 21 January 2026 (T+5) … Short first coupon on 18 Jun 2026. Following Business Day Convention … Actual/Actual ICMA".

### 13. Portugal (OT, BT)

| Item | OT | BT |
|---|---|---|
| Currency; coupon | EUR; annual, short first period used [P] | EUR; none |
| Accrual | ACT/ACT [P] | ACT/360 [P, EFC] |
| Yield | UNVERIFIED | formula UNVERIFIED |
| Settlement | auctions T+2, syndications T+5, secondary T+2 [P, EFC] | T+2 [P, EFC] |
| Payment day | next TARGET day, no additional interest [P] | UNVERIFIED |
| Ex-coupon | none; section 2.2 [I] | n/a |
| Quote, end-of-month rule | UNVERIFIED | UNVERIFIED |

**Source:** Aviso IGCP 5122/2015, OT 2.875% October 2025: <https://files.diariodarepublica.pt/2s/2015/05/090000000/1160911610.pdf>: "Base para cálculo de juros: Atual/atual". The IGCP instructions themselves could not be read (empty pages).

### 14. Greece (GGB, T-bills)

| Item | GGB | T-bills |
|---|---|---|
| Currency | EUR | EUR |
| Coupon, accrual | UNVERIFIED (extract: annual, ACT/ACT ICMA) | ACT/360 [P] |
| Yield | UNVERIFIED | formula UNVERIFIED |
| Settlement | T+2 at the Bank of Greece; **T+1 for exchange trades at Euronext Securities Athens** [S] | auction T+2 [P] |
| Payment day, calendar | UNVERIFIED (extract: following, Athens + TARGET) | UNVERIFIED |
| Ex-coupon | none; section 2.2 [I] | n/a |

**Sources**
- PDMA auction notice: <https://www.pdma.gr/en/announcements/t-bills-2/auction-of-13w-t-bills-56>: "The day count convention is ACT/360".
- Clearstream, 20 October 2026 [S]: <https://www.clearstream.com/clearstream-en/res-library/market-coverage/settlement-process-greece-1281158>.

### 15. European Union, EFSF, ESM

| Item | EU | EFSF | ESM |
|---|---|---|---|
| Currency; coupon | EUR; annual [S, mirror of the primary] | EUR; annual [P, EFC] | EUR; annual [P, EFC] |
| Accrual | ACT/ACT ICMA [S] | per final terms: ACT/ACT ICMA, 30/360, 30E/360, ACT/360 defined [P]; EFC says ACT/ACT | ACT/ACT [P, EFC] |
| Floaters | UNVERIFIED | ACT/360 defined [P] | UNVERIFIED (extract: ACT/360, modified following) |
| Payment day | following, unadjusted, TARGET [S] | TARGET, no further interest [P] | UNVERIFIED |
| Settlement | UNVERIFIED | auction T+2, syndication T+5, secondary T+2 [P, EFC] | same [P, EFC] |
| Bills | UNVERIFIED | ACT/360, T+2 [P, EFC]; formula UNVERIFIED | same |
| Ex-coupon | none; section 2.2 [I] | same | same |
| Yield, quote, end-of-month rule | UNVERIFIED | UNVERIFIED | UNVERIFIED |

**Sources**
- EU pricing supplement, 0% July 2026, read on a mirror: <https://www.oblible.com/Prospectus/www.oblible.com__EU000A3KTGV8.pdf>: "Actual/Actual (ICMA)", "Following Business Day, Unadjusted", "TARGET2".
- EFSF prospectus, June 2019: <https://www.esm.europa.eu/sites/default/files/efsf_prospectus_-_june_2019_update_final_0.pdf>.

### 16. Switzerland (Confederation bonds, GMBF)

| Item | Confederation bonds | Money-market claims (GMBF) |
|---|---|---|
| Currency; coupon | CHF; annual [I] | CHF; none |
| Accrual | **30/360** [S]; confirmed by the issuer's own accrued days [I] | UNVERIFIED |
| Yield | UNVERIFIED | formula UNVERIFIED |
| Quote | percent, accrued added [P, SIX] | UNVERIFIED |
| Settlement | SIX example T+2 [P]; auctions about 10 BD after [I] | UNVERIFIED (extract: two days) |
| Calendar | the currency's holiday calendar [P, SIX] | UNVERIFIED |
| Payment day | UNVERIFIED | UNVERIFIED |
| Ex-coupon | record date = payment date -1 [S]; ex on the payment date [P] | n/a |
| Missing dates | last day of the month [P, SIX] | n/a |

**Sources**
- SIX, *Guide to calculation of accrued interest* v5.0.1, 21 January 2025: <https://www.six-group.com/dam/download/the-swiss-stock-exchange/trading/trading-provisions/clearing-and-settlement/guide-to-calculation-of-accrued-interest-on-swxess.pdf>: no accrued interest when the "settlement date falls on an interest payment date (as bonds are 'ex coupon' then)".
- Clearstream, 29 May 2026 [S]: <https://www.clearstream.com/clearstream-en/res-library/market-coverage/securities-administration-switzerland-1280902>: coupon record date "Payment date -1"; "30/360 but there may be exceptions in line with the terms and conditions of the bonds".
- Federal Finance Administration auction notice: <https://www.efv.admin.ch/en/newnsb/5Uw09mM5fOtl>. Settlement 23 September 2026: 0.875% 24 June 2041 has 89 accrued days, 0.5% 30 May 2058 has 113. 30/360 gives 89 and 113; actual days would be 91 and 116. Usable as test cases.

### 17. Sweden (SGB, SSVX)

| Item | SGB | SSVX |
|---|---|---|
| Currency; coupon | SEK; annual, **first coupon full even if issued mid-period** [P] | SEK; none |
| Accrual | **30E/360** [P] | n/a |
| Yield | annual compounding, sum C / (1 + y)^(d/360 + k) [P]; same form in the last period [I] | simple: face / (1 + y d/360), actual days, **even at 371 days** [P] |
| Quote | **in yield** [P, EFC]; clean price rounded to 3 decimals | in yield [P, EFC] |
| Settlement | T+2 [P] | T+2 [P] |
| Payment day | next Banking Day, no adjustment [P] | UNVERIFIED |
| Calendar | also closed Midsummer's Eve, Christmas Eve, New Year's Eve [P] | same |
| Record date | set by the CSD, number not in the terms [P]; "usually is five days" before [S] | redemption date, or two Banking Days before, by account type [P] |
| Accrued after the record date | UNVERIFIED | n/a |

**Sources (Swedish National Debt Office)**
- General terms, 22 January 2014: <https://www.riksgalden.se/globalassets/dokument_eng/debt/terms/general-terms-and-conditions-for-government-bonds-and-inflation-linked-bonds.pdf>. SGB 1068 terms: "a full coupon is paid also on the first coupon date".
- Calculation examples: <https://www.riksgalden.se/globalassets/dokument_eng/debt/calculation/nominal-bonds-2023.pdf>, and `treasury-bills-2023.pdf` in the same folder. Good independent test figures.
- Clearstream, 4 April 2024 [S]: <https://www.clearstream.com/clearstream-en/res-library/market-coverage/securities-administration-sweden-1280930>: "For interest payments and maturity redemptions, pay date usually is five days after record date" (all securities; business or calendar days not said).

### 18. Norway (NGB, T-bills)

| Item | NGB | T-bills |
|---|---|---|
| Currency; coupon | NOK; annual; short first coupon used [P] | NOK; none |
| Coupon day count | **30/360 (unadjusted)** [P] | formula UNVERIFIED |
| Secondary-market accrual and yield | UNVERIFIED | UNVERIFIED |
| Settlement | two Banking Days [P] | UNVERIFIED |
| Payment day | next Banking Day, no compensation [P] | UNVERIFIED |
| Calendar | VPS settlement and banks open in Oslo [P] | UNVERIFIED |
| Entitlement | close of business two Banking Days before the coupon date [P] | n/a |
| Accrued in that window, quote, end-of-month rule | UNVERIFIED | n/a |

**Source:** information memorandum, NGB 09/2046, Norges Bank: <https://www.norges-bank.no/contentassets/f7537df2f68846dfae907824ffee15fd/ngb-09-2046-information-memorandum.pdf?v=12102026133108>
> "The registered holder … at close of business two Banking Days prior to the coupon date is entitled to the coupon payment"
> "last settlement date … is two Banking Days prior to maturity"

Check [I]: NGB 09/2031's first coupon, NOK 7.292 per 1000, is 12.5 x 210/360.

### 19. Denmark (DGB, T-bills)

| Item | DGB | T-bills |
|---|---|---|
| Currency; coupon | DKK; annual, **full first coupon** [P] | DKK; none |
| Accrual | ACT/ACT [P, EFC] | ACT/360 [P] |
| Yield | UNVERIFIED | simple: gain / days x 360 [P, terms of 2009] |
| Settlement | "at present two business days" [P] | T+2 [P] |
| Payment day | next Copenhagen BD, no adjustment [P] | UNVERIFIED |
| Record date | payment date -1 [S] | n/a |
| Quote, end-of-month rule | UNVERIFIED | UNVERIFIED |

**Sources (Danmarks Nationalbank)**
- DGB 2.00% 2028: <https://www.nationalbanken.dk/media/yhjntrvk/dk0009925265-dgb-200-per-cent-2028.pdf>: "covers an interest period of one year, adjustment being made on sale for accrued interest".
- Bills, December 2009: <https://www.nationalbanken.dk/media/1l4bglxn/treasury-bills-2009.pdf>.
- LuxCSD, 30 November 2015 [S], record date: <https://luxcsd.com/luxcsd-en/products-and-services/market-coverage/europe-t2s/denmark/1281628!addToPrintBasket>.

### 20. Poland

| Item | Fixed (PS, DS, WS) | Floating (WZ, PP, NZ) | Bills |
|---|---|---|---|
| Currency | PLN | PLN | PLN |
| Coupon | annual or semi-annual [P, EFC], per series | per letter of issue | none |
| Accrual | N x r x a / (D x F), actual days, 2 decimals [P] | compounded RFR x 365/c, 5-BD lookback [P] | ACT/360 [P, EFC] |
| Yield | UNVERIFIED | UNVERIFIED | formula UNVERIFIED |
| Quote | clean, accrued added [P] | same | UNVERIFIED |
| Settlement | T+2 [P, EFC] | T+2 [P, EFC] | T+2 [P, EFC] |
| Record date | PS, DS 2 BD; WS 2 or 3 BD [I] | WZ, PP 3 BD; NZ 2 BD [I] | n/a |
| Payment day, accrued after the record date, end-of-month rule | UNVERIFIED (table shows payment moved off non-working days) | same | UNVERIFIED |

**Sources (Ministry of Finance)**
- Regulation on Treasury bonds, consolidated (J. of Laws 2025, item 441), working translation: <https://www.gov.pl/attachment/58905f7f-3e50-41b0-abf9-a75b9f08c75c>. Record and payment dates are set by each letter of issue.
- Coupon table with record dates: <https://www.gov.pl/web/finanse/kupony>. Business days counted from record date to payment date: WS0428 and WS0447 have 22 April 2027 for the coupon of Sunday 25 April 2027 (2 BD); WS0429 and WS0437 have 21 April 2027 (3 BD).
- Bills regulation 2020/1148: <https://eli.gov.pl/eli/DU/2020/1148/ogl/pol/pdf>. No price formula in it.

**Holidays:** Act of 18 January 1951, consolidated J. of Laws 2020, item 1920: <https://eli.gov.pl/api/acts/DU/2020/1920/text.html>. Sundays, 1 and 6 January, Easter Sunday and Monday, 1 and 3 May, Pentecost, Corpus Christi, 15 August, 1 and 11 November, 25 and 26 December. **24 December added** by J. of Laws 2024, item 1965: <https://api.sejm.gov.pl/eli/acts/DU/2024/1965/text.html> (in force 1 February 2025 per press, so first observed in 2025).

### 21. Czechia

| Item | Fixed | Floating | Bills |
|---|---|---|---|
| Currency; coupon | CZK; annual [P] | CZK; semi-annual, 6-month PRIBOR [P] | CZK; none |
| Accrual | ACT/ACT ICMA [P]; older 30E/360 issues exist [P, EFC] | ACT/360 [P] | ACT/360 [P, EFC] |
| Yield | UNVERIFIED | UNVERIFIED | formula UNVERIFIED |
| Settlement | T+2 [P, EFC] | T+2 [P, EFC] | primary T+1, **secondary T+0** [P, EFC] |
| Payment day | next BD, no extra interest [P] | same | UNVERIFIED |
| Record date | **changed between issues**, below | per terms | n/a |
| Quote, accrued after the record date, end-of-month rule | UNVERIFIED | UNVERIFIED | UNVERIFIED |

**Sources (Ministry of Finance)**
- 5.30% 2025-2035: <https://mfcr.cz/assets/attachments/2025-09-04_Issuance-Terms-and-Conditions-of-Government-Bond-of-the-Czech-Republic-2025-2035.pdf>: holder "on the third business day prior to the relevant interest payment date".
- 5% 2022-2030: <https://www.mfcr.cz/assets/en/media/2022-08-04_Government-Bond-of-the-Czech-Republic-2022-2030.pdf>: record date **31 August for the 30 September coupon**. The 0.95% 2030 (94th issue) has 15 April for 15 May.
- The changeover was somewhere between the 2022 and 2025 issues. The exact issue is UNVERIFIED, and the date must be per bond.
- Floater 2026-2036: <https://mf.gov.cz/assets/attachments/2026-09-16_Issuance-Terms-and-Conditions-of-Government-Bond-of-the-Czech-Republic-2026-2036.pdf>. PRIBOR averaged over 5 BD.

**Holidays:** Act 245/2000 Sb.: <https://spcp.prf.cuni.cz/photos/PDF/245_2000%20Sb.pdf> (a university copy, as amended to 359/2015; later amendments not checked). State holidays: 1 January, 8 May, 5 and 6 July, 28 September, 28 October, 17 November. Other holidays: Good Friday, Easter Monday, 1 May, 24, 25 and 26 December.

### 22. Hungary

| Item | Fixed bonds | Floating | Discount bills (DKJ) |
|---|---|---|---|
| Currency; coupon | HUF; annual [P, EFC] | HUF; per terms | HUF; none |
| Accrual | ACT/ACT, 4 decimals [P] | bill/BUBOR-linked ACT/360; CPI- and bond-linked ACT/ACT [P] | n/a |
| Yield | annual effective, **compound "regardless of the length of the term-to-maturity"** [P] | same | simple: 100 / (1 + Ta d/360) [P] |
| Quote | net (clean) and gross, 4 decimals [P] | same | UNVERIFIED |
| Settlement | T+2 [P] | T+2 | T+2 |
| Payment day | next working day; theoretical dates used in the formulae [P] | same | same |
| Ex-coupon | last with the coupon: 2nd working day before actual payment [P] | same | n/a |

**Sources (ÁKK)**
- *Statement on financial calculations*, in force 18 October 2022: <https://documents.akk.hu/media/11fc0c6c-5437-4535-ae4b-041590130667.pdf>
> "the last time when a due payment may be taken into account is the second working day before the actual interest payment… On the one working day directly preceding the payment, the actual interest payment must be disregarded"
- The new accrual starts from the payment date. A long first period uses technical dates. The last trading day is the 2nd working day before maturity.
- Settlement: <https://documents.akk.hu/media/37d1623e-8de1-49a6-a7f2-b8e0df98afee.pdf>.

**Holidays:** Labour Code (Act I of 2012) §102(1), as replaced by Act LXXII of 2026: <https://njt.jog.gov.hu/jogszabaly/2026-72-00-00.0>. 1 January, 15 March, Good Friday, Easter Monday, 1 May, Whit Monday, 20 August, 23 October, 1 November, 24, 25 and 26 December. **24 December is new** (promulgated 13 November 2026). A yearly ministerial decree also swaps working days with Saturdays [S], so no fixed rule generates the calendar.

### 23. Romania

| Item | Benchmark bonds | Bills |
|---|---|---|
| Currency; coupon | RON (and EUR); annual [I]; EFC also lists semi-annual | RON; none |
| Accrual | ACT/ACT [P, EFC] | ACT/360 [P] |
| Yield | UNVERIFIED | **priced on a discount rate:** P = 1 - d r/360, Y = r/P [P] |
| Settlement | primary T+2; secondary **T+0 to T+n** [P, EFC] | same |
| Payment day | next working day, no interest; the bond cannot be traded meanwhile [P] | same |
| Reference date | RON 1 day, foreign currency 3 days before payment [P] | n/a |
| Quote, end-of-month rule | UNVERIFIED | UNVERIFIED |

**Sources**
- Order 2473/2023, art. 6: <https://static.anaf.ro/static/10/Anaf/legislatie/OMF_2473_2023.pdf>.
- Order 159/2025: <https://static.anaf.ro/static/10/Anaf/legislatie/OMF_159_2025.pdf>. Test case [I]: accrued 246.82 on the 6.30% 25 April 2029 at 5 February 2025 is 315 x 286/365.
- SaFIR rules, National Bank of Romania, August 2026: <https://www.bnr.ro/uploads/editor/83731745.pdf>: "In the case of coupon/interest payments … of RON-denominated issues, RD is one day prior to PD. In the case of foreign currency-denominated … RD is 3 days prior to PD".

**Holidays:** Labour Code (Law 53/2003) art. 139, read in a reproduction [S]: <https://www.rubinian.com/codul-muncii-titlul-3-capitolul-2-sectiunea-3-articolul-139>. 1, 2, 6, 7 and 24 January, **Orthodox** Good Friday, Easter Sunday and Monday, 1 May, 1 June, Orthodox Pentecost Sunday and Monday, 15 August, 30 November, 1, 25 and 26 December. 6 and 7 January came with Law 52/2023. ReGIS (payment system) rules, 16 November 2026: <https://www.bnr.ro/uploads/editor/234913097.pdf>: open daily "with the exception of Saturdays, Sundays and official national holidays".

### 24. Turkey

| Item | Fixed TRY bonds | Discounted bonds and bills |
|---|---|---|
| Currency; coupon | TRY; annual, semi-annual or quarterly [S] | TRY; none |
| Accrual | periodic coupon x days passed / days in the coupon period [P]; Clearstream says "Actual/365" [S]: **disagree** | n/a |
| Yield | compounded per coupon; **simple in the last period**; simple and compound both published [P] | annual **simple** yield: P = A / (1 + r days/365) [P] |
| Year basis | 365 for ACT/ACT and ACT/365, 364 for ACT/364, 360 for 30/360 [P] | per security |
| Quote | clean price [P] | simple yield [P] |
| Settlement | same or future value date [P]; **T+0 on exchange**, negotiable OTC [S] | same |
| Record date | payment date -1; ex-date = payment date [S] | n/a |
| Payment day, end-of-month rule | UNVERIFIED | UNVERIFIED |

**Sources**
- Borsa İstanbul, *Debt Securities Market Procedure*: <https://www.borsaistanbul.com/files/debt-securities-market-procedure.pdf>. Formula 7, last period: r = ((A + C_last) / dirty price - 1) x year basis / days to maturity. It also has formulae for irregular first and last coupons.
- Clearstream [S]: <https://www.clearstream.com/clearstream-en/res-library/market-coverage/settlement-process-turkey-1280834> and <https://www.clearstream.com/clearstream-en/res-library/market-coverage/securities-administration-turkey-1280842>.

**Holidays:** Law 2429: <https://www.mevzuat.gov.tr/mevzuatmetin/1.5.2429.htm>. 1 January, 23 April, 1 May, 19 May, 15 July, 30 August, 29 October (from 13:00 on the 28th), Ramazan (3.5 days) and Kurban (4.5 days), both **lunar and starting with a half day from 13:00**.

### 25. Israel

| Item | Shekel bonds (Shahar fixed, Gilon floating) | Makam |
|---|---|---|
| Currency; coupon | ILS; annual [P, Bank of Israel paper of 2006] | ILS; none, up to 1 year |
| Accrual | ACT/ACT [S] | UNVERIFIED |
| Yield, last period | UNVERIFIED | formula UNVERIFIED |
| Quote | UNVERIFIED | UNVERIFIED |
| Settlement | auctions T+1 [P]; secondary T+1 [S] | UNVERIFIED |
| Ex-date | equals the record date; payment "usually 15 days after record date for government bonds" [S] | n/a |
| First settlement without the coupon; accrued in the window | UNVERIFIED | n/a |
| Payment day, end-of-month rule | UNVERIFIED | UNVERIFIED |

**Sources**
- Ministry of Finance: <https://www.gov.il/BlobFolder/reports/domestic-government-bond-market/en/files-eng_Publications_DomesticGovernmentBondMarket.pdf>.
- Bank of Israel, zero-coupon curve paper: <https://www.boi.org.il/boi_files/Statistics/mns0603e_a.pdf>. Table: Shahar "Fixed, annual", Gilon "Floating, annual".
- Clearstream, 9 September 2024 [S]: <https://www.clearstream.com/clearstream-en/res-library/market-coverage/securities-administration-israel-1281466>: "Ex-date is equal to record date", on the settled position of the record date. That suggests a settlement *on* that date keeps the coupon, but the page does not say so.

**Holidays:** Bank of Israel Directive 402: <https://boi.org.il/media/gfudxcmt/402_et.pdf>. Not business days: Saturday, Rosh Hashanah (2 days), Yom Kippur and its eve, first day of Sukkot, Shemini Atzeret, Purim, first and seventh days of Passover, Independence Day, Shavuot, 9 Av. The payment system's 2027 calendar: <https://www.boi.org.il/media/bqqloeu2/zahav-holidays-2027-eng.pdf> (open **Sunday to Friday**, with short days). The stock exchange trades Monday to Friday since January 2026, and clears Sunday to Friday as before [P, #101]: "As of January 4th, 2026, the trading on TASE takes place Monday to Friday. Clearing takes place Sunday to Friday", <https://www.tase.co.il/en/content/knowledge_center/trading_vacation_schedule>. So the trading week differs from the settlement week.

### 26. International bonds (Eurobonds)

The ICMA rulebook is for members only and was **not read**.

| Item | Fixed, non-USD | Fixed, USD | Floating |
|---|---|---|---|
| Accrual | ACT/ACT ICMA [P] | UNVERIFIED (30/360) | UNVERIFIED (ACT/360) |
| Payment day | next following BD, period unadjusted [P]; **HKD and RMB are the exceptions** [P] | UNVERIFIED | UNVERIFIED (modified following, adjusted) |
| Settlement | T+2 since 6 October 2014 [P] | same | same |
| Record date | global notes: payment date -1 BD; physical registered notes: -15 [S] | same | same |
| Coupon frequency, calendar | per issue | per issue | per issue |
| Yield, quote, last period, end-of-month rule | UNVERIFIED | UNVERIFIED | UNVERIFIED |

**Sources**
- ICMA Primary Market Handbook, Appendix A5, March 2022: <https://www.icmagroup.org/assets/documents/ICMA-PMH-Appendix-A5-March-2022.pdf>
> "customary for … fixed-rate non-USD denominated bonds to apply the ICMA Actual/Actual day count"
> "a fixed-rate bond interest period … is not generally adjusted … just paid on the next following business day without adjustment"
- ICMA on T+2 (rules 221 and 222): <https://www.icmagroup.org/assets/documents/Regulatory/Market-Infrastructure/The-impact-of-T-plus-2-updated-091614.pdf>.
- Clearstream International [S]: <https://www.clearstream.com/clearstream-en/res-library/market-coverage/securities-administration-international-1281032>.
- The ICMA day-count rule is cited as 251 in the sources read (250 in the Dutch prospectus); a search extract gave 252 for a newer rulebook. Check the number before citing it in Javadoc.

---

### 27. What would break a simple parameterised model

1. **The ex-coupon boundary is not one number.** It needs a count, a day type, the date it counts from (scheduled or actual payment), and whether settlement *on* the date keeps the coupon. Poland and Czechia vary by issue, and older Czech bonds have a fixed calendar date.
2. **What accrued does in the window is a separate choice.** The UK goes negative; Hungary disregards the coupon; the rest is UNVERIFIED.
3. **The last period** is compound in the UK, Spain and Hungary, and simple in Turkey. For most euro markets it is UNVERIFIED.
4. **Bills differ in formula, not only in day count.** Romania uses a discount rate. Spain changes from simple to compound beyond one year, Sweden stays simple at 371 days. The UK uses 365.
5. **Yield dates may mix.** Spain uses theoretical dates but the actual date for the final redemption.
6. **First coupons:** full in Sweden and Denmark even when the first period is short; proportional in the UK, Ireland, Portugal and Norway.
7. **Coupon amount and accrual may use different day counts.** Italy pays equal halves and accrues ACT/ACT.
8. **Calendars can be joint:** Helsinki + TARGET, Vienna + TARGET, TARGET + equensWorldline.
9. **Conventions have dates:** T+1 on 11 October 2027; 24 December in Poland (2025) and Hungary (2026).
10. **Holiday rules that no fixed formula gives:** Hungarian day swaps, Turkish lunar holidays with half days, Israel's Hebrew calendar and Sunday-Friday payment week, Orthodox Easter in Romania.
11. **Settlement can depend on the venue:** Greece T+1 on exchange and T+2 at the Bank of Greece; Turkey T+0 on exchange.

---

## Part D. Asia-Pacific, Africa and the Gulf

All sources read 2026-12-28.

**How far each fact can be trusted**

- **[R]** read in the source document itself.
- **[2]** read, but a secondary source (dealer, vendor, ADB guide, blog, third-party code).
- **[X]** seen only as a search-engine excerpt of the named document. The site refused an automated fetch (403, 404 or blocked), so the wording was not checked in the document. Confirm by hand before citing it.
- **[D]** derived here from the facts beside it; the arithmetic or reasoning is given.
- **UNVERIFIED** not found in anything read.

"First date without the coupon" is a *settlement* date.

### What breaks a simple parameterised model

1. **Ex-coupon is not one number.** The units are calendar days (Australia, New Zealand, South Africa), business days (Singapore), or a close-of-previous-business-day record with no ex period (Taiwan, UAE, Japan book entry). The boundary differs too: South Africa and Singapore are ex *on* the ex/books-closed date, Australia and New Zealand only *after* the record date.
2. **Australia and New Zealand roll the record date back to the preceding business day**, so the ex period lengthens and needs a calendar.
3. **The final period changes the formula in two ways**: simple discounting on Act/365 (Australia, New Zealand, South Africa) or simple discounting on the coupon-period fraction (Singapore). Taiwan's published formula shows no switch.
4. **Australia's switch is at the record date of the second-last coupon**, not at the coupon date, and its `f` runs to the *business-day-adjusted* maturity.
5. **Korea discounts the broken first period simply in every period**, not only the last one [2].
6. **China: accrual day count depends on the venue** (interbank Act/Act; exchange Act/365 with 29 February not counted), not on the bond.
7. **India: coupons roll forward, but redemption rolls back** to the previous working day.
8. **Hong Kong Exchange Fund Notes: interest is adjusted** when a payment date rolls, and coupons are Act/365 on actual days, so they are unequal.
9. **Japan: accrued is Act/365 but the coupon is half the annual rate**, so accrued can exceed the coupon (183 or 184 days elapsed). Quoted yield is simple over the whole life, with a leap-day rule that switches at one year.
10. **Bills**: Singapore quotes a rate of *discount*; Australia, New Zealand, Hong Kong, India, Vietnam and Kenya use a simple *yield* on 365.
11. **UAE "30/360" is printed with D2=31 always becoming 30**, which is 30E/360, not the US rule.
12. **Kenya bonds: a 364-day year** [X].

---

### Japan (JGB, T-bill)

| Item | Convention | |
|---|---|---|
| Currency / frequency | JPY; semi-annual; T-bills at a discount | [R] 1 |
| Coupon amount | face x rate/100 x 1/2, every regular period | [R] 2 |
| Accrued | 100 x rate x elapsed days/365, then x face/100; elapsed days counted from the day *after* the previous coupon date to the settlement day (the same number as the date difference) | [R] 2, 3 |
| Accrued rounding | For the retail-bond early redemption: 7 decimals, truncated, then whole yen truncated [R] 5. For market trades: the same digits [X] 3; UNVERIFIED for ordinary JGBs in a document read | |
| Yield | **Simple yield**: `y = [c + (100-p)/T]/p x 100`, `p = (100 + cT)/(100 + yT) x 100`, p clean | [R] 4 |
| Yield time T | Act/365F if maturity is earlier than the one-year anniversary of settlement; otherwise Act/365 *No Leap* | [R] 4 |
| Compound yield | Also published. JSDA computes price from simple yield, then compound yield from price, always as if two coupons a year. The compound formula itself: UNVERIFIED | [R] 6 |
| Quotation | Simple yield, tick 0.001% | [R] 4, 6 |
| Price rounding from yield | UNVERIFIED in a primary source. A forum thread says price and yield are truncated to 3 decimals [X, 2] | |
| Settlement | T+1 since 2018-05-01 (T+2 from 2012-04-23) | [R] 1 |
| Payment on a holiday | Next business day; no adjustment of interest is mentioned; Bank of Japan holidays | [R] 2, 7 |
| Ex-coupon | None found for ordinary JGBs. Interest goes to balances at the close of the business day *before* the payment date. The only suspension in the current rules is for "special" registered JGBs (7 business days before to the business day before). First date without the coupon: the payment date | [R] 7, [D] |
| Older rule | A transfer suspension of about 2 business days before the coupon existed in 2001; its abolition date is UNVERIFIED | [R] 8 |
| Roll / EOM | UNVERIFIED | |
| T-bill | JSDA: quoted in simple yield, price computed from it. Day count and formula UNVERIFIED | [R] 6 |

Quotes
- MOF (1): "In the JGB market, yields are generally expressed as 'simple interest yields'". Settlement "was shortened to T+2 on April 23, 2012, and to T+1 on May 1, 2018".
- MOF notice 284 (2): "支払期が銀行休業日に当たるときは、その翌営業日に支払う（償還期限について同じ。）"; accrued "前利子支払期日の翌日から…発行日までの経過日数（利子支払期日が発行日と同日になる場合には、零。）／365".
- JSDA (3): "100 円×年利率×（経過日数÷365）＝Ａ　Ａ×（売買額面総額÷100）＝Ｂ".
- Japannext (4): "Actual/365 Fixed—when the maturity date is earlier than the one-year anniversary of the settlement date"; "Actual/365 No Leap Year—cases other than the above".
- BOJ (5): elapsed days of 182 or fewer use days/365, and **183 days uses 1/2**. This is for retail JGB redemption. Whether market trades cap accrued at the coupon is UNVERIFIED (a forum thread says they do [X, 2]).
- BOJ (7): "利付国債の利払日の前営業日の日本銀行の振替業が終了した後、その終了した時点における…残高に基づき".

Sources
1. *Debt Management Report 2026*, Ministry of Finance: https://www.mof.go.jp/english/policy/jgbs/publication/debt_management_report/2026/esaimu2026.pdf
2. Ministry of Finance Notice 284 (2026-10-14): https://www.mof.go.jp/jgbs/reference/kokuji_jgbs/KO-20261014-0284-14.pdf
3. Accrued interest in OTC bond trades, JSDA: https://www.jsda.or.jp/shijyo/seido/jishukisei/web-handbook/106_saiken/files/106_saiken_kisoku-01.pdf
4. *Trading Rules (Bonds)* 2.01, Japannext (a trading venue), 2026-04-28: https://www.japannext.co.jp/pub_data/pub_onboarding/JNX_Trading_Rules_Bonds_2.01_EN.pdf
5. 計算式, Bank of Japan: https://www5.boj.or.jp/furiketsu/kitei/4/fkitei04-2.pdf
6. Reference statistical prices, JSDA: https://market.jsda.or.jp/shijyo/saiken/baibai/kehai2/seido.html and .../kehai2/files/happyouseido(syousai).pdf
7. 国債振替決済制度に関する規則 (arts 2, 22 and suppl. 4), Bank of Japan: https://www.boj.or.jp/paym/jgb_bes/data/fyoryo02.pdf
8. 2001 notice, Bank of Japan: https://www.boj.or.jp/note_tfjgs/jgs/set0104a.htm

---

### Australia (Treasury Bonds, Treasury Notes)

aofm.gov.au refuses automated fetches (403). AFMA's conventions, which reproduce the AOFM formulae, were read in full.

| Item | Convention | |
|---|---|---|
| Currency / frequency | AUD; semi-annual | [R] 1, 3 |
| Quotation | Yield (semi-annual YTM), "not a price basis" | [R] 1 |
| Accrual / yield | f/d, actual days in the half year ending on the next coupon date; semi-annual compounding. The formula gives the *gross* price; a separate accrued formula: UNVERIFIED | [R] 1 |
| Cum | `P = v^(f/d) [g(1 + a_n) + 100 v^n]` | [R] 1 |
| Ex-interest | `P = v^(f/d) [g a_n + 100 v^n]`. The gross price has no next coupon, so accrued is negative | [R] 1, [D] |
| Near maturity 1 | From the record date of the second-last coupon to that of the final coupon: `P = (100 + g)/(1 + (f/365) i)`, i the *annual* yield | [R] 1 |
| Near maturity 2 | After the final record date: `P = 100/(1 + (f/365) i)` | [R] 1 |
| f near maturity | To the next business day if maturity is not a business day | [R] 1 |
| Rounding | Gross price per 100 to 3 decimals. AOFM leaves *indexed* bonds unrounded in the final ex-interest period [X]; AFMA states no exception | [R] 1 |
| Settlement | T+2; near-maturing bonds same day if dealt before noon, otherwise next business day | [R] 1 |
| Business days | NSW bank business days (Sydney) | [R] 1 |
| Payment on a holiday | Next business day | [R] 3 |
| Record date | Close of business 8 calendar days before the coupon date, or the preceding business day | [X] 4, [R, 2] 3 |
| Ex period | After the record date, up to and including the coupon date | [X] 5 |
| **First date without the coupon** | The day after the record date: 7 calendar days before the coupon, **or earlier when the record date rolls back** over a weekend (AOFM's own examples have record dates 9 and 10 days before) | [D] from 4, 5 |
| Coupon day | 15th or 21st of the month. Month-end rule: does not arise in the bonds listed | [R] 3 |
| Treasury Notes | `P = 100/(1 + (f/365) i)`; settlement amount to the nearest cent, half up | [X] 6 |

Quotes
- AFMA: "calculated using the AOFM treasury bond pricing formula with the gross price rounded to three decimal places"; "If the maturity date falls on a weekend or other non business day the proceeds date (ie. the next business day) is used in the calculation of f."
- AOFM Information Memorandum [X]: "The period after the Record Date up to and including the next Coupon Interest Payment Date."
- AOFM [X]: "The ex-interest period for Treasury Bonds is seven calendar days."

Watch for: exchange-traded units (eTBs) have a different ex-date, 2 calendar days before the record date (3).

Sources
1. *Long Term Government Debt Securities Conventions*, AFMA, July 2020: https://fxglobalcoderegister.afma.com.au/standards/market-conventions/Long%20Term%20Government%20Debt%20Securities%20Conventions.pdf ; the July 2023 edition has the same formulae, rounding and T+2: https://www.afma.com.au/getattachment/Standards/Market-Conventions/Sections/Content/Long-Term-Government-Debt-Securities-Conventions-2023-07.pdf?lang=en-AU
2. *IRD Pricing Guide*, ASX, 2025 (same formula with a coupon switch `c`, attributed to the RBA): https://www.asx.com.au/content/dam/asx/participants/derivatives-market/ird/ird-pricing-guide.pdf
3. *Australian Government Bond Handbook* (exchange-traded guide, c. 2013), Westpac copy: https://sharetrading.westpac.com.au/media/80839/guide_to_exchange_traded_australian_government_bonds.pdf
4. Term sheet, 5.50% June 2057, AOFM: https://www.aofm.gov.au/sites/default/files/2026-11-20/5706%20%20Term%20Sheet%20-%20June%202057%20-Treasury%20Bond.pdf ; Treasury Indexed Bonds page: https://www.aofm.gov.au/securities/treasury-indexed-bonds
5. Treasury Bonds Information Memorandum, AOFM: https://www.aofm.gov.au/media/228 ; https://www.aofm.gov.au/securities/treasury-bonds
6. https://www.aofm.gov.au/securities/treasury-notes ; Treasury Note Information Memorandum, August 2020

---

### New Zealand (nominal bonds, Treasury Bills)

| Item | Convention | |
|---|---|---|
| Currency / frequency | NZD; semi-annual, half the annual rate | [R] 1 |
| Day count | "Actual/Actual". Checked: 0.75 x 133/184 = 0.5421195652, the printed accrued | [R] 2, [D] |
| Yield | Semi-annual compounding, broken period a/b actual days | [R] 1 |
| Price | Settlement price on a yield basis = gross amount, with `c` = 0 or 1 on the next coupon | [R] 1 |
| **Last period** | One coupon date left: `N(1 + r)/(1 + i n/365)`, simple, Act/365, i the annual yield. This formula has no `c`; transfers stop at the final record date | [R] 1 |
| Zero yield | A separate formula: `N(1 + r(c + n))` | [R] 1 |
| Rounding | Total to the nearest cent, half up. No rounding of the price per 100 | [R] 1 |
| Settlement | Tender: bonds T+3, bills T+1 [R] 3. Secondary market: UNVERIFIED | |
| Business days | Wellington banks. For bills' record date, Auckland too | [R] 1, 4 |
| Payment on a holiday | Next business day, no extra interest ("Following, no adjustment") | [R] 1, 2 |
| Record date | Close of business on the 10th (calendar) day before, or the preceding business day | [R] 1 |
| **First date without the coupon** | The day after the record date: 9 calendar days before the coupon, earlier if the record date rolls back. The coupon date itself is cum the *next* coupon | [D] from 1 |
| Accrued when ex | Not stated separately. With c = 0 the gross price has no next coupon, so accrued is negative | [D] |
| Bills | `N/(1 + i n/365)`, to the nearest cent | [R] 4 |

Quote (1): "c = where the Settlement Date is after the Record Date and up to, but not including, the next Coupon Interest Payment Date 'c' has the value of 0, otherwise 'c' has the value of 1".

**Inconsistency inside the source:** the next paragraph says "during the period *from* the Record Date up to, but not including, the Coupon Interest Payment Date will be on an ex-coupon interest basis". Clause 2 and the definition of `c` both say "after", and the record is taken at close of business, so "after" is the reading used here.

Sources
1. *Government Bonds Information Memorandum*, effective 2025-11-05, NZDM: https://debtmanagement.treasury.govt.nz/sites/default/files/2025-11/nz-govt-nominal-bonds-information-memorandum-5nov25.pdf (the 2013 edition has the same rules)
2. Term sheet, 15 May 2031, NZDM: https://www.nzdmo.govt.nz/sites/default/files/nominal-bond-term-sheet-2031.pdf
3. *Operating Rules and Guidelines*, 2024-07-01, NZDM: https://debtmanagement.treasury.govt.nz/sites/default/files/2024-07/nz-govt-securities-operating-rules-and-guidelines-01July2024.pdf
4. *Treasury Bills Information Memorandum*, 2024-11-05, NZDM: https://debtmanagement.treasury.govt.nz/sites/default/files/2024-11/nz-govt-treasury-bills-information-memorandum-5nov24.pdf

---

### China (book-entry CGB)

| Item | Convention | |
|---|---|---|
| Currency / frequency | CNY. **Both exist**: annual on the 2-year and 5-year issues read [R, republished] 3; semi-annual on another 2026 issue [X] | |
| Accrued, interbank | `AI = C/f x t/TS`, TS = actual days in the current coupon period, 29 February counted (Act/Act) | [R] 1 |
| Accrued, exchange | rate/365 x days, with **29 February not counted** | [R] 1, 2 |
| Irregular period | `AI = C x t/TY`, TY = days in the current interest year | [R] 1 |
| Zero / discount | `AI = (100 - issue price)/T x t` | [R] 1 |
| Yield | Compounded at the coupon frequency, w = D / actual days in the current period | [2] 4 |
| **Last period** | Simple. Denominator: 365 in the pre-2007 rule [2] 4. The PBoC 2007 No. 200 notice's text and its denominator: UNVERIFIED | |
| Quotation | Clean price; settles at clean plus accrued | [R] 2 |
| Rounding | Exchange: 8 decimals per 100, then 2 decimals (half up) on the statement. Interbank: UNVERIFIED | [R] 2 |
| Settlement lag, calendar | UNVERIFIED | |
| Payment on a holiday | Rolled forward ("节假日顺延"); adjustment of interest not stated | [R, republished] 3 |
| Ex-coupon, EOM | UNVERIFIED | |

**Rule changes**
- 2001: Act/365 without 29 February in *both* markets.
- 2007 (PBoC [2007] No. 200): interbank moves to Act/Act.
- From 2020-09-21: ChinaBond used each bond's documented basis.
- March 2025: ChinaBond proposed to decide by *venue* (interbank counts 29 February, exchange does not). It was a consultation draft; whether it was adopted is UNVERIFIED.

Quotes
- ChinaBond (1): "对于在银行间债券市场流通的债券…TY、TS和t均使用实际天数，即考虑闰年的2月29日"; "对于在交易所债券市场流通的债券…均不考虑闰年的2月29日".
- SSE (2): "1年按365天计算，闰年2月29日不计算利息".

**Conflict on the end day:** SSE's Q&A says the displayed accrued includes the trading day itself; the 2001 notice counts to the delivery day.

Sources
1. 附息式债券估值的应计利息计算方法修订方案 (征求意见稿), ChinaBond Pricing Center, 2025-03-07: https://www.chinabond.com.cn/zzsj/zzsj_zzjgcp/zzjgcp_cpdt/cpdt_zzgz/202503/P020250307592016136428.pdf
2. SSE Q&A: http://www.sse.com.cn/aboutus/mediacenter/hotandd/c/c_20150912_3988250.shtml ; the 2001 MoF/PBoC/CSRC notice, ICBC copy: https://icbc.com.cn/page/721852475778039849.html
3. MoF issue notices, newspaper copies: https://cbgc.scol.com.cn/news/7696405 , https://cbgc.scol.com.cn/news/7850450 , https://news.bjd.com.cn/2026/04/13/11685105.shtml
4. Blog copy of the pre-2007 interbank method: https://blog.sina.com.cn/s/blog_7202082f0100vp29.html

---

### Hong Kong (Exchange Fund Bills and Notes, HKSAR bonds)

| Item | Convention | |
|---|---|---|
| Currency / frequency | HKD; notes semi-annual | [R] 1 |
| Coupon | Actual days in the interest period / 365, to the nearest cent, half up. **Coupons are unequal** | [R] 1 |
| Accrued | From the last payment date to settlement; clean price quoted. Day count for trades follows the programme's Act/365 | [R] 1, 3, [D] |
| Yield formula and last period | UNVERIFIED. HKMA publishes price/yield tables, not a formula | |
| Rounding | Tender price 2 decimals. Fixing: price 2 decimals, yield 3 | [R] 1, 4 |
| Settlement | Tender T+1; secondary market UNVERIFIED | [R] 1 |
| Business day | Excludes Saturday | [R] 2 |
| **Payment on a holiday** | Next business day, **interest adjusted**; later dates unchanged. Bills roll too, with *no* extra interest | [R] 1, 2 |
| Ex-coupon | None mentioned; UNVERIFIED | |
| Bills | `P = F/(1 + D/365 x Y/100)`, nearest cent, half up | [R] 2 |
| HKSAR institutional bonds | Semi-annual in arrear; dates "subject to adjustment"; T+1 from tender. Day count: UNVERIFIED (hkgb.gov.hk did not resolve) | [R] 5 |

Quote (1, para 37): "the interest payable will be adjusted to include interest accrued during the deferred period".

Sources
1. *Exchange Fund Note Programme Information Memorandum*, HKMA: https://www.hkma.gov.hk/media/eng/doc/key-functions/finanical-infrastructure/debt-market-development/EFN_program_eng.pdf
2. *Exchange Fund Bills Information Memorandum*, June 2026, HKMA: https://www.hkma.gov.hk/media/eng/doc/key-functions/financial-infrastructure/debt-market-development/EFB_Eng_June_2026.pdf
3. Programme page ("Semi-annually (Actual/365)"): https://www.hkma.gov.hk/eng/key-functions/money/linked-exchange-rate-system/components-of-the-monetary-base/exchange-fund-bills-notes-programme/
4. Indicative Pricings Reference Manual, January 2022: https://www.hkma.gov.hk/media/eng/doc/key-functions/financial-infrastructure/debt-market-development/operating_manual.pdf
5. https://www.hkma.gov.hk/eng/news-and-media/press-releases/2026/06/20260617-4/

---

### Singapore (SGS bonds, T-bills)

| Item | Convention | |
|---|---|---|
| Currency / frequency | SGD; semi-annual | [R] 1 |
| Day count | Act/Act (days in the coupon period); T-bills Act/365 | [R] 1 |
| Yield | "US method of semi-annual interest compounding" | [R] 1 |
| **Last period** (6 months or less) | Simple, on the *coupon-period fraction*, not 365: `P = 100(RV + CPN/2)/(100 + (DSM/E)(Y/2)) - (CPN/2)(DCS/E)` | [R] 1 |
| Quotation | Clean price in steps of 0.01; when-issued on yield, prices to 3 decimals | [R] 1 |
| Rounding | Trade amounts to the cent, half up. Per 100, the examples round accrued to 2 decimals | [R] 1 |
| Settlement | T+1; auctions T+3 [X] | [R] 1 |
| Payment on a holiday | Next business day | [R] 1, 2 |
| Coupon day | 1st or 15th (2019 rules); now "the first day of the month" (web page) | [R] 1, 2 |
| Ex-coupon | 3 business days before the coupon date; **accrued is negative** | [R] 1, 2 |
| **First date without the coupon** | The ex-interest date itself. The example settles on the ex date, 12 May 1998, for a 15 May coupon, and has accrued -0.04 | [R] 1 |
| Irregular first coupon | CPN/2 x DIF/E, short or long, one E for the whole period | [R] 1 |
| T-bill | **Rate of discount**: `P = 100 - M x R/365`; price to 3 decimals | [R] 1 |

Sources
1. *SGS Rules and Market Practices* 2019, sections 3, 7, 8 and Appendix I: https://www.mas.gov.sg/-/media/MAS/SGS/SGSRulesMktPractices-2019.pdf (a later edition was not found)
2. *Receiving Coupon and Principal Payments*, MAS: https://www.mas.gov.sg/bonds-and-bills/investing-in-singapore-government-securities/Receiving-Interest-Payments-for-SGS : "SGS bonds trade ex-coupon 3 working days before the coupon date".

---

### South Korea (KTB)

No KRX or Bank of Korea document with the formula could be read (KRX refused, 403).

| Item | Convention | |
|---|---|---|
| Currency / frequency | KRW; every six months | [R] 1 |
| **Yield** | Broken first period *simple*, whole periods compounded semi-annually: `P = 1/(1 + (r/2)(d/t)) x [sum_{i=0}^{n-1} (c/2)/(1+r/2)^i + 100/(1+r/2)^(n-1)]`, d/t actual days in the period | [2] 3, 4 |
| Last period | The same formula with n = 1: simple | [D] |
| Quotation | KRX: price with yield; OTC: yield with price | [R] 2 |
| Settlement | T+1, KRX and OTC | [R] 2 |
| Accrued | Act/actual days in the period in [2] 4. An ADB guide says "actual/365" for the market [X]. **They disagree**: UNVERIFIED | |
| Principal on a holiday | Following business day. The ADB guide's next sentence contradicts it; treat as unclear | [2] 5 |
| Rounding, ex-coupon, EOM, coupon on a holiday | UNVERIFIED | |

Sources
1. https://www.bok.or.kr/eng/main/contents.do?menuNo=400111
2. *Secondary Market*, Ministry of Economy and Finance: https://ktb.moef.go.kr/eng/scdMkts.do
3. kwFI, citing KRX derivatives rules, annex 9: https://www.kwfixedincome.co.kr/fixedincome/futures_theoretical_price/
4. Third-party code, citing the Bank of Korea issue notice: https://github.com/sejeans/bond-calculator
5. ADB Bond Market Guide 2018, ch. 3: https://asianbondsonline.adb.org/documents/abmg/abmf_kor_bmg2018-chp3.pdf

---

### India (dated G-Sec, T-bill)

| Item | Convention | |
|---|---|---|
| Currency / frequency | INR; half-yearly | [R] 1 |
| Day count | 30/360 for accrual and yield; RBI points to Excel basis **4 (European)**. 28/29 February is not raised to 30 [X] 2 | [R] 1 |
| Accrued example | 8.83% 2023, 25 Nov 2013 to 30 Jan 2014: 65 days, 1.5943 | [R] 1 |
| Yield | Semi-annual compounding. Last-period rule: UNVERIFIED | [R] 1 |
| Quotation / rounding | Clean price. The example keeps accrued to 4 decimals; a rule: UNVERIFIED | [R] 1 |
| Settlement | T+1; foreign portfolio investors may use T+2 OTC | [R] 1 |
| **Payment on a holiday** | Coupon: next working day. **Redemption: previous working day** | [R] 1 |
| Shut period | 1 day, for securities in SGL accounts; the security *cannot be traded*, so it is not an ex-coupon period. The day itself: UNVERIFIED | [R] 1 |
| T-bill | `Y = (100-P)/P x 365/D x 100` (91-day, simple) | [R] 2 |

Quote (1): "if the maturity date falls on a Sunday or a holiday, the redemption proceeds are paid on the previous working day".

Sources
1. *Government Securities Market in India - A Primer* (FAQ), RBI: https://www.rbi.org.in/scripts/faqview.aspx?id=79 (Q 1.4, 16, 17, 22, 24, 25)
2. The same primer as a PDF, FIMMDA copy (Q 26): https://fimmda.org/uploads/general/Government_Securities_Market_in_India_A_Primer.PDF

---

### Indonesia (SUN / Obligasi Negara)

| Item | Convention | |
|---|---|---|
| Currency / frequency | IDR; semi-annual in the fixed-rate examples; the formula takes n per year | [R] 1, 2 |
| Accrued | `N x c/n x a/E`, Act/Act | [R] 1 |
| Yield | Compounded n times a year, exponent d/E, price = PV minus accrued. No separate last-period formula shown | [R] 2 |
| Yield step | 5 decimals, multiples of 1/32 | [R] 2 |
| **Rounding** | Clean price and accrued *each* rounded to a whole rupiah per unit of IDR 1,000,000; **exactly 50 sen rounds down** | [R] 1, 2 |
| Zero coupon | `N/(1+i)^(D/365)` | [R] 2 |
| Settlement, holiday payment, ex-coupon | UNVERIFIED | |

Quote (1): "apabila dibawah dan sama dengan 50 (lima puluh) sen dibulatkan menjadi nol".

Whether these annexes are still in force is UNVERIFIED (PMK 111/2024 covers recording, clearing and settlement).

Sources
1. PMK 95/PMK.08/2014, annex: https://jdih.kemenkeu.go.id/api/download/fulltext/2014/95~PMK.08~2014Perlamp.pdf
2. PMK 50/PMK.08/2008, annex II: https://peraturan.bpk.go.id/Download/245272/PERMEN_KEU_50PMK082008_2008_L2.pdf

---

### Malaysia (MGS / MGII)

| Item | Convention | |
|---|---|---|
| Currency / frequency | MYR; semi-annual | [R] 1 |
| Accrued | `FV x C/200 x V/E`, Act/Act on the 6-month period | [R] 1 |
| **Long first period** | Split in two: `C/200 x (X/N + V/E)`, each part over its own notional period | [R] 1 |
| Short first period | `C/200 x V/E` | [R] 1 |
| Settlement | "value spot", 2 business days (when-issued trades) | [2] 2 |
| Price formula, last period, rounding, holiday, ex-coupon | UNVERIFIED (bnm.gov.my refused, 403) | |

Sources
1. *MGS and GII Irregular Coupon/Profit Calculation*, Bank Negara Malaysia, 2026-06-19, through BIX: https://bixmalaysia.com/news-announcements/announcement-details?id=81521 (attachment)
2. ADB Bond Market Guide 2016, ch. 3: https://asianbondsonline.adb.org/documents/abmg/abmf_mal_bmg2016-chp3.pdf

---

### Thailand

| Item | Convention | |
|---|---|---|
| Currency | THB. Frequency of the fixed-rate bonds: UNVERIFIED | |
| Day count | Act/365; clean price to 6 decimals | [X] 2 |
| Settlement | T+2 (bonds through the Bank of Thailand registry or TSD) | [2] 3 |
| Payment on a holiday | Next working day (Bank of Thailand holidays) | [R] 1 |
| **Book closing** | Coupon bonds **10 days**, savings bonds 30, THOR floaters 5, before the coupon. Paid to the owner registered on the last working day *before* the book-closing date | [R] 1 |
| First date without the coupon | The book-closing date, by that wording. Whether the 10 are calendar days: UNVERIFIED | [D] |
| Accrued when ex, formula, last period | UNVERIFIED (thaibma.or.th blocks automated reading) | |

Quote (1): "registered as the owner on the last working day before book closing date". The day counts are in images on the page ("10 Days").

Sources
1. *Bond Interest and Principal Payment Services*, Bank of Thailand: https://www.bot.or.th/en/our-services/bond-and-debt-securities-services/bond-interest-and-principal-payment-services.html
2. ThaiBMA *Bond Tutor*: https://www.thaibma.or.th/EN/Education/Bond_Tutor/MarketOverview.aspx/1000 ; to read by hand: https://www.thaibma.or.th/EN/Rule/Convention.aspx
3. ADB Bond Market Guide 2016, ch. 3: https://asianbondsonline.adb.org/documents/abmg/abmf_tha_bmg2016-chp3.pdf

---

### Taiwan (central government bonds)

| Item | Convention | |
|---|---|---|
| Currency / frequency | TWD; **annual** (10-year read) | [R] 3 |
| Accrued | Actual days, first day in, last day out. The formula's D is the actual days in the current period; the accrued *denominator* is UNVERIFIED | [R] 1, 2 |
| Yield | Compounded f times a year; broken period D'/D. The general formula allows an annual coupon with a different compounding frequency | [R] 1 |
| Last period | A simple-interest formula is printed only for bonds with a final stub; none for ordinary bonds | [R] 1 |
| Quotation | Yield or price per 100, tick 0.0001 | [R] 2 |
| **Rounding** | Clean amount on the trade's face to whole dollars, accrued to whole dollars, separately; price per 100 to 4 decimals; no intermediate rounding | [R] 1 |
| Settlement | T+2 | [R] 2 |
| Record | Balance at the close of the business day before the payment date | [R] 3, 4 |
| **First date without the coupon** | The payment date: a trade on the second business day before it (T+2) does not get the coupon. No negative accrued | [R] 5, [D] |
| Payment on an ordinary holiday | UNVERIFIED (only disaster closures are covered in what was read) | |

Quotes: TPEx (1): "計算過程中所有小數位數均予保留，於最後算出除息價格後再四捨五入至整數位"; TWSE (5): "付息日前第二營業日成交者，其買進央債應付價金，不含當次付息部分".

Note: "除息價格" and "除息交易" here mean *clean price*, not ex-coupon.

Sources
1. 櫃檯買賣債券殖利率與百元參考價格換算公式, TPEx: https://www.tpex.org.tw/storage/bond_download/OTC%E5%82%B5%E5%88%B8%E5%83%B9%E6%A0%BC%E6%8F%9B%E7%AE%97%E5%85%AC%E5%BC%8F.pdf
2. Bond market introduction, TPEx: https://www.tpex.org.tw/web/bond/knowledge/system/baintro.php?l=en-us
3. Issue terms, 10-year, October 2026, news copy: https://tw.stock.yahoo.com/news/115%E5%B9%B4%E5%BA%A6%E7%94%B2%E9%A1%9E%E7%AC%AC9%E6%9C%9F%E4%B8%AD%E5%A4%AE%E6%94%BF%E5%BA%9C%E5%BB%BA%E8%A8%AD%E5%85%AC%E5%82%B5%E6%A8%99%E5%94%AE%E6%97%A510-20-001300525.html
4. Central bank book-entry rules: https://www.law.cbc.gov.tw/Law/ShowContent?LawID=LA06D004008&LawNO=36000&LawNO3=0&LawNO4=0
5. TWSE central government bond trading rules: https://twse-regulation.twse.com.tw/m/LawContent.aspx?FID=FL007075

---

### Philippines (FXTN, RTB)

| Item | Convention | |
|---|---|---|
| Currency / frequency | PHP; FXTN semi-annual, Retail Treasury Bonds quarterly | [X] 1 |
| Day count | 30/360 | [X] 1 |
| Payment on a holiday | Next business day, no adjustment | [X] 1 |
| Quotation | Yield, or clean price to 4 decimals | [2] 2 |
| Settlement | Auction T+2, OTC T+0 (2017 guide) | [2] 2 |
| Formula, last period, ex-coupon, T-bill | UNVERIFIED | |

Sources
1. RTB 32 Notice of Offering, Bureau of the Treasury (returned an empty page): https://www.treasury.gov.ph/wp-content/uploads/2026/09/v2-RTB-32_Notice-of-Offering.pdf ; news reports of FXTN terms: https://www.philstar.com/business/2025/04/16/2436299/government-borrows-p135-billion-fixed-rate-t-notes
2. ADB Bond Market Guide 2017: https://asianbondsonline.adb.org/documents/abmf_phi_bond_market_guide_2017.pdf

---

### Vietnam

| Item | Convention | |
|---|---|---|
| Currency / frequency | VND; k payments a year, set per bond. The usual k: UNVERIFIED | [R] 1 |
| Day count | d and E actual days (Act/Act on the period). The formula images did not survive extraction | [R] 1 |
| Price | Gross price from yield, to the nearest dong | [R] 1 |
| **First date without the coupon** | The day *after* the record date: "on or before" the record date is cum, "after" is ex. How many days the record date precedes the coupon: UNVERIFIED | [R] 1 |
| Payment on a holiday | Next business day | [R] 1 |
| Settlement | Issue T+1 [R] 1; secondary T+1 [2] 2 | |
| T-bill | Price to the nearest dong, rate on 365 days, actual days | [R] 1 |

In force today: UNVERIFIED.

Sources
1. Circular 111/2018/TT-BTC, arts 12 and 23 ff., English copy: https://english.luatvietnam.vn/circular-no-111-2018-tt-btc-dated-november-15-2018-on-ministry-of-finance-on-providing-guidelines-for-issuance-and-settlement-of-government-debt-ins-169482-doc1.html
2. ADB Bond Market Guide 2018, ch. 3: https://asianbondsonline.adb.org/documents/abmg/abmf_vie_bmg2018-chp3.pdf

---

### South Africa (RSA fixed-rate bonds)

jse.co.za refuses automated fetches, so the **JSE Bond Pricing Formula specification itself was not read**. Get it by hand; it is the document to cite.

| Item | Convention | |
|---|---|---|
| Currency / frequency | ZAR; semi-annual | [R] 1, 2 |
| Accrued | Act/365 [2] 4, [X] 3. Supported, not proved, by an official issue price: AIP 106.60506 - CP 103.32561 = 3.27945 = 10.5 x 114/365 to 5 decimals, and no whole number of days fits Act/Act. **But 114 days from 21 June is 13 October, and the notice's issue date is 15 October (116 days, 3.33699)**; the 2-day gap is unexplained | [D] from 2 |
| Rounding | Accrued to 5 decimals; its example: 66 days, 1.89863 | [X] 3 |
| Quotation | Yield; prices as all-in (AIP) and clean (CP), 5 decimals | [R] 2, [X] 3 |
| Yield | Semi-annual compounding, broken period (NCD-settle)/(NCD-LCD) | [2] 4 |
| **Last period** | Simple, Act/365: `CF/(1 + y x days/365)` | [2] 4 |
| Settlement | T+3 standard; T+2, T+1 and T+0 possible | [2] 5, [X] JSE debt FAQ |
| Payment on a holiday | Following business day | [R] 1, 2 |
| Books closed | 10 calendar days: closed 21 to 30 March for a 31 March coupon; 11 to 20 June for 21 June; both ends included. Last day to register: the day before, or the preceding business day | [R] 1, 2 |
| **First date without the coupon** | The first books-closed date (10 calendar days before the coupon). Accrued is then negative, from settlement to the next coupon | [R] 6 for the rule, [D] for the date |
| Coupon dates | Can be month-end (31 March and 30 September), so an end-of-month rule is needed | [R] 1 |

Quotes
- SENS (1): "The Register will be closed from 21st to 30th March".
- SARB (6): "A bond settling on or after the BCD is known to be trading EX or without its coupon"; "The bond purchaser should then be compensated by the bond seller". This guide is for ZARONIA floaters and recommends *five* days for them; do not apply five to fixed-rate bonds.

Sources
1. SENS 534038 (RSA infrastructure bonds): https://sharedata.co.za/v2/scripts/SENS.aspx?id=534038
2. SENS 527988 (R010, R187, R188): https://sharedata.co.za/v2/scripts/SENS.aspx?id=527988
3. *Bond Pricing Formula*, JSE/BESA, 2005: https://www.jse.co.za/sites/default/files/media/documents/2019-04/BondPricingFormula-Final.pdf
4. Third-party implementation, states it matches JSE prices to 5 decimals: https://github.com/sihlangu-mthembu/rsa-bond-calculator
5. Clearstream market guide: https://www.clearstream.com/clearstream-en/res-library/market-coverage/settlement-process-south-africa-1280932
6. *ZARONIA Bond Practical Guide*, SARB, 2023: https://www.resbank.co.za/content/dam/sarb/publications/financial-markets/committees/mpg/mpg-ralated-documents/ZARONIA_Bond_Practical_Guide.pdf

---

### Kenya, Nigeria, Egypt

| | Kenya | Nigeria | Egypt |
|---|---|---|---|
| Currency / frequency | KES; semi-annual [X] 1 | NGN; semi-annual [X] 2 | EGP; semi-annual [X] 3 |
| Day count | **364-day year** for bond pricing [X] 1 | UNVERIFIED | UNVERIFIED |
| Quotation | Yield; clean and dirty price published; the buyer also pays withholding tax computed on the clean price [X] 1 | Yield at auction, plus accrued [X] 2 | UNVERIFIED |
| Bills | `100/(1 + r d/365)`, 91/182/364 days [X] 1 | UNVERIFIED | UNVERIFIED |
| Settlement, holiday, ex-coupon, last period, rounding | UNVERIFIED | UNVERIFIED | UNVERIFIED |

Sources (none could be opened; both central bank and DMO sites returned 403/404)
1. CBK FAQs on GoK Securities: https://www.centralbank.go.ke/images/FAQs/Frequently%20Asked%20Questions%20on%20GoK%20Securities.pdf
2. FGN Bond Offer Circular, September 2026: https://www.dmo.gov.ng/fgn-bonds/bonds-offer-circular/6048-september-2026-fgn-bond-offer-circular/file
3. https://www.zawya.com/en/capital-markets/bonds/egypt-lists-egp-1209bln-treasury-bond-issue-on-egx-djeuoehg

---

### UAE (dirham T-Bonds)

| Item | Convention | |
|---|---|---|
| Currency / frequency | AED; semi-annual | [R] 1 |
| Day count | Labelled 30/360 elsewhere [X]. The formula: D1 31 becomes 30, and **D2 31 becomes 30 unconditionally**, which is 30E/360 | [R] 1, [D] |
| Settlement | T+2 | [R] 1 |
| Business day | Banks *and* the central securities depository open | [R] 1 |
| Payment on a holiday | Next business day, no additional interest | [R] 1 |
| Record | Close of the business day before the payment date; no ex period, so the first date without the coupon is the payment date | [R] 1, [D] |
| Yield compounding, quotation, rounding | UNVERIFIED | |

Quote: "Payment will be made to the holder appearing in the Register at the close of the Business Day before the relevant Interest Payment Date."

Source 1: *UAE T-Bonds Programme Information Memorandum*, Ministry of Finance: https://mof.gov.ae/wp-content/uploads/2022/08/UAE-T-Bonds_Programme_Information_Memorandum.pdf

### Saudi Arabia (SAR sukuk)

Day count for fixed coupons "ICMA 30/360", variable ACT/360 [X], Saudi Exchange: https://www.saudiexchange.sa/wps/portal/saudiexchange/rules-guidance/capital-market-overview/sukuk-and-bonds (403). Everything else UNVERIFIED; the NDMC information memorandum link is dead (404).

---

### Holiday calendars

| Market | Source of the holidays | Computable? |
|---|---|---|
| Indonesia | Yearly joint decree of three ministers (Religious Affairs, Manpower, PANRB); for 2027 signed 2026-09-15. Bank Indonesia publishes its own calendar from it. [X] https://setneg.go.id/baca/index/inilah_skb_3_menteri_libur_nasional_dan_cuti_bersama_2027 | **No.** 18 holidays plus 8 "cuti bersama" days for 2027 |
| Malaysia (Kuala Lumpur) | Holidays Act 1951 (Act 369), section 8 for extra days [X]; yearly list from the Prime Minister's Department [R] https://www.fmm.org.my/uploads/files/fmm/20260828_144306_GI15%20-%202027%20Public%20Holiday%20National%20&%20State%20-%2027%20Aug.pdf | **No.** Islamic dates, one-off days; differs by state, so take the KL column |
| Thailand | Yearly Bank of Thailand notification under the Financial Institution Business Act B.E. 2551 [X]; section 37 read in the 2026-12-16 special-holiday notice [R] https://www.bot.or.th/content/dam/bot/fipcs/documents/FPG/2569/EngPDF/25690238.pdf ; list https://www.bot.or.th/en/financial-institutions-holiday.html | **No.** Substitute days follow a pattern, but special days are added by Cabinet |
| Taiwan | 紀念日及節日實施條例, 2025-05-28 [R] https://law.moj.gov.tw/LawClass/LawAll.aspx?pcode=D0020095 | **Mostly**: fixed, lunar and Qingming dates; art. 8 gives a make-up day for a weekend. Which side is announced yearly; typhoon closures cannot be computed. Whether banks follow it exactly: UNVERIFIED. The law changed the list in 2025 |
| Philippines | RA 9492 and a yearly proclamation (2026: No. 1006 [R] https://lawphil.net/executive/proc/proc2025/proc_1006_2025.html ; 2027: No. 1427 [X]) | **No.** Both Eids by separate proclamation, near the date |
| Vietnam | Labour Code 2019, art. 112 [X]; 24 November added from 2026 [X] | **Partly.** Tet arrangement and swapped days are announced yearly |
| South Africa | Public Holidays Act 36 of 1994 [R] https://www.gov.za/sites/default/files/gcis_document/201409/act36of1994.pdf | **Yes**, apart from days the President declares (elections). Sunday gives the Monday; Saturday gives nothing |
| Kenya | Public Holidays Act, Cap. 110, and Gazette notices [X] | **Partly.** Fixed dates with a Sunday rule; Eid and extra days by notice |
| Nigeria | Public Holidays Act: text not found, UNVERIFIED. Eid days are declared by the government [X] | **No** (Eid) |
| Egypt | UNVERIFIED | UNVERIFIED |
| Saudi Arabia | SAMA schedule, published through 2029 [X] https://www.sama.gov.sa/en-US/Supervision/Pages/holidayschedules.aspx | **No**, a table. Eid windows for banks and for the payment system differ. National and Founding Day move off Friday (to Thursday) and Saturday (to Sunday). Weekend is Friday and Saturday |
| UAE | Cabinet Resolution 27 of 2024 [X] https://uaelegislation.gov.ae/en/legislations/2595 | **No.** Moon sighting, and the Cabinet may move non-Eid holidays |

South Africa quote: "whenever any public holiday falls on a Sunday, the following Monday shall be a public holiday."
