/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.time.daycount;

import java.time.LocalDate;
import java.time.Month;

/// The Actual/Actual (AFB) day count of the French banking federation (FBF), also called Actual/Actual (Euro): the
/// actual days of the period over 366 if a 29 February falls in it and 365 if not, with whole years counted back
/// from the end of a period longer than a year.
///
/// Sources:
/// - FBF, *Définitions communes aux additifs techniques*, Convention-Cadre AFB/FBF (2007), "Base Exact/Exact":
///   "fraction dont le numérateur est le nombre exact de jours écoulés durant cette période et dont le dénominateur
///   est 365 (ou 366 si un 29 février est inclus dans la Période d'Application). Si la Période d'Application est
///   supérieure à un an, la Base est déterminée de la façon suivante : - le nombre d'années entières est décompté
///   depuis la date de fin de Période d'Application, - ce nombre est augmenté de la fraction sur la période visée
///   calculée comme indiqué précédemment", with the example 10/02/94 to 30/06/97, 3 + 140/365. A period "inclut le
///   premier jour et exclut le dernier jour", so a 29 February is in it when it falls on or after the first date and
///   before the last.
/// - ISDA, *EMU and Market Conventions: Recent Developments* (25 November 1998), section 4, and *The Actual/Actual
///   Day Count Fraction* (3 June 1999): "When counting backwards for this purpose, if the last day of the relevant
///   period is 28th February, the full year should be counted back to the previous 28th February unless 29th
///   February exists, in which case, 29th February should be used."
/// - QuantLib, `ActualActual::AFB` (`ql/time/daycounters/actualactual.cpp`), which counts back a year at a time and
///   moves a count that lands on 28 February of a leap year to the 29th, as this class does.
///
/// The reference period plays no part.
///
/// Instances have no state; use [DayCounts#ACTUAL_ACTUAL_AFB].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class ActualActualAFBDayCount extends AbstractDayCount {

    /// Creates an Actual/Actual (AFB) day count. [DayCounts#ACTUAL_ACTUAL_AFB] is the shared instance.
    public ActualActualAFBDayCount() {
        super("Actual/Actual (AFB)");
    }

    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        return actualDays(firstDate, secondDate);
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
        if (firstDate.isAfter(secondDate)) {
            return -yearFraction(secondDate, firstDate);
        }
        // Count whole years back from the end, while a whole year still fits after the first date.
        LocalDate stubEnd = secondDate;
        int years = 0;
        while (true) {
            LocalDate yearBack = stubEnd.minusYears(1);
            if (yearBack.getMonth() == Month.FEBRUARY && yearBack.getDayOfMonth() == 28 && yearBack.isLeapYear()) {
                yearBack = yearBack.plusDays(1);
            }
            if (yearBack.isBefore(firstDate)) {
                break;
            }
            years++;
            stubEnd = yearBack;
        }
        final double denominator = containsLeapDayFromFirst(firstDate, stubEnd) ? 366.0 : 365.0;
        return years + actualDays(firstDate, stubEnd) / denominator;
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        return yearFraction(firstDate, secondDate);
    }

    /// Whether a 29 February falls on or after `start` and before `end`, the days the FBF's period includes.
    private static boolean containsLeapDayFromFirst(final LocalDate start, final LocalDate end) {
        return leapDays(start.minusDays(1), end.minusDays(1)) > 0;
    }
}
