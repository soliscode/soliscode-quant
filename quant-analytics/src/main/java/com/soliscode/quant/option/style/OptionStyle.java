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
     * Gets the first date that the option could be called based solely upon the notice period.
     *
     * @param tradeDate  the date the bond is traded.
     * @return the earliest date that bond could be called after the notice period.
     */
    LocalDate getEarliestExerciseDate(LocalDate tradeDate);

    /**
     * Gets the last day that notice of option exercise can be given before expiration.
     *
     * @return the last day that notice of option exercise can be given.
     */
    LocalDate getLastNoticeDate();
}
