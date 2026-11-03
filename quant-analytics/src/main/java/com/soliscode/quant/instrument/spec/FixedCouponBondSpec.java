package com.soliscode.quant.instrument.spec;

import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.*;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.rate.*;
import com.soliscode.quant.schedule.RollConvention;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustment;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.daycount.DayCount;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

public abstract class FixedCouponBondSpec extends CouponBondSpec<FixedCouponBond.Builder, FixedCouponBond> {

    protected void setDefaultsFromMarket(FixedCouponBond.Builder builder, final BondMarket market) {
        super.setDefaultsFromMarket(builder, market);
        builder.setOptionConvention(market.getDefaultOptionConvention());
    }

    @Override
    public FixedCouponBond build(FixedCouponBond.Builder builder) {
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
        InterestRateBasis yieldBasis = new InterestRateBasis(yieldDayCount, yieldCompounding, yieldFrequency);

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
                optionConvention);
    }
}
