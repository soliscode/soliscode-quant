/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms.catalog;

import java.net.URI;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/// A document that conventions of a type of bond or of swap come from (F-002 requirement R-43).
///
/// @param document the document, with the part of it.
/// @param issuer   who issued it.
/// @param uri      where it was read, or empty for one that is not on the web.
/// @param read     the date it was read.
/// @param settings the conventions it gives.
public record Source(String document, String issuer, Optional<URI> uri, LocalDate read, Set<TermsSetting> settings) {

    /// Checks the parts, and copies the settings.
    ///
    /// @param document the document, with the part of it.
    /// @param issuer   who issued it.
    /// @param uri      where it was read, if it is on the web.
    /// @param read     the date it was read.
    /// @param settings the conventions it gives.
    /// @throws NullPointerException if an argument is `null`.
    public Source {
        Objects.requireNonNull(document, "document");
        Objects.requireNonNull(issuer, "issuer");
        Objects.requireNonNull(uri, "uri");
        Objects.requireNonNull(read, "read");
        settings = Set.copyOf(Objects.requireNonNull(settings, "settings"));
    }
}
