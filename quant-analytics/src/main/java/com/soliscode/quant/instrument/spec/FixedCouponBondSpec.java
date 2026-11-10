package com.soliscode.quant.instrument.spec;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConvention;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustment;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.daycount.DayCount;

/// The base class for fixed coupon bond specifications. It builds a [FixedCouponBond] from the values in its
/// builder.
public abstract class FixedCouponBondSpec extends CouponBondSpec<FixedCouponBond.Builder, FixedCouponBond> {

    /// Creates a new `FixedCouponBondSpec`.
    public FixedCouponBondSpec() {
    }

    /// Sets the coupon bond defaults (see [CouponBondSpec]) in the builder, the market's default option convention
    /// among them: the builder's `setMarket` sets it, so the specification and a caller's `setMarket` agree.
    ///
    /// @param builder The builder to set the values in.
    /// @param market  The market to take the values from.
    @Override
    protected void setDefaultsFromMarket(final FixedCouponBond.Builder builder, final BondMarket market) {
        super.setDefaultsFromMarket(builder, market);
    }

    @Override
    public FixedCouponBond build(final FixedCouponBond.Builder builder) {
        BondMarket market = builder.getMarket().orElseThrow(missingField("Market"));

        LocalDate maturityDate = builder.getMaturityDate().orElseThrow(missingField("MaturityDate"));
        double annualRate = builder.getAnnualRate().orElseThrow(missingField("AnnualRate"));

        Frequency frequency = builder.getCouponFrequency().orElseThrow(missingField("CouponFrequency"));
        Compounding compounding = builder.getCouponCompounding().orElseThrow(missingField("CouponCompounding"));
        DayCount dayCounter = builder.getCouponDayCount().orElseThrow(missingField("CouponDayCount"));
        InterestRateBasis interestBasis = new InterestRateBasis(dayCounter, compounding, frequency);
        FixedRate couponRate = new FixedRate(annualRate, interestBasis);

        Calendar calendar = builder.getHolidayCalendar().orElseThrow(missingField("HolidayCalendar"));
        DateAdjustment adjuster = builder.getDateAdjustment().orElseThrow(missingField("DateAdjustment"));
        RollConvention rollConvention = builder.getRollConvention().orElseThrow(missingField("RollConvention"));

        DayCount yieldDayCount = builder.getYieldDayCount().orElseThrow(missingField("YieldDayCount"));
        Frequency yieldFrequency = builder.getYieldFrequency().orElseThrow(missingField("YieldFrequency"));
        Compounding yieldCompounding = builder.getYieldCompounding().orElseThrow(missingField("YieldCompounding"));
        // A yield basis the caller set is used as given; any other is taken from the market's convention when the
        // bond is built (F-006 design section 4).
        Optional<InterestRateBasis> yieldBasis = builder.isYieldBasisGiven()
                ? Optional.of(new InterestRateBasis(yieldDayCount, yieldCompounding, yieldFrequency,
                        builder.getYieldFinalPeriodBasis().orElse(null)))
                : Optional.empty();

        Double originalNotional = builder.getOriginalNotional().orElseThrow(missingField("OriginalNotional"));

        double offeringYield = builder.getOfferingYield().orElse(annualRate);
        double offeringPrice = builder.getOfferingPrice().orElse(originalNotional);

        OptionConvention optionConvention = builder.getOptionConvention().orElseThrow(missingField("OptionConvention"));
        PriceConvention priceConvention = builder.getPriceConvention().orElseThrow(missingField("PriceConvention"));

        List<EmbeddedOption> unmodifiableOptions = Collections.unmodifiableList(builder.getOptions());
        LocalDate firstSettleDate = builder.getFirstSettleDate().orElseThrow(missingField("FirstSettleDate"));

        return new FixedCouponBond(market, firstSettleDate, maturityDate, calendar, yieldBasis,
                originalNotional, adjuster, couponRate, rollConvention, builder.getFirstRegularDate(),
                builder.getLastRegularDate(), offeringYield, offeringPrice, priceConvention, unmodifiableOptions,
                optionConvention, builder.isCouponDayCountGiven());
    }
}
