<!-- The verbatim source texts for F-006, collected 2026-11-09 from the URLs given with each. -->
# Sources: municipal and US street-convention price/yield rules

Fetched 2026-11-09. Text in quotation blocks is verbatim from the source. Where the
source sets a formula as an **image** (all of G-33's formulas, and three of 31 CFR 356
App. B VI's), the formula below is my transcription of that image, marked
"[transcribed from image]"; the image URL is given so it can be checked.
No Microsoft Excel documentation is used or cited.

---

## 1. MSRB Rule G-33, Calculations (current text)

URL: https://www.msrb.org/Rules-and-Interpretations/MSRB-Rules/General/Rule-G-33
Last amendment: Release No. 34-77316 (March 8, 2016), 81 FR 13426 (March 14, 2016);
MSRB Notice 2016-08 (February 23, 2016). (The page lists no later amendment.)

> Summary: Prescribes standard formulas for the computation of accrued interest, dollar
> price and yield; sets standards for accuracy; and establishes day-counting methods.

### G-33(a) Accrued Interest

> (a) Accrued Interest. Accrued interest shall be computed in accordance with the following formula:

[transcribed from image https://www.msrb.org/sites/default/files/g33caln.jpg]

    Interest = Rate X Par Value of Transaction X (Number of Days / Number of Days in year)

> For purposes of this formula, the "number of days" shall be deemed to be the number of
> days from the previous interest payment date (from the dated date, in the case of first
> coupons) up to, but not including, the settlement date. The "number of days" and the
> "number of days in year" shall be counted in accordance with the requirements of section
> (e) below.

### G-33(b) Interest-Bearing Securities

> (b) Interest-Bearing Securities
>
> (i) Dollar Price. For transactions in interest-bearing securities effected on the basis of
> yield the resulting dollar price shall be computed in accordance with the following provisions:
>
> (A) Securities Paying Interest Solely at Redemption. Except as otherwise provided in this
> section (b), the dollar price for a transaction in a security paying interest solely at
> redemption shall be computed in accordance with the following formula:

[transcribed from image https://www.msrb.org/sites/default/files/calc1.jpg]

    P = [ (RV + (DIR/B · R)) / (1 + ((DIR − A)/B · Y)) ] − [ A/B · R ]

> For purposes of this formula the symbols shall be defined as follows:
> "A" is the number of accrued days from the beginning of the interest payment period to the settlement date (computed in accordance with the provisions of section (e) below);
> "B" is the number of days in the year (computed in accordance with the provisions of section (e) below);
> "DIR" is the number of days from the issue date to the redemption date (computed in accordance with the provisions of section (e) below);
> "P" is the dollar price of the security for each $100 par value (divided by 100);
> "R" is the annual interest rate (expressed as a decimal);
> "RV" is the redemption value of the security per $100 par value (divided by 100); and
> "Y" is the yield price of the transaction (expressed as a decimal).
>
> (B) Securities with Periodic Interest Payments. Except as otherwise provided in this
> section (b), the dollar price for a transaction in a security with periodic interest
> payments shall be computed as follows:
>
> (1) for securities with one coupon period or less to redemption, the following formula shall be used:

[transcribed from image https://www.msrb.org/sites/default/files/calc2.jpg]

    P = [ (RV/100 + R/M) / (1 + ((E − A)/E · Y/M)) ] − [ A/B · R ]

> For purposes of this formula the symbols shall be defined as follows:
> "A" is the number of accrued days from the beginning of the interest payment period to the settlement date (computed in accordance with the provisions of section (e) below);
> "B" is the number of days in the year (computed in accordance with the provisions of section (e) below);
> "E" is the number of days in the interest payment period in which the settlement date falls (computed in accordance with the provisions of section (e) below);
> "M" is the number of interest payment periods per year standard for the security involved in the transaction;
> "P" is the dollar price of the security for each $100 par value (divided by 100);
> "R" is the annual interest rate (expressed as a decimal);
> "RV" is the redemption value of the security per $100 par value; and
> "Y" is the yield price of the transaction (expressed as a decimal).
>
> (2) for securities with more than one coupon period to redemption, the following formula shall be used:

[transcribed from image https://www.msrb.org/sites/default/files/6-months-formula-600x86.png]

    P = [ RV / (1 + Y/M) exp (N − 1 + (E − A)/E) ]
      + [ Σ (K = 1 to N)  (100 · R/M) / (1 + Y/M) exp (K − 1 + (E − A)/E) ]
      − [ 100 · A/B · R ]

> For purposes of this formula the symbols shall be defined as follows:
> "A" is the number of accrued days from beginning of the interest payment period to the settlement date (computed in accordance with the provisions of section (e) below);
> "B" is the number of days in the year (computed in accordance with the provisions of section (e) below);
> "E" is the number of days in the interest payment period in which the settlement date falls (computed in accordance with the provisions of section (e) below);
> "M" is the number of interest payment periods per year standard for the security involved in the transaction;
> "N" is the number of interest payments (expressed as a whole number) occurring between the settlement date and the redemption date, including the payment on the redemption date;
> "P" is the dollar price of the security for each $100 par value;
> "R" is the annual interest rate (expressed as a decimal);
> "RV" is the redemption value of the security per $100 par value; and
> "Y" is the yield price of the transaction (expressed as a decimal).
>
> For purposes of this formula the symbol "exp" shall signify that the preceding value shall
> be raised to the power indicated by the succeeding value; for purposes of this formula the
> symbol "K" shall signify successively each whole number from "1" to "N" inclusive; for
> purposes of this formula the symbol "sigma" shall signify that the succeeding term shall be
> computed for each value "K" and that the results of such computations shall be summed.
>
> (ii) Yield. Yields on interest-bearing securities shall be computed in accordance with the following provisions:
>
> (A) Securities Paying Interest Solely at Redemption. The yield of a transaction in a
> security paying interest solely at redemption shall be computed in accordance with the following formula:

[transcribed from image https://www.msrb.org/sites/default/files/calc4.jpg]

    Y = [ ( (RV + (DIR/B · R)) − (P + (A/B · R)) ) / ( P + (A/B · R) ) ] · [ B / (DIR − A) ]

> For purposes of this formula the symbols shall be defined as follows:
> "A" is the number of accrued days from the beginning of the interest payment period to the settlement date (computed in accordance with the provisions of section (e) below);
> "B" is the number of days in the year (computed in accordance with the provisions of section (e) below);
> "DIR" is the number of days from the issue date to the redemption date (computed in accordance with the provisions of section (e) below);
> "P" is the dollar price of the security for each $100 par value (divided by 100);
> "R" is the annual interest rate (expressed as a decimal);
> "RV" is the redemption value of the security per $100 par value (divided by 100); and
> "Y" is the yield on the investment if the security is held to redemption (expressed as a decimal).
>
> (B) Securities with Periodic Interest Payments. The yield of a transaction in a security
> with periodic interest payments shall be computed as follows:
>
> (1) for securities with one coupon period or less to redemption, the following formula shall be used:

[transcribed from image https://www.msrb.org/sites/default/files/calc5.jpg]

    Y = [ ( (RV/100 + R/M) − (P + (A/E · R/M)) ) / ( P + (A/E · R/M) ) ] · [ (M · E) / (E − A) ]

> For purposes of this formula the symbols shall be defined as follows:
> "A" is the number of accrued days from the beginning of the interest payment period to the settlement date (computed in accordance with the provisions of section (e) below);
> "E" is the number of days in the interest payment period in which the settlement date falls (computed in accordance with the provisions of section (e) below);
> "M" is the number of interest payment periods per year standard for the security involved in the transaction;
> "P" is the dollar price of the security for each $100 par value (divided by 100);
> "R" is the annual interest rate (expressed as decimal);
> "RV" is the redemption value of the security per $100 par value; and
> "Y" is the yield on the investment if the security is held to redemption (expressed as a decimal).
>
> (2) for securities with more than one coupon period to redemption, the formula set forth in
> item (2) of subparagraph (b)(i)(B) shall be used.

Notes on (b), mine, not the rule's:
- G-33 has no "DSC". The fraction of a period from settlement to the next payment is written `(E − A)/E`.
- "B" is **not** defined for (b)(ii)(B)(1). That formula's accrued-interest term is `A/E · R/M`.
  The matching price formula (b)(i)(B)(1) uses `A/B · R` instead. Under G-33(e) 30/360 with M = 2, E = 180 and B = 360, so the two agree.
  They differ for other frequencies, or where E is not 360/M.
- In (B)(1), P is "divided by 100" while RV is "per $100 par value" and appears as `RV/100` in the image. In (B)(2), both P and RV are per $100, with no division.

### G-33(c) Discounted Securities

> (c) Discounted Securities.
>
> (i) Dollar Price. For transactions in discounted securities, the dollar price shall be computed in accordance with the following provisions:
>
> (A) The dollar price of a discounted security, other than a discounted security traded on a
> yield-equivalent basis, shall be computed in accordance with the following formula:

[transcribed from image https://www.msrb.org/sites/default/files/calc6.gif]

    P = [RV] − [ DR · RV · DSM/B ]

> For purposes of this formula the symbols shall be defined as follows:
> "B" is the number of days in the year (computed in accordance with the provisions of section (e) below);
> "DR" is the discount rate (expressed as a decimal);
> "DSM" is the number of days from the settlement date of the transaction to the maturity date (computed in accordance with the provisions of section (e) below);
> "P" is the dollar price of the security for each $100 par value; and "RV" is the redemption value of the security per $100 par value.
>
> (B) The dollar price of a discounted security traded on a yield-equivalent basis shall be
> computed in accordance with the formula set forth in subparagraph (b)(i)(A).
>
> (ii) Return on Investment. The return on investment for a discounted security shall be computed in accordance with the following provisions:
>
> (A) The return on investment for a discounted security, other than a discounted security
> traded on a yield-equivalent basis, shall be computed in accordance with the following formula:

[transcribed from image https://www.msrb.org/sites/default/files/calc7.jpg]

    IR = [ (RV − P) / P ] · [ B / DSM ]

> For purposes of this formula the symbols shall be defined as follows:
> "B" is the number of days in the year (computed in accordance with the provisions of section (e) below);
> "DSM" is the number of days from the settlement date of the transaction to the maturity date (computed in accordance with the provisions of section (e) below);
> "IR" is the annual return on investment if the security is held to maturity (expressed as a decimal);
> "P" is the dollar price of the security for each $100 par value; and
> "RV" is the redemption value of the security per $100 par value.
>
> (B) The yield of a discounted security traded on a yield-equivalent basis shall be computed
> in accordance with the formula set forth in subparagraph (b)(ii)(A).

### G-33(d) Standards of Accuracy; Truncation

> (d) Standards of Accuracy; Truncation.
>
> (i) Intermediate Values. All values used in computations of accrued interest, yield, and
> dollar price shall be computed to not less than ten decimal places.
>
> (ii) Results of Computations. Results of computations shall be presented in accordance with the following:
>
> (A) Accrued interest shall be truncated to three decimal places, and rounded to two decimal
> places immediately prior to presentation of total accrued interest amount on the confirmation;
>
> (B) Dollar prices shall be truncated to three decimal places immediately prior to
> presentation of dollar price on the confirmation and computation of extended principal; and
>
> (C) Yields shall be truncated to four decimal places, and rounded to three decimal places,
> provided, however, that for purposes of confirmation display as required under rule G-15(a)
> yields accurate to the nearest .05 percentage points shall be deemed satisfactory.
>
> Numbers shall be rounded, where required, in the following manner: if the last digit after
> truncation is five or above, the preceding digit shall be increased to the next highest
> number, and the last digit shall be discarded.

### G-33(e) Day Counting

> (e) Day Counting.
>
> (i) Day Count Basis. Computations under the requirements of this rule shall be made on the
> basis of a thirty-day month and a three-hundred-sixty-day year, or, in the case of
> computations on securities paying interest solely at redemption, on the day count basis
> selected by the issuer of the securities.
>
> (ii) Day Count Formula. For purposes of this rule, computations of day counts on the basis
> of a thirty-day month and a three-hundred-sixty-day year shall be made in accordance with the following formula.
>
> Number of Days = (Y2 - Y1) 360 + (M2 - M1) 30 + (D2 - D1)
>
> For purposes of this formula the symbols shall be defined as follows:
> "M1" is the month of the date on which the computation period begins;
> "D1" is the day of the date on which the computation period begins;
> "Y1" is the year of the date on which the computation period begins;
> "M2" is the month of the date on which the computation period ends;
> "D2" is the day of the date on which the computation period ends; and
> "Y2" is the year of the date on which the computation period ends.
>
> For purposes of this formula, if the symbol "D2" has a value of "31," and the symbol "D1"
> has a value of "30" or "31," the value of the symbol "D2" shall be changed to "30." If the
> symbol "D1" has a value of "31," the value of the symbol "D1" shall be changed to "30." For
> purposes of this rule time periods shall be computed to include the day specified in the
> rule for the beginning of the period but not to include the day specified for the end of the period.

G-33 has no separate definitions section; each formula defines its own symbols (above).

### What G-33 says, and does not say, on the points asked
- **"A"**: everywhere it is "the number of accrued days from the beginning of the interest payment period to the settlement date".
  G-33 does not define "beginning of the interest payment period" for a first coupon in (b). Only (a) says "from the dated date, in the case of first coupons", and that is for accrued interest.
- **First coupon / dated date**: (a) is the only mention: "(from the dated date, in the case of first coupons)".
- **Short or long first coupon period; odd last coupon period**: **not mentioned anywhere in G-33.**
  "E" is "the number of days in the interest payment period in which the settlement date falls". The rule does not say whether an irregular period's E is its actual length or a regular (quasi) period.
  The MSRB's 1995 notice (section 2 below) acknowledges that long first and last coupons fall outside G-33's formulas.
- **Zero-coupon securities**: not named in G-33. G-33 covers "securities paying interest solely at redemption" (simple interest, (b)(i)(A)/(ii)(A)) and "discounted securities" ((c)).
  The MSRB's 1982 notice (section 3) says a zero-coupon yield "must be computed on a basis that presumes semi-annual compounding". The 1986 interpretation (section 2) prices a non-interest-paying period with the (b)(i)(B)(2) formula and R = 0.

### Text of the 2016 change (MSRB Regulatory Notice 2016-08)
URL: https://www.msrb.org/sites/default/files/2016-08.pdf (File No. SR-MSRB-2016-03)

> As amended, Rule G-33(b)(i)(B)(2) requires dealers, when computing the dollar price or yield
> of interest-bearing municipal securities with periodic interest payments and more than one
> coupon period to redemption, to compute the dollar price of such securities using a formula
> that accounts for the present value of all future coupon payments in accordance with the pricing formula below:
> ...
> The amended pricing formula modifies the pricing formula by eliminating the presumption in the
> calculation that interest-bearing municipal securities with periodic interest payments, and
> more than one coupon period to redemption, pay interest on a semi-annual basis. Rather than
> calculate for a variable of yield divided by 2 (presumed semi-annual interest payment), the
> amended pricing formula requires dividing yield by "M" where "M" is the number of interest
> payment periods per year standard for the security involved in the transaction.

The rule-change text shows "(1) for securities with ~~six months or less to redemption~~
one coupon period or less to redemption" and "(2) for securities with ~~more than six
months to redemption~~ more than one coupon period to redemption". The deletions are
strikethrough in the PDF.

Footnote 2: "See e.g., Use of formulas: annual interest securities, June 6, 1983. ("1983
interpretive letter"). As a result of the amended pricing formula, the MSRB will delete
the 1983 interpretive letter from its Rule Book."

---

## 2. MSRB interpretations of G-33

All are on the G-33 page's "Interpretive Guidance" tab:
https://www.msrb.org/Rules-and-Interpretations/MSRB-Rules/General/Rule-G-33
The page lists exactly five items: 02/23/2016, 06/12/1995, 08/25/1986, 12/09/1982 and 06/02/1982.
None addresses an odd last coupon specifically.

### Price Calculation for Securities with an Initial Non-Interest Paying Period: Rule G-33 (Interpretive Notice, 08/25/1986) — full text

> The Board has adopted a method for calculating the price of securities for which there are
> no scheduled interest payments for an initial period, generally for several years, after
> which periodic interest payments are scheduled. These securities, known by such names as
> "Growth and Income Securities," and "Capital Appreciation/Future Income Securities,"
> function essentially as "zero coupon" securities for a period of time after issuance,
> accruing interest which is payable only upon redemption. On a certain date after issuance
> ("the interest commencement date"), the securities begin to accrue interest for semi-annual payment.
>
> In March 1986, the Board published for comment a proposed method of calculating price from
> yield for such securities.[1] The Board received five comments on the proposed method, four
> expressing support for the method and one expressing no opinion. The commentators generally
> noted that the proposed method appeared to be accurate and could be used on bond calculators
> commonly available in the industry. The Board has adopted the proposed method of
> calculation, set forth below, as an interpretation of rule G-33 on calculations.
>
> The general formula for calculating the price of securities with periodic interest payments
> is contained in rule G-33(b)(i)(B)(2). For securities with periodic payments, but with an
> initial non-interest paying period, this formula also is used.[2] For settlement dates
> occurring prior to the interest commencement date the price is computed by means of the
> following two-step process. First, a hypothetical price of the securities at the interest
> commencement date is calculated using the interest commencement date as the hypothetical
> settlement date,[3] the interest rate ("R" in the formula) for the securities during the
> interest payment period and the yield ("Y" in the formula) at which the securities are sold.
> This hypothetical price is computed to not less than six decimal places, and then is used as
> the redemption value ("RV" in the formula) in a second calculation using the G-33(b)(i)(B)(2)
> formula, with the interest commencement date as the redemption date, the actual settlement
> date for the transaction as the settlement date, and a value of zero for R, the interest
> rate. The resultant price, using the formula in G-33(b)(i)(B)(2), is the correct price of the securities.[4]
>
> The price of such securities for settlement dates occurring after the interest commencement
> date, of course, should be calculated as for any other securities with periodic interest payments.[5]
>
> [1] MSRB Reports, Vol. 6, No. 2 (March 1986) at 13.
> [2] This interpretation is not meant to apply to securities which have a long first coupon period, but which otherwise are periodic interest paying securities.
> [3] For settlement dates less than 6 months to the hypothetical redemption date, the formula in rule G-33(b)(ii)(B)(1) should be used in lieu of the formula in rule G-33(b)(ii)(B)(2).
> [4] Rule G-12(c)(v)(I) and G-15(a)(i)(I) [currently codified at rule G-15(a)(i)(A)(5)(c)] require that securities be priced to the lowest of price to call, price-to-par option, or price to maturity. Thus, the redemption date used for this calculation method should be the date of an "in whole" refunding call if this would result in a lower dollar price than a computation to maturity.
> [5] The formula in G-33(b)(i)(B)(1) should be used for calculations in which settlement date is 6 months or less to redemption date.

Notes, mine:
- Footnotes 3 and 5 keep the pre-2016 "6 months" wording; the rule now says "one coupon period or less".
- Footnote 3 cites the *yield* formulas (b)(ii)(B)(1)/(2) for a *price* step, as printed.
- Footnote 2 expressly excludes long first coupons.

### Transactions in Municipal Securities with Non-Standard Features Affecting Price/Yield Calculations (Interpretive Notice, 06/12/1995) — full text

> Rule G-15(a) generally requires that confirmations of municipal securities transactions with
> customers state a dollar price and yield for the transaction. Thus, for transactions executed
> on a dollar price basis, a yield must be calculated; for transactions executed on a yield
> basis, a dollar price must be calculated. Rule G-33 provides the standard formulae for making
> these price/yield calculations.
>
> It has come to the Board's attention that certain municipal securities have been issued in
> recent years with features that do not fall within any of the standard formulae and
> assumptions in rule G-33, nor within the calculation formulae available through the available
> settings on existing bond calculators. For example, an issue may have first and last coupon
> periods that are longer than the standard coupon period of six months.
>
> With respect to some municipal securities issues with non-standard features, industry members
> have agreed to certain conventions regarding price/yield calculations. For example, one of the
> available bond calculator setting might be used for the issue, even though the calculator
> setting does not provide a formula specifically designed to account for the non–standard
> feature. In such cases, anomalies may result in the price/yield calculations. The anomalies may
> appear when the calculations are compared to those using more sophisticated actuarial
> techniques or when the calculations are compared to those of other securities that are
> similar, but that do not have the non–standard feature.
>
> The Board reminds dealers that, under rule G-17, dealers have the obligation to explain all
> material facts about a transaction to a customer buying or selling a municipal security.
> Dealers should take particular effort to ensure that customers are aware of any non-standard
> feature of a security. If price/yield calculations are affected by anomalies due to a
> non-standard feature, this may also constitute a material fact about the transaction that
> must be disclosed to the customer.

### Calculations for Securities with Periodic Interest Payments (Interpretive Notice, 02/23/2016) — operative part

> Prior to July 18, 2016, a dealer will be deemed to be in compliance with Rules
> G-33(b)(i)(B)(2) and G-33(b)(ii)(B)(2) if calculating dollar price or yield for
> interest-bearing municipal securities with periodic interest payments and more than six
> months to redemption using the actual interest payment frequency rather than assuming a
> semi-annual payment. Beginning July 18, 2016, the compliance date for Rule G-33, as amended,
> all dealers will be required to factor in the actual interest payment frequency in
> calculating dollar price and yield for such securities.

### Day Counting: Securities Dated on the 15th of a Month (Interpretive Letter, 06/02/1982) — operative part

> If figured correctly, therefore, the coupon for such a period should have a value of 16 days
> of accrued interest. If the coupon is for a longer period of time, this particular portion of
> that longer period would still correctly be counted as 16 days (e.g., the day count on a
> coupon for the period June 15 to September 1 would correctly be figured as 76 days,
> consisting of 16 days for the period June 15 to July 1, and 30 days each for the months of July and August).

### Day Counting: Day Counts on Notes (Interpretive Letter, 12/09/1982) — operative part

> Therefore, the Board believes that the parties to a transaction should exchange information at
> the time of trade concerning any unusual day count method used on the securities involved in
> the transaction. ... The Board does not, however, believe that it would be appropriate to
> require that this information be stated on the confirmation.

---

## 3. MSRB Rule G-15(a)(i)(A)(5): yield and dollar price on customer confirmations

URL: https://www.msrb.org/Rules-and-Interpretations/MSRB-Rules/General/Rule-G-15

> (5) Yield and dollar price. Yields and dollar prices shall be computed and shown in the
> following manner, subject to the exceptions stated in subparagraph (A)(5)(d) of this paragraph:
>
> (a) For transactions that are effected on the basis of a yield to maturity, yield to a call date, or yield to a put date:
>
> (i) The yield at which the transaction was effected shall be shown and, if that yield is to a
> call date or to a put date, this shall be noted, along with the date and dollar price of the call or put.
>
> (ii) A dollar price shall be computed and shown in accordance with the rules in subparagraph
> (A)(5)(c) of this paragraph, and such dollar price shall be used in computations of extended
> principal and final monies shown on the confirmation.
>
> (b) For transactions that are effected on the basis of a dollar price:
>
> (i) The dollar price at which the transaction was effected shall be shown.
>
> (ii) A yield shall be computed and shown in accordance with subparagraph (A)(5)(c) of this
> paragraph, unless the transaction was effected at "par."
>
> (c) In computing yield and dollar price, the following rules shall be observed:
>
> (i) The yield or dollar price computed and shown shall be computed to the lower of call or
> nominal maturity date, with the exceptions noted in this subparagraph (A)(5)(c).
>
> (ii) For purposes of computing yield to call or dollar price to call, only those call features
> that represent "in whole calls" of the type that may be used by the issuer without restriction
> in a refunding ("pricing calls") shall be considered in computations made under this subparagraph (A)(5).
>
> (iii) Yield computations shall take into account dollar price concessions granted to the
> customer, commissions charged to the customer and adjustable tender fees applicable to
> puttable securities, but shall not take into account incidental transaction fees or
> miscellaneous charges, provided, however, that as specified in subparagraph (A)(6)(e) of this
> paragraph, such fees or charges must be indicated on the confirmation.
>
> (iv) With respect to the following specific situations, these additional rules shall be observed:
>
> (A) Declining premium calls. For those securities subject to a series of pricing calls at
> declining premiums, the call date resulting in the lowest yield or dollar price shall be
> considered the yield to call or dollar price to call.
>
> (B) Continuously callable securities. For those securities that, at the time of trade, are
> subject to a notice of a pricing call at any time, the yield to call or dollar price to call
> shall be computed based upon the assumption that a notice of call may be issued on the day
> after trade date or on any subsequent date.
>
> (C) Mandatory tender dates. For those securities subject to a mandatory tender date, the
> mandatory tender date and dollar price of redemption shall be used in computations in lieu of
> nominal maturity date and maturity value.
>
> (D) Securities sold on basis of yield to put. For those transactions effected on the basis of
> a yield to put date, the put date and dollar price of redemption shall be used in computations
> in lieu of maturity date and maturity value.
>
> (E) Prerefunded or called securities. For those securities that are prerefunded or called to a
> call date prior to maturity, the date and dollar price of redemption set by the prerefunding
> shall be used in computations in lieu of maturity date and maturity value.
>
> (v) Computations shall be made in accordance with the requirements of rule G-33.
>
> (vi) If the computed yield or dollar price shown on the confirmation is not based upon the
> nominal maturity date, then the date used in the computation shall be identified and stated.
> If the computed yield or dollar price is not based upon a redemption value of par, the dollar
> price used in the computation shall be shown (e.g., 5.00% yield to call on 1/1/99 at 103).
>
> (vii) If the computed yield required by this paragraph (5) is different than the yield at
> which the transaction was effected, the computed yield must be shown in addition to the yield
> at which the transaction was effected.
>
> (d) Notwithstanding the requirements noted in subparagraphs (A)(5)(a) through (c) of this paragraph above:
>
> (i) Securities that prepay principal. For securities that prepay principal periodically, a
> yield computation and display of yield is not required, provided, however, that if a yield is
> displayed, there shall be included a statement describing how the yield was computed.
>
> (ii) Municipal Collateralized Mortgage Obligations. For municipal collateralized mortgage
> obligations, a yield computation and display of yield is not required, provided however, that
> if a yield is displayed, there shall be included a statement describing how the yield was computed.
>
> (iii) Defaulted securities. For securities that have defaulted in the payment of interest or principal, a yield shall not be shown.
>
> (iv) Variable rate securities. For municipal securities with a variable interest rate, a yield
> shall not be shown unless the transaction was effected on the basis of yield to put.
>
> (v) Securities traded on a discounted basis. For securities traded on a discounted basis, a yield shall not be shown.
>
> (vi) Municipal fund securities. For municipal fund securities, neither yield nor dollar price shall be shown.

Related G-15 clauses (same URL):

> (3) Par value. ... (a) Zero coupon securities. For zero coupon securities, the maturity value of the securities must be shown if it differs from the par value.

> (6) Final Monies. ... (b) amount of accrued interest, with special requirements for the following securities:
> (i) Zero coupon securities. For zero coupon securities, no figure for accrued interest shall be shown;
> (ii) Securities traded on discounted basis. For securities traded on a discounted basis (other than discounted securities traded on a yield-equivalent basis), no figure for accrued interest shall be shown;

> (a) Zero coupon securities. For zero coupon securities, the interest rate must be shown as 0%;

> (3) Information on status of securities. ...
> (a) Prerefunded and called securities. If the securities are called or "prerefunded," a designation to such effect, the date of maturity which has been fixed by the call notice, and the amount of the call price.
> (b) Escrowed to maturity securities. If the securities are advance refunded to maturity date and no call feature (with the exception of a sinking fund call) is explicitly reserved by the issuer, the securities must be described as "escrowed to maturity" and, if a sinking fund call is operable with respect to the securities, additionally described as "callable."
> (c) Advanced refunded/callable securities. If advanced refunded securities have an explicitly reserved call feature other than a sinking fund call, the securities shall be described as "escrowed to [redemption date]—callable."

> (vi) Definitions. ...
> (C) Stepped coupon securities. The term "stepped coupon securities" shall mean securities with the interest rate periodically changing on a pre-established schedule.
> (D) Zero coupon securities. The term "zero coupon securities" shall mean securities maturing in more than two years and paying investment return solely at redemption.
> (F) The term "pricing call" shall mean a call feature that represents "an in whole call" of the type that may be used by the issuer without restriction in a refunding.

### G-15 interpretations that bear on the computation (same URL, Interpretive Guidance tab)

**Calculation of Price and Yield on Continuously Callable Securities (Interpretive Letter, 08/15/1989)**

> The procedure for calculating price to call for these issues is the same as for other
> securities with declining premium calls. Dealers must take the lowest price possible from the
> operation of an "in-whole" call feature, compare it to the price calculated to maturity and use
> the lower of the two figures on the confirmation. For settlement dates prior to the first
> "in-whole" call, it generally should be sufficient to check the first and intermediate call
> dates (including the par call), determine which produces the lowest price, and compare that
> price to the price calculated to maturity. For settlement dates occurring after the first
> "in-whole" call date, it must be assumed that a notice of call could be published on the day
> after trade date, which would result in the redemption of the issue 31 days after trade
> date.[3] The price calculated to this possible redemption date should be compared to prices
> calculated to subsequent intermediate call dates and the lowest of these prices used as the
> price to call. The price computed to call then can be compared to the price computed to
> maturity and the lower of the two included on the confirmation. If a price to call is used,
> the date and redemption price of the call must be stated. Identical procedures are used for
> computing yield from price for display on customer confirmations under rule G-15(a).
>
> [1] The parties to a transaction may agree at the time of trade to price securities to a date other than an "in-whole" call date or maturity. If such an agreement is reached, it must be noted on the confirmation.
> [3] If a notice of call for the entire issue occurs on or prior to the trade date, delivery cannot be made on the transaction and it must be worked out or arbitrated by the parties. ...

The same letter also says:

> The issues that you describe are callable at declining premiums, in part or in whole, at any
> time after the first optional call date. There is no restriction on the issuer in exercising a
> call after this date except for the requirement to give 30 to 60 days notice of the redemption.

and:

> If there is a series of "in-whole" call dates with declining premiums, a calculation to the
> first premium call date generally will produce the lowest price to call. However, in certain
> circumstances involving premiums which decline steeply over a short time, an "intermediate"
> call date--a date on which a lower premium or par call becomes operative--may produce the
> lowest price. Dealers must calculate prices to intermediate call dates when this is the case.

**Pricing to Call (Interpretive Notice, 12/10/1980)**

> The Board is of the view that a distinction should be drawn between "in whole" call provisions,
> (i.e., those under which all outstanding securities of a particular issue may be called) and "in
> part" call provisions (i.e., those under which part of an issue, usually selected by lot or in
> inverse maturity or numerical order, may be called for redemption). The Board is of the view
> that for computation purposes only "in whole" calls should be used; sinking fund calls and
> other "in part" calls should not be used in making the computations required by rules G-12 and G-15.
>
> ... the "in whole" call feature which would be exercised in the event of a refunding is the
> call feature which should generally be used for purposes of the computation of yields and dollar prices.
>
> [2] ... Since the possibility of such a call being exercised is extremely remote, and beyond the control of the issuer of the securities, the Board does not believe that these "catastrophe" calls need be considered for computation purposes.

**Callable Securities: Pricing to Mandatory Sinking Fund Calls (Interpretive Letter, 04/30/1986)**

> Accordingly, the calculation of the dollar price of a transaction in the securities in your
> example, unless the parties have agreed otherwise, should be made to the prerefunded date.

(The example in that letter is bonds prerefunded to 7/1/91 at 102, with a sinking fund calling part at par each year.)

**Confirmation Requirements for Partially Refunded Securities (Interpretive Letter, 08/15/1989)**

> ... the sinking fund redemption in the type of issue you have described should be ignored and
> the dollar price should be calculated to the lowest of the "in-whole" call date for the issue
> (i.e., the redemption date of the prerefunding) or maturity. In addition, the stated maturity
> date must be used for the calculation of price to maturity rather than any "effective" maturity
> which results from the operation of the sinking fund redemption.

**Notice Concerning "Zero Coupon" and "Stepped Coupon" Securities (Interpretive Notice, 04/27/1982)**

> A confirmation of a transaction in a "zero coupon" security must state that the interest rate
> on the security is "0%." A customer confirmation of such a transaction must state the lowest of
> the yield to call or yield to maturity resulting from the dollar price of the transaction.[1]
>
> [1] The Board notes that, upon the effectiveness of Board rule G-33, such yield must be computed on a basis that presumes semi-annual compounding.

**Yield Disclosures: Yields to Call on Zero Coupon Bonds (Interpretive Letter, 01/04/1984)**

> The Board is of the view that, in the case of a computation of a yield or dollar price to a
> call or option feature on a transaction in a zero coupon or similar security, the call price
> shown on the confirmation should be expressed in terms of a percentage of the security's maturity value.

**Notice of Interpretation on Escrowed-to-Maturity Securities (Interpretive Notice, 09/21/1987)**

> ... dealers should use the term escrowed-to-maturity to describe on confirmations only those
> issues with no optional redemption provisions expressly reserved in escrow and refunding
> documents. Escrowed-to-maturity issues with no optional or mandatory call features must be
> described as "escrowed-to-maturity." Escrowed-to-maturity issues subject to mandatory sinking
> fund calls must be described as "escrowed-to-maturity" and "callable." If an issue is advance
> refunded to the original maturity date, but the issuer expressly reserves optional redemption
> features, the security should be described on confirmations as "escrowed (or prerefunded) to
> [the actual maturity date]" and "callable."

---

## 4. Street convention: Standard Securities Calculation Methods (SIA)

**No authoritative public statement of SSCM's formulas was found.** I searched SIFMA, the SEC,
the Federal Reserve, the Treasury, FINRA, and textbook excerpts. None gives SSCM's formulas
for more than one period, the final simple-interest period, or odd first and last periods.
The book (Jan Mayle, *Standard Securities Calculation Methods: Fixed Income Securities
Formulas for Price, Yield and Accrued Interest*, Vol. 1, 3rd ed., SIA, 1993) is not
reproduced publicly. What is public:

**(a) SIFMA (as The Bond Market Association) cites SSCM by page for exactly these rules.**
Source: SIFMA/BMA, *GSE Practice Guidelines for Trading GSE European Callable Securities, Appendix A* (updated May 13, 2004).
URL: https://www.sifma.org/wp-content/uploads/2017/08/GSE_Practice-Guidelines-for-Trading-GSE-European-Callable-Securities-Appendix-A.pdf

> 18. Current Coupon Period Year-Fraction. The term "Current Coupon Period Year-Fraction",
> denoted y1, means the year-fraction of the Current Coupon Period. It is used for computing the
> coupon payment amount for the current period. If the Current Coupon Period is a Regular Coupon
> Period, then y1 = 0.5. Otherwise, the Current Coupon Period Year-Fraction should be computed
> according to the appropriate standard formulas.[2]
>
> 21. Final Coupon Period Year-Fraction. The term "Final Coupon Period Year-Fraction", denoted
> yN, means the year-fraction of the last coupon period of the ECS. If the last coupon period is
> a Regular Coupon Period, then yN = 0.5. Otherwise, it should be computed using the appropriate formulas.[3]
>
> 34. Regular Coupon Period. The term "Regular Coupon Period" means a coupon period that is exactly six months long.
>
> 36. Semiannual Bond Equivalent Yield. The term "Semiannual Bond Equivalent Yield" means the
> yield-to-maturity of a coupon-bearing bond, as defined by standard formulas.[4] If the bond has
> only one coupon period remaining, then the Semiannual Bond Equivalent Yield is a simple yield.
>
> 38. Start of Current Coupon Period. ... If the Actual Settlement Date is before the first Coupon
> Payment Date of an ECS, then the Start of the Current Coupon Period is the Issue Date. Otherwise,
> it is the last Coupon Payment Date on or before the Settlement Date.
>
> [2], [3] Jan Mayle, Standard Securities Calculation Methods, vol. 1, Securities Industry Association, New York, 1993, pages 27-33.
> [4] Jan Mayle, Standard Securities Calculation Methods, vol. 1, Securities Industry Association, New York, 1993, pages 17-23.

So, per SIFMA, SSCM vol. 1 pp. 17–23 holds the standard yield to maturity, and pp. 27–33 the irregular (odd) first and last coupon periods.
SIFMA states one rule in its own words: with one coupon period left, the bond-equivalent yield "is a simple yield".

**(b) FINRA TRACE "Standard Yield"** (Regulatory Notice 08-52, https://www.finra.org/rules-guidance/notices/08-52), footnote 2, verbatim fragments:

> "the Standard Yield is calculated as the internal rate of return according to a discounted cash flow model"
> "the calculation uses a day count of 30/360"
> "Standard Yield is the lower of yield to call (if the bond is callable) or yield to maturity, or so-called "yield-to-worst"."
> "FINRA's TRACE System calculates Standard Yield using a calculation library that is widely used by professionals in the securities industry."

It does not name SSCM or give formulas.

**(c) Public law that states street-style formulas.** These are the closest authoritative public texts:
- MSRB G-33(b)(i)(B)(1)/(2) (section 1) is a regulator's codification of the regular-period street formulas: compound discounting over `N − 1 + (E−A)/E` periods, and simple interest with one period or less. It is 30/360 and has no odd-period rule.
- 31 CFR 356 App. B, Section II (section 5) is the Treasury's own published formulas for regular, short-first and long-first periods (Treasury auction pricing). It has no odd-last-period rule.

Textbook excerpts (Fabozzi, Stigum) were not found in a public, quotable form.

---

## 5. 31 CFR Part 356, Appendix B — Formulas and Tables

URL (eCFR, current; amendment list ends "91 FR 65459, Oct. 15, 2026"):
https://www.ecfr.gov/current/title-31/subtitle-B/chapter-II/subchapter-A/part-356/appendix-Appendix%20B%20to%20Part%20356
(fetched via https://www.ecfr.gov/api/versioner/v1/full/2026-11-01/title-31.xml?part=356).
The formula images that eCFR would not serve were read from the govinfo PDF of the
7-1-25 edition, pages 440–441:
https://www.govinfo.gov/content/pkg/CFR-2025-title31-vol2/pdf/CFR-2025-title31-vol2-part356-appB.pdf

### Appendix B table of contents (verbatim)

> I. Computation of Interest on Treasury Bonds and Notes.
> II. Formulas for Conversion of Non-indexed Security Yields to Equivalent Prices.
> III. Formulas for Conversion of Inflation-Protected Security Yields to Equivalent Prices.
> IV. Formulas for Conversion of Floating Rate Note Discount Margins to Equivalent Prices
> V. Computation of Adjusted Values and Payment Amounts for Stripped Inflation-Protected Interest Components.
> VI. Computation of Purchase Price, Discount Rate, and Investment Rate (Coupon-Equivalent Yield) for Treasury Bills.

### Section I headings (verbatim)

> I. Computation of Interest on Treasury Bonds and Notes
> A. Treasury Non-indexed Securities
> B. Treasury Inflation-Protected Securities
> C. Treasury Floating Rate Notes
> D. Accrued Interest

I.D, verbatim paragraphs 1–4:

> 1. You will have to pay accrued interest on a Treasury bond or note when interest accrues prior
> to the issue date of the security. Because you receive a full interest payment despite having
> held the security for only a portion of the interest payment period, you must compensate us
> through the payment of accrued interest at settlement.
>
> 2. For a Treasury non-indexed security, if accrued interest covers a fractional portion of a
> full half-year period, the number of days in the full half-year period and the stated interest
> rate will determine the daily interest decimal to use in computing the accrued interest. We
> multiply the decimal by the number of days for which interest has accrued.
>
> 3. If a reopened bond or note has a long first interest payment period (a "long coupon"), and
> the dated date for the reopened issue is less than six full months before the first interest
> payment, the accrued interest will fall into two separate half-year periods. A separate daily
> interest decimal must be multiplied by the respective number of days in each half-year period
> during which interest has accrued.
>
> 4. We round all accrued interest computations to five decimal places for a $1,000 par amount,
> using normal rounding procedures. ...

### Section II: non-indexed yield to price, regular, short and long first periods

This section was not requested by name. It is the only official US text found that treats
short and long first coupons; superscripts are restored from the eCFR markup.

> Definitions
> P = price per 100 (dollars), rounded to six places, using normal rounding procedures.
> C = the regular annual interest per $100, payable semiannually, e.g., 6.125 (the decimal equivalent of a 6 1/8% interest rate).
> i = nominal annual rate of return or yield to maturity, based on semiannual interest payments and expressed in decimals, e.g., .0719.
> n = number of full semiannual periods from the issue date to maturity, except that, if the issue date is a coupon frequency date, n will be one less than the number of full semiannual periods remaining to maturity. Coupon frequency dates are the two semiannual dates based on the maturity date of each note or bond issue. ...
> r = (1) number of days from the issue date to the first interest payment (regular or short first payment period), or (2) number of days in fractional portion (or "initial short period") of long first payment period.
> s = (1) number of days in the full semiannual period ending on the first interest payment date (regular or short first payment period), or (2) number of days in the full semiannual period in which the fractional portion of a long first payment period falls, ending at the onset of the regular portion of the first interest payment.
> v^n = 1 / [1 + (i/2)]^n = present value of 1 due at the end of n periods.
> a_n⌉ = (1 − v^n) / (i/2) = v + v^2 + v^3 + ... + v^n = present value of 1 per period for n periods
> Special Case: If i = 0, then a_n⌉ = n. ...
> A = accrued interest.
>
> A. For non-indexed securities with a regular first interest payment period:
> Formula: P[1 + (r/s)(i/2)] = (C/2)(r/s) + (C/2)a_n⌉ + 100v^n.
>
> B. For non-indexed securities with a short first interest payment period:
> Formula: P[1 + (r/s)(i/2)] = (C/2)(r/s) + (C/2)a_n⌉ + 100v^n.
>
> C. For non-indexed securities with a long first interest payment period:
> Formula: P[1 + (r/s)(i/2)] = [(C/2)(r/s)]v + (C/2)a_n⌉ + 100v^n.

The worked examples give independent test figures:
- A: 8 3/4% bond issued 5/15/1990, due 5/15/2020, yield 8.84%, gives P = 99.057893.
- B: 8 1/2% note issued 4/2/1990, due 3/31/1992, yield 8.59%, r = 181, s = 183, gives P = 99.838183.
- C: 8 1/2% note issued 3/1/1990, due 5/15/1995, first coupon 11/15/1990, yield 8.53%, r = 75, s = 181, gives P = 99.805118.

### Section VI: Treasury bills (verbatim)

> VI. Computation of Purchase Price, Discount Rate, and Investment Rate (Coupon-Equivalent Yield) for Treasury Bills
>
> A. Conversion of the discount rate to a purchase price for Treasury bills of all maturities:
> Formula:
> P = 100 (1 − dr / 360).
> Where:
> d = discount rate, in decimals.
> r = number of days remaining to maturity.
> P = price per 100 (dollars).
> Example: For a bill issued November 24, 1989, due February 22, 1990, at a discount rate of 7.610%, solve for price per 100 (P). ... (4) P = 98.097500.
> Note: Purchase prices per $100 are rounded to six decimal places, using normal rounding procedures.
>
> B. Computation of purchase prices and discount amounts based on price per $100, for Treasury bills of all maturities:
> 1. To determine the purchase price of any bill, divide the par amount by 100 and multiply the resulting quotient by the price per $100.
> 2. To determine the discount amount for any bill, subtract the purchase price from the par amount of the bill.
>
> C. Conversion of prices to discount rates for Treasury bills of all maturities:
> Formula: [image; govinfo p. 440] d = [ (100 − P)/100 × 360/r ]
> Where:
> P = price per 100 (dollars).
> d = discount rate.
> r = number of days remaining to maturity.
> Example: For a 26-week bill issued December 30, 1982, due June 30, 1983, with a price of $95.934567 ... (3) d = .080415158. (4) d = 8.042%.
> Note: Prior to April 18, 1983, we sold all bills in price-basis auctions, in which discount rates calculated from prices were rounded to three places, using normal rounding procedures. Since that time, we have sold bills only on a discount rate basis.
>
> D. Calculation of investment rate (coupon-equivalent yield) for Treasury bills:
> 1. For bills of not more than one half-year to maturity:
> Formula: [image; govinfo p. 441] i = [ (100 − P)/P × y/r ]
> Where:
> i = investment rate, in decimals.
> P = price per 100 (dollars).
> r = number of days remaining to maturity.
> y = number of days in year following the issue date; normally 365, but if the period from the
> issue date to the same date 1 year ahead contains February 29, then y is 366. (e.g., 2020 is a
> leap year. Suppose the issue date for a 26-week bill is February 28, 2019. The date 1 year ahead
> is February 28, 2020. That 1-year period from the issue date of the bill does not contain
> "February 29," therefore y = 365. Now suppose the issue date of a 26-week bill is March 1, 2019.
> The date 1 year ahead is March 1, 2020. That 1-year period from the issue date of the bill
> contains "February 29," therefore y = 366.)
> Example: For a cash management bill issued June 1, 1990, due June 21, 1990, with a price of $99.559444 (computed from a discount rate of 7.930%) ... y = 365. ... (3) i = .080756. (4) i = 8.076%.
>
> 2. For bills of more than one half-year to maturity:
> Formula:
> P [1 + (r − y/2)(i/y)] (1 + i/2) = 100.
> This formula must be solved by using the quadratic equation, which is:
> ax^2 + bx + c = 0.
> Therefore, rewriting the bill formula in the quadratic equation form gives:
> [image] [ r/(2y) − .25 ] i^2 + ( r/y ) i + ( (P − 100)/P ) = 0
> and solving for "i" produces:
> [image] i = ( −b + √(b^2 − 4ac) ) / 2a
> Where:
> i = investment rate in decimals.
> b = r/y.
> a = (r/2y) − .25.
> c = (P−100)/P.
> P = price per 100 (dollars).
> r = number of days remaining to maturity.
> y = number of days in year following the issue date; [same definition as in D.1]
> Example: For a 52-week bill issued June 7, 1990, due June 6, 1991, with a price of $92.265000
> (computed from a discount rate of 7.65%) ... r = 364 ... y = 365. ... (5) i = .082373244 or (6) i = 8.237%.

### STRIPS / zero-coupon pricing in Part 356
**None.** Part 356 defines STRIPS (§ 356.2) and says how stripping works (§ 356.31, "How does the STRIPS program work?").
Appendix B Section V computes only the adjusted value and payment amount of stripped TIPS interest components.
No price/yield formula for STRIPS or any zero-coupon security appears anywhere in Part 356.

## SSCM, odd first and last coupon periods (given by the user, 2026-11-09)

> Odd short first coupon: the first coupon is prorated, 100·(C/f)·(days in odd period / E). Discount it using the fractional period DSC/E.
> Odd long first coupon: split the period into "quasi-coupon" periods. Accrue across each one, and discount the long coupon over the combined fraction.
> Odd last period: treat it as a fractional final period. The final cash flow is RV plus the prorated coupon, discounted with simple interest if settlement falls within that period.

## IFT, yield to worst (read 2026-11-15, #49)

IFT Notes for Level I CFA Program, *LM03 Introduction to Fixed Income Valuation*, part 4 (https://ift.world/booklets/fixed-income-introduction-to-fixed-income-valuation-part4/), verbatim:

> "Calculation of yield-to-call is the same as YTM where N = number of periods to call date and FV= call price."
> "Yield is calculated for every scenario. The lowest yield is called the yield-to-worst."
> "A bond with 4 years remaining until maturity is currently trading for 101.75 per 100 of par value. The bond offers a 5% coupon rate with interest paid semiannually. The bond is first callable in 2 years and is callable after that date on coupon dates according to the following schedule:" End of Year 2, 102.50; End of Year 3, 101.50; End of Year 4, 100.00.
> "PV = -101.75, FV = 102.5, N = 4, PMT = 2.5, CPT I/Y = 2.6342." "(2.6342 × 2 = 5.2684)"
> "The yield-to-worst is 4.52%." "Yield-to-first-call = 5.27%, Yield-to-second-call = 4.84%, and Yield to maturity = 4.52%."

Worked again in Python `decimal` (#49): 5.268308%, 4.836919%, 4.516879%.
