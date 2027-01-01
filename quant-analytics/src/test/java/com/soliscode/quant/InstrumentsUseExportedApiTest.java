/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant;

import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.classfile.constantpool.Utf8Entry;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.calc.CompiledCashflows;
import com.soliscode.quant.guide.RangeAccrualTerms;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.instrument.Swap;
import com.soliscode.quant.pricing.PricingEngine;
import com.soliscode.quant.schedule.PeriodLength;
import com.soliscode.quant.terms.BondTerms;
import com.soliscode.quant.terms.EqualInstalments;
import com.soliscode.quant.terms.FloatingCouponTerms;
import com.soliscode.quant.terms.LevelPayments;
import com.soliscode.quant.terms.ScheduledPrincipal;
import com.soliscode.quant.terms.SinkingFund;
import com.soliscode.quant.terms.SwapTerms;
import com.soliscode.quant.terms.catalog.BondTypes;

import static org.assertj.core.api.Assertions.assertThat;

/// The check of goal 3 (F-002 requirements R-60, design section 14): the instruments, their terms and the user guide's
/// worked example are built on the exported API alone, so a caller could have written each of them.
///
/// It reads the compiled classes, and every name of a class of `com.soliscode.quant` in their constant pools: with
/// slashes, as class entries, descriptors, signatures and annotations have it, or with dots, as javac leaves an enum
/// constant that is a `case` of a pattern `switch`. It cannot see what the compiler leaves no trace of: a constant in a
/// `case` label or an annotation's value, a type argument in a method's body, an annotation kept in the source alone,
/// and an import alone.
@DisplayName("The instruments use only the exported API")
class InstrumentsUseExportedApiTest {

    private static final String ROOT = "com.soliscode.quant";
    private static final String GUIDE = ROOT + ".guide";
    private static final Set<String> INSTRUMENTS = Set.of(ROOT + ".instrument", ROOT + ".terms",
            ROOT + ".terms.catalog");
    private static final Set<String> ENGINE = Set.of(ROOT + ".calc", ROOT + ".pricing");

    private static final Pattern NAME = Pattern.compile("com([./])soliscode\\1quant(?:\\1[\\w$]+)+");

    @Test
    @DisplayName("No instrument, no part of its terms and no class of the guide's example names a package that is not "
            + "exported")
    void instrumentsNameOnlyExportedPackages() throws IOException, URISyntaxException {
        final List<String> instruments = classesOf(PricingEngine.class, INSTRUMENTS);
        final List<String> example = classesOf(RangeAccrualTerms.class, Set.of(GUIDE));
        assertThat(instruments).as("the classes read").contains(Bond.class.getName(), Swap.class.getName(),
                BondTerms.class.getName(), SwapTerms.class.getName(), FloatingCouponTerms.class.getName(),
                ScheduledPrincipal.class.getName(), EqualInstalments.class.getName(), LevelPayments.class.getName(),
                SinkingFund.class.getName(), BondTypes.class.getName());
        assertThat(example).as("the example's classes read").contains(RangeAccrualTerms.class.getName(),
                GUIDE + ".AddingAnInstrumentTest");

        final Set<String> ofTheExample = new HashSet<>(ExportedApiTest.EXPORTED);
        ofTheExample.add(GUIDE);
        final List<String> offenders = new ArrayList<>(outside(PricingEngine.class, instruments,
                ExportedApiTest.EXPORTED));
        offenders.addAll(outside(RangeAccrualTerms.class, example, ofTheExample));

        assertThat(offenders).as("uses of a package that is not exported").isEmpty();
    }

    @Test
    @DisplayName("The check finds a type that is not exported in a method's body, a descriptor and a type argument")
    void theCheckFindsAnOffender() throws IOException, URISyntaxException {
        for (final Class<?> offender : List.of(InABody.class, InADescriptor.class, InATypeArgument.class)) {
            assertThat(outside(offender, List.of(offender.getName()), ExportedApiTest.EXPORTED))
                    .containsExactly(offender.getName() + ": " + CompiledCashflows.class.getName());
        }
    }

    @Test
    @DisplayName("The check finds an enum that a class names only as the case of a pattern switch")
    void theCheckFindsAnEnumCase() throws IOException, URISyntaxException {
        final Set<String> withoutSchedule = new HashSet<>(ExportedApiTest.EXPORTED);
        withoutSchedule.remove(ROOT + ".schedule");

        assertThat(outside(InACase.class, List.of(InACase.class.getName()), withoutSchedule)).containsExactly(
                InACase.class.getName() + ": " + PeriodLength.class.getName());
    }

    @Test
    @DisplayName("The check finds a package that a string names, and reads a class's name that ends a sentence")
    void theCheckReadsText() throws IOException, URISyntaxException {
        assertThat(outside(InText.class, List.of(InText.class.getName()), ExportedApiTest.EXPORTED))
                .containsExactly(InText.class.getName() + ": com.soliscode.quant.calc");
        assertThat(namedBy(InText.class, InText.class.getName())).contains(BondTerms.class.getName());
    }

    @Test
    @DisplayName("No class of the engine names an instrument or its terms")
    void theEngineNamesNoInstrument() throws IOException, URISyntaxException {
        final List<String> engine = classesOf(PricingEngine.class, ENGINE);
        assertThat(engine).as("the classes read").contains(PricingEngine.class.getName(),
                CompiledCashflows.class.getName());

        final List<String> offenders = new ArrayList<>();
        for (final String className : engine) {
            for (final String named : namedBy(PricingEngine.class, className)) {
                if (INSTRUMENTS.contains(packageNamed(named))) {
                    offenders.add(className + ": " + named);
                }
            }
        }
        assertThat(offenders).as("uses of an instrument or its terms in the engine").isEmpty();
    }

    /// The classes of some packages, from the directory that holds another class's file.
    private static List<String> classesOf(final Class<?> beside, final Set<String> packages)
            throws IOException, URISyntaxException {
        return ExportedApiTest.classNames(beside).stream()
                .filter(name -> packages.contains(ExportedApiTest.packageOf(name))).toList();
    }

    /// What some classes name in a package of this library that is not allowed, each as "class: what it names".
    /// The classes are in the directory that holds another class's file.
    private static List<String> outside(final Class<?> beside, final List<String> classNames,
            final Set<String> allowed) throws IOException, URISyntaxException {
        final List<String> offenders = new ArrayList<>();
        for (final String className : classNames) {
            for (final String named : namedBy(beside, className)) {
                if (!allowed.contains(packageNamed(named))) {
                    offenders.add(className + ": " + named);
                }
            }
        }
        return offenders;
    }

    /// The package that a name is of, or the name itself where it is a package's.
    private static String packageNamed(final String name) {
        final boolean isPackage = ExportedApiTest.EXPORTED.contains(name)
                || ExportedApiTest.NOT_EXPORTED.contains(name);
        return isPackage ? name : ExportedApiTest.packageOf(name);
    }

    /// The classes and packages of this library that a class's constant pool names, in order. The file is read from the
    /// directory that holds another class's, and not by its name from the class path, where a test class of the same
    /// name would come first.
    private static Set<String> namedBy(final Class<?> beside, final String className)
            throws IOException, URISyntaxException {
        final Path file = ExportedApiTest.classRoot(beside).resolve(className.replace('.', '/') + ".class");
        final Set<String> names = new TreeSet<>();
        for (final PoolEntry entry : ClassFile.of().parse(file).constantPool()) {
            if (entry instanceof Utf8Entry text) {
                final Matcher matcher = NAME.matcher(text.stringValue());
                while (matcher.find()) {
                    names.add(matcher.group().replace('/', '.'));
                }
            }
        }
        return names;
    }

    /// Names a type of `calc` in a method's body alone.
    static final class InABody {
        Object use() {
            return CompiledCashflows.class;
        }
    }

    /// Names a type of `calc` in a method's descriptor alone.
    abstract static class InADescriptor {
        abstract void use(CompiledCashflows compiled);
    }

    /// Names a type of `calc` in a type argument of a method's signature alone.
    abstract static class InATypeArgument {
        abstract List<CompiledCashflows> use();
    }

    /// Names a package that is not exported, and a class of one that is at the end of a sentence.
    static final class InText {
        List<String> use() {
            return List.of("com.soliscode.quant.calc", "See com.soliscode.quant.terms.BondTerms.");
        }
    }

    /// Names [PeriodLength] as a `case` alone, for which javac leaves no class entry.
    static final class InACase {
        boolean use(final Object value) {
            return switch (value) {
                case PeriodLength.REGULAR -> true;
                default -> false;
            };
        }
    }
}
