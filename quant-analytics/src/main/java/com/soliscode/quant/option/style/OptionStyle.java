package com.soliscode.quant.option.style;

import java.time.LocalDate;
import java.util.List;

import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedOptionEval;

/**
 * The option style determines when the holder of an option can exercise it. Each instance of option style will contain
 * all the data required to determine the possible option exercise dates for the option in any time period.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface OptionStyle {

    /**
     * Gets the first date that the option can be exercised.
     *
     * @return the start date of the option.
     */
    LocalDate getInitialExerciseDate();

    /**
     * Gets the last date that the option can be exercised.
     *
     * @return the end date of the options.
     */
    LocalDate getExpirationDate();

    /**
     * Gets the number of days of notice required before the option can be exercised. If notice of the exercise of
     * the option has not been given yet, this is the minimum number of days before it can be exercised.
     *
     * @return the number of notice days for the option.
     */
    int getNoticeDays();

    /**
     * Gets the days of notice after trade: the number of days after the trade date before notice of exercise can
     * first be given (F-006 requirements D-6). MSRB Rule G-15(a)(i)(A)(5)(c)(iv)(B) assumes "that a notice of call may
     * be issued on the day after trade date", one day after trade; a market with no such rule has none. The earliest
     * exercise date, the last notice date and the exercise dates all count it.
     *
     * @return the days of notice after trade, zero or more.
     */
    int getNoticeAfterTradeDays();

    /**
     * Gets a copy of this style with other days of notice after trade, every other field the same.
     *
     * @param noticeAfterTradeDays the days after the trade date before notice can first be given.
     * @return the style with those days; this style if it already has them.
     * @throws IllegalArgumentException if `noticeAfterTradeDays` is negative.
     */
    OptionStyle withNoticeAfterTradeDays(int noticeAfterTradeDays);

    /**
     * Whether the days of notice after trade are given: the caller's setting, zero included, which a bond keeps over
     * its market's (F-006 requirements R-21, design 10.5). A style whose days are not given takes the market's when
     * the bond is built. By default a style gives its days where they are not zero.
     *
     * @return `true` if the days of notice after trade are given, `false` if the market's are to be used.
     */
    default boolean isNoticeAfterTradeDaysGiven() {
        return getNoticeAfterTradeDays() != 0;
    }

    /**
     * Gets a copy of this style with the market's days of notice after trade, every other field the same: the days
     * are set and not given (F-006 design 10.5), so the style takes another market's days when it is reused there.
     * By default it is {@link #withNoticeAfterTradeDays}.
     *
     * @param noticeAfterTradeDays the market's days after the trade date before notice can first be given.
     * @return the style with those days, not given; this style if it already has them, not given.
     * @throws IllegalArgumentException if `noticeAfterTradeDays` is negative.
     */
    default OptionStyle withMarketNoticeAfterTradeDays(final int noticeAfterTradeDays) {
        return withNoticeAfterTradeDays(noticeAfterTradeDays);
    }

    /**
     * Gets the dates on which the option can be exercised after the trade date. If an exercise date is equal to the
     * trade date, it will not be included. all the exercise date will be after the trade date, and after any
     * required notice period as defined by the {@link #getNoticeDays()} method.
     *
     * @param tradeDate the date the instrument is traded.
     * @return the dates on which the option can be exercised.
     */
    List<LocalDate> getExerciseDates(LocalDate tradeDate);

    /**
     * Determines the dates on which the option should be evaluated based upon the dates being used by an valuation
     * model. The model dates are the dates on which the model will evaluation the present value of the security. For
     * options with discrete exercise dates, this method will return possible exercise dates that are the same as for
     * the {@link #getExerciseDates(LocalDate)} method. For options with continuous exercise (e.g. American options),
     * the model dates will be considered the possible exercise dates. all the exercise date will be after the trade
     * date, and after any required notice period as defined by the {@link #getNoticeDays()} method.
     *
     * This method returns instances of {@link EmbeddedOptionEval}, each of which is a pair containing the potential
     * exercise date and the options. This is done so that the results can be easily combined with the results for
     * other embedded options.
     *
     * @param option     The option being evaluated.
     * @param tradeDate  The date the bond is traded.
     * @param modelDates The dates on which the model will evaluate options.
     * @return the option evaluations for the model to perform.
     */
    List<EmbeddedOptionEval> getEvaluationsForModel(EmbeddedOption option, LocalDate tradeDate,
            List<LocalDate> modelDates);

    /**
     * Gets the first date that the option could be exercised: the later of its initial exercise date and the trade
     * date plus the days of notice after trade plus the notice days.
     *
     * @param tradeDate  the date the bond is traded.
     * @return the earliest date that bond could be called after the days of notice after trade and the notice period.
     */
    LocalDate getEarliestExerciseDate(LocalDate tradeDate);

    /**
     * Gets the last trade date from which notice of exercise on the expiration date can still be given: the
     * expiration date less the notice days and the days of notice after trade.
     *
     * @return the last trade date on which notice of option exercise can be given.
     */
    LocalDate getLastNoticeDate();
}
