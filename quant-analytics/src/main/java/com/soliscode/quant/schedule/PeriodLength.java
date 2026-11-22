/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.schedule;

import java.time.LocalDate;

/**
 * Represents the category of length for a period. A periodic schedule will have a series of uniform, fixed length
 * periods. In some cases the first or last period differs in length from the rest of the period. When these
 * differences occur, the period may be either longer or shorter than the regular period.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public enum PeriodLength {

  /** period length for a period that is shorter than the regular periods. */
  SHORT,

  /** period length for a period that is a regular periods. */
  REGULAR,

  /** period length for a period that is longer than the regular periods. */
  LONG,

  /** period length for a period that is not part of a periodic schedule. */
  NONPERIODIC;

  /**
   * Determines the period length based on the end date for the last period.
   * @param expectedEndDate the expected date for the end of the period if it were a regular period.
   * @param actualEndDate the actual end date of the period.
   * @return the period length.
   */
  public static PeriodLength basedOnEndDate(final LocalDate expectedEndDate, final LocalDate actualEndDate) {
      if (actualEndDate.isAfter(expectedEndDate)) {
          return LONG;
      } else if (actualEndDate.isBefore(expectedEndDate)) {
          return SHORT;
      } else {
          return REGULAR;
      }
  }

  /**
   * Determines the period length based on the start date for the first period.
   * @param expectedStartDate the expected date for the start of the period if it were a regular period.
   * @param actualStartDate the actual start date of the period.
   * @return the period length.
   */
  public static PeriodLength basedOnStartDate(final LocalDate expectedStartDate, final LocalDate actualStartDate) {
    if (actualStartDate.isBefore(expectedStartDate)) {
      return LONG;
    } else if (actualStartDate.isAfter(expectedStartDate)) {
      return SHORT;
    } else {
      return REGULAR;
    }
  }
}
