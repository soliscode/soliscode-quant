/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.model.IndexPath;
import com.soliscode.quant.model.Symbol;

/// How a leg's payments follow an index (F-002 requirements R-22 to R-27). Each payment is the real one times the index
/// ratio of its date: the level that [IndexReference] gives for the date over the base.
///
/// @param index     the symbol of the index in the scenario.
/// @param reference which level of it applies to a day.
/// @param base      the level the payments are measured from.
/// @param rounding  how the level and the ratio are rounded.
/// @param floor     what is still paid when the index has fallen below its base.
/// @param uplift    when the rise of the principal is paid.
/// @param indexDate the date of a payment that its ratio is taken on.
public record IndexationTerms(Symbol<IndexPath> index, IndexReference reference, IndexBase base,
        IndexRounding rounding, DeflationFloor floor, UpliftPayment uplift, IndexDate indexDate) {

    /// Checks the parts.
    ///
    /// @param index     the symbol of the index in the scenario.
    /// @param reference which level of it applies to a day.
    /// @param base      the level the payments are measured from.
    /// @param rounding  how the level and the ratio are rounded.
    /// @param floor     what is still paid when the index has fallen below its base.
    /// @param uplift    when the rise of the principal is paid.
    /// @param indexDate the date of a payment that its ratio is taken on.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `uplift` if it is paid with the coupons and the floor is not
    ///         [DeflationFloor#PRINCIPAL_AND_COUPONS_RATCHET], or the reverse: no bond that was read has one without
    ///         the other, and what the coupons would then be measured from is not known.
    public IndexationTerms {
        Objects.requireNonNull(index, "index");
        Objects.requireNonNull(reference, "reference");
        Objects.requireNonNull(base, "base");
        Objects.requireNonNull(rounding, "rounding");
        Objects.requireNonNull(floor, "floor");
        Objects.requireNonNull(uplift, "uplift");
        Objects.requireNonNull(indexDate, "indexDate");
        if ((uplift == UpliftPayment.WITH_COUPONS) != (floor == DeflationFloor.PRINCIPAL_AND_COUPONS_RATCHET)) {
            throw new IllegalArgumentException("uplift: " + UpliftPayment.WITH_COUPONS + " and the floor "
                    + DeflationFloor.PRINCIPAL_AND_COUPONS_RATCHET + " go together, not " + uplift + " and " + floor);
        }
    }

    /// Returns a builder. Every part is required but the index date, which is [IndexDate#SCHEDULED] by default.
    ///
    /// @return a new builder.
    public static Builder builder() {
        return new Builder();
    }

    /// Returns a builder that holds these terms' parts.
    ///
    /// @return a new builder.
    public Builder toBuilder() {
        return new Builder().setIndex(index).setReference(reference).setBase(base).setRounding(rounding)
                .setFloor(floor).setUplift(uplift).setIndexDate(indexDate);
    }

    /// A builder of [IndexationTerms].
    public static final class Builder
            implements com.soliscode.common.core.builder.Builder<Builder, IndexationTerms> {

        private @Nullable Symbol<IndexPath> index;
        private @Nullable IndexReference reference;
        private @Nullable IndexBase base;
        private @Nullable IndexRounding rounding;
        private @Nullable DeflationFloor floor;
        private @Nullable UpliftPayment uplift;
        private IndexDate indexDate = IndexDate.SCHEDULED;

        private Builder() {
        }

        /// Sets the symbol of the index in the scenario.
        ///
        /// @param indexArg the symbol.
        /// @return this builder.
        public Builder setIndex(final Symbol<IndexPath> indexArg) {
            this.index = Objects.requireNonNull(indexArg, "index");
            return this;
        }

        /// Sets which level of the index applies to a day.
        ///
        /// @param referenceArg the reference.
        /// @return this builder.
        public Builder setReference(final IndexReference referenceArg) {
            this.reference = Objects.requireNonNull(referenceArg, "reference");
            return this;
        }

        /// Sets the level the payments are measured from.
        ///
        /// @param baseArg the base.
        /// @return this builder.
        public Builder setBase(final IndexBase baseArg) {
            this.base = Objects.requireNonNull(baseArg, "base");
            return this;
        }

        /// Sets how the level and the ratio are rounded.
        ///
        /// @param roundingArg the rounding.
        /// @return this builder.
        public Builder setRounding(final IndexRounding roundingArg) {
            this.rounding = Objects.requireNonNull(roundingArg, "rounding");
            return this;
        }

        /// Sets what is still paid when the index has fallen below its base.
        ///
        /// @param floorArg the floor.
        /// @return this builder.
        public Builder setFloor(final DeflationFloor floorArg) {
            this.floor = Objects.requireNonNull(floorArg, "floor");
            return this;
        }

        /// Sets when the rise of the principal is paid.
        ///
        /// @param upliftArg the uplift.
        /// @return this builder.
        public Builder setUplift(final UpliftPayment upliftArg) {
            this.uplift = Objects.requireNonNull(upliftArg, "uplift");
            return this;
        }

        /// Sets the date of a payment that its ratio is taken on.
        ///
        /// @param indexDateArg the date.
        /// @return this builder.
        public Builder setIndexDate(final IndexDate indexDateArg) {
            this.indexDate = Objects.requireNonNull(indexDateArg, "indexDate");
            return this;
        }

        @Override
        public Builder self() {
            return this;
        }

        @Override
        public Builder copy() {
            final Builder copy = new Builder();
            copy.index = index;
            copy.reference = reference;
            copy.base = base;
            copy.rounding = rounding;
            copy.floor = floor;
            copy.uplift = uplift;
            copy.indexDate = indexDate;
            return copy;
        }

        /// Builds the indexation.
        ///
        /// @return the indexation.
        /// @throws com.soliscode.common.core.builder.IncompleteBuilderException naming a required part that was not
        ///         given.
        /// @throws IllegalArgumentException as the constructor does.
        @Override
        public IndexationTerms build() {
            return new IndexationTerms(Required.setting(index, "index"), Required.setting(reference, "reference"),
                    Required.setting(base, "base"), Required.setting(rounding, "rounding"),
                    Required.setting(floor, "floor"), Required.setting(uplift, "uplift"), indexDate);
        }
    }
}
