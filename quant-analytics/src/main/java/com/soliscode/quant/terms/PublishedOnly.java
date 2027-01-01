/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.model.IndexPath;
import com.soliscode.quant.model.MissingFactorException;

/// The published levels of a path, which stops whoever reads another: a projection, or a month the path has not. It is
/// how a quotation learns whether an amount is known, for a caller's own [IndexReference] too (F-002 design section
/// 5). A daily value is judged by its month.
final class PublishedOnly implements IndexPath {

    private final IndexPath path;

    private PublishedOnly(final IndexPath pathArg) {
        this.path = pathArg;
    }

    /// Whether what reads a path reads published levels alone.
    ///
    /// @param path   the path.
    /// @param reader what reads it.
    /// @return `true` if every level it reads is published.
    static boolean suffices(final IndexPath path, final Consumer<IndexPath> reader) {
        try {
            reader.accept(new PublishedOnly(path));
            return true;
        } catch (final NotPublishedException e) {
            return false;
        }
    }

    @Override
    public double getLevel(final YearMonth month) {
        requirePublished(month);
        try {
            return path.getLevel(month);
        } catch (final MissingFactorException e) {
            throw new NotPublishedException(e);
        }
    }

    @Override
    public Double getAtDate(final LocalDate date) {
        requirePublished(YearMonth.from(date));
        try {
            return path.getAtDate(date);
        } catch (final MissingFactorException e) {
            throw new NotPublishedException(e);
        }
    }

    @Override
    public YearMonth getLastPublishedMonth() {
        return path.getLastPublishedMonth();
    }

    private void requirePublished(final YearMonth month) {
        if (month.isAfter(path.getLastPublishedMonth())) {
            throw new NotPublishedException(null);
        }
    }

    /// A level that is not published was read.
    private static final class NotPublishedException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        NotPublishedException(final @Nullable Throwable cause) {
            super("a level that is not published", cause);
        }
    }
}
