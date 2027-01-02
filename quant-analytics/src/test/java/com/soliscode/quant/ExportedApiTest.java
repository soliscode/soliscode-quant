/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.pricing.PricingEngine;

import static org.assertj.core.api.Assertions.assertThat;

/// The exported API (F-001 R-34, R-35, design section 13). Until `module-info.java` can declare the exports (D-7),
/// the two lists here are the module's API contract: every package of the module is in one of them, and no public or
/// protected signature of a type in an exported package names a Hipparchus type or a type of a package that is not
/// exported. The classes are read from the main class directory on the test class path.
class ExportedApiTest {

    /// The exported packages: every package of the module but those [#NOT_EXPORTED] names.
    static final Set<String> EXPORTED = Set.of(
            "com.soliscode.quant",
            "com.soliscode.quant.cashflows",
            "com.soliscode.quant.instrument",
            "com.soliscode.quant.market",
            "com.soliscode.quant.market.catalog",
            "com.soliscode.quant.market.quote",
            "com.soliscode.quant.market.us",
            "com.soliscode.quant.math.solver",
            "com.soliscode.quant.model",
            "com.soliscode.quant.model.curve",
            "com.soliscode.quant.model.curve.interpolate",
            "com.soliscode.quant.model.lattice",
            "com.soliscode.quant.model.termstructure",
            "com.soliscode.quant.option",
            "com.soliscode.quant.pricing",
            "com.soliscode.quant.rate",
            "com.soliscode.quant.schedule",
            "com.soliscode.quant.terms",
            "com.soliscode.quant.terms.catalog",
            "com.soliscode.quant.time",
            "com.soliscode.quant.time.adjust",
            "com.soliscode.quant.time.calendar",
            "com.soliscode.quant.time.calendar.africa",
            "com.soliscode.quant.time.calendar.americas",
            "com.soliscode.quant.time.calendar.asiapacific",
            "com.soliscode.quant.time.calendar.catalog",
            "com.soliscode.quant.time.calendar.europe",
            "com.soliscode.quant.time.calendar.middleeast",
            "com.soliscode.quant.time.calendar.orthodox",
            "com.soliscode.quant.time.calendar.us",
            "com.soliscode.quant.time.calendar.western",
            "com.soliscode.quant.time.daycount",
            "com.soliscode.quant.time.series");

    /// The packages that are not exported (design section 13; `architecture.md` section 3).
    static final Set<String> NOT_EXPORTED = Set.of(
            "com.soliscode.quant.calc",
            "com.soliscode.quant.math",
            "com.soliscode.quant.math.algebra");

    private static final String HIPPARCHUS = "org.hipparchus.";

    private static final String MODULE_PREFIX = "com.soliscode.quant.";

    private static final String DERIVATIVE_STRUCTURE = "org.hipparchus.analysis.differentiation.DerivativeStructure";

    @Test
    @DisplayName("Every package of the module is either exported or not exported, and each list names only packages "
            + "that exist")
    void everyPackageIsPlaced() throws IOException, URISyntaxException {
        final Set<String> packages = new TreeSet<>();
        for (final String className : classNames(PricingEngine.class)) {
            packages.add(packageOf(className));
        }

        final Set<String> unplaced = new TreeSet<>(packages);
        unplaced.removeAll(EXPORTED);
        unplaced.removeAll(NOT_EXPORTED);
        final Set<String> stale = new TreeSet<>(EXPORTED);
        stale.addAll(NOT_EXPORTED);
        stale.removeAll(packages);

        assertThat(unplaced).as("packages in neither list").isEmpty();
        assertThat(stale).as("listed packages that do not exist").isEmpty();
        assertThat(EXPORTED).as("packages in both lists").doesNotContainAnyElementsOf(NOT_EXPORTED);
    }

    @Test
    @DisplayName("No public or protected signature in an exported package names a Hipparchus type or a type of a "
            + "package that is not exported")
    void exportedSignaturesNameOnlyExportedTypes() throws IOException, URISyntaxException, ClassNotFoundException {
        final List<String> offenders = new ArrayList<>();
        final ClassLoader loader = ExportedApiTest.class.getClassLoader();
        for (final String className : classNames(PricingEngine.class)) {
            if (className.endsWith(".package-info") || !EXPORTED.contains(packageOf(className))) {
                continue;
            }
            final Class<?> type = Class.forName(className, false, loader);
            if (isApi(type)) {
                checkType(type, offenders, new HashSet<>());
            }
        }
        assertThat(offenders).as("signatures that name a type outside the exported API").isEmpty();
    }

    @Test
    @DisplayName("The check finds a Hipparchus type and a type of a package that is not exported, in a member "
            + "declared or inherited from a supertype that is not public")
    void theCheckFindsAnOffender() {
        final List<String> offenders = new ArrayList<>();
        checkType(Offending.class, offenders, new HashSet<>());
        assertThat(offenders).hasSize(7)
                .anyMatch(offender -> offender.startsWith(HiddenBase.Nested.class.getName() + "#nested return: "))
                .anyMatch(offender -> offender.contains("#hipparchus parameters: org.hipparchus."))
                .anyMatch(offender -> offender.contains("com.soliscode.quant.math.algebra.Algebra"))
                .anyMatch(offender -> offender.contains("com.soliscode.quant.calc.CompiledCashflows"))
                .anyMatch(offender -> offender.contains("from " + HiddenBase.class.getName() + ")#inherited return"))
                .anyMatch(offender -> offender.contains("from " + HiddenInterface.class.getName() + ")#fromInterface"))
                .anyMatch(offender -> offender.contains("from " + HiddenBase.class.getName() + ") superclass"));
    }

    @Test
    @DisplayName("The check finds a type outside the exported API in a type parameter's bound, a constructor, an "
            + "array, a generic array, a thrown type and an owner type")
    void theCheckWalksEveryKindOfType() {
        final List<String> offenders = new ArrayList<>();
        checkType(Walked.class, offenders, new HashSet<>());
        final String owner = Walked.class.getName();
        assertThat(offenders).containsExactlyInAnyOrder(
                owner + " type parameters: com.soliscode.quant.math.algebra.Algebra",
                owner + "#<init> parameters: com.soliscode.quant.calc.CompiledCashflows",
                owner + "#bounded type parameters: " + DERIVATIVE_STRUCTURE,
                owner + "#bounded parameters: " + DERIVATIVE_STRUCTURE,
                owner + "#bounded return: " + DERIVATIVE_STRUCTURE,
                owner + "#array return: " + DERIVATIVE_STRUCTURE,
                owner + "#genericArray return: " + DERIVATIVE_STRUCTURE,
                owner + "#throwing throws: org.hipparchus.exception.MathIllegalStateException",
                owner + "#owned return: " + DERIVATIVE_STRUCTURE);
    }

    @Test
    @DisplayName("The check ends on a member type of a supertype that is not public which extends that supertype")
    void theCheckEndsOnAMemberTypeThatExtendsItsHiddenOwner() {
        final List<String> offenders = new ArrayList<>();
        checkType(CyclicApi.class, offenders, new HashSet<>());
        assertThat(offenders).isEmpty();
    }

    /// Checks `type` and what a caller reaches through it, but for the types in `checked`, to which it adds `type`:
    /// a member type of a hidden supertype may extend that supertype, and is then reached again.
    private static void checkType(final Class<?> type, final List<String> offenders, final Set<Class<?>> checked) {
        if (!checked.add(type)) {
            return;
        }
        final String owner = type.getName();
        checkTypes(owner + " type parameters", type.getTypeParameters(), offenders);
        if (type.getGenericSuperclass() != null) {
            check(owner + " superclass", type.getGenericSuperclass(), offenders);
        }
        checkTypes(owner + " interfaces", type.getGenericInterfaces(), offenders);
        for (final Constructor<?> constructor : type.getDeclaredConstructors()) {
            if (isApi(constructor.getModifiers()) && !constructor.isSynthetic()) {
                checkExecutable(owner + "#<init>", constructor, offenders);
            }
        }
        checkMembers(owner, type, offenders);
        for (final Class<?> hidden : hiddenSupertypes(type)) {
            final String from = owner + " (from " + hidden.getName() + ")";
            // A type argument the hidden type binds reaches the caller through an inherited member's type variable.
            if (hidden.getGenericSuperclass() != null) {
                check(from + " superclass", hidden.getGenericSuperclass(), offenders);
            }
            checkTypes(from + " interfaces", hidden.getGenericInterfaces(), offenders);
            checkMembers(from, hidden, offenders);
            checkMemberTypes(hidden, offenders, checked);
        }
    }

    /// Checks the public and protected member types that `type` declares, and theirs: a caller names one of a
    /// supertype that is not part of the API through the public subtype that inherits it (`Subtype.Nested`).
    private static void checkMemberTypes(final Class<?> type, final List<String> offenders,
            final Set<Class<?>> checked) {
        for (final Class<?> member : type.getDeclaredClasses()) {
            if (isApi(member.getModifiers()) && !member.isSynthetic()) {
                checkType(member, offenders, checked);
                checkMemberTypes(member, offenders, checked);
            }
        }
    }

    /// Checks the public and protected fields and methods that `type` declares, but for the synthetic and bridge
    /// ones the compiler makes.
    private static void checkMembers(final String owner, final Class<?> type, final List<String> offenders) {
        for (final Field field : type.getDeclaredFields()) {
            if (isApi(field.getModifiers()) && !field.isSynthetic()) {
                check(owner + "#" + field.getName(), field.getGenericType(), offenders);
            }
        }
        for (final Method method : type.getDeclaredMethods()) {
            if (isApi(method.getModifiers()) && !method.isSynthetic() && !method.isBridge()) {
                checkExecutable(owner + "#" + method.getName(), method, offenders);
                check(owner + "#" + method.getName() + " return", method.getGenericReturnType(), offenders);
            }
        }
    }

    /// The supertypes of `type`, classes and interfaces, that are of this module and not part of the API: a caller
    /// reaches their public and protected members through `type`, though `type` does not declare them (javac's
    /// visibility bridges are synthetic, and fields and interface methods get none).
    private static Set<Class<?>> hiddenSupertypes(final Class<?> type) {
        final Set<Class<?>> hidden = new LinkedHashSet<>();
        final Deque<Class<?>> pending = new ArrayDeque<>();
        final Set<Class<?>> seen = new HashSet<>();
        pending.add(type);
        while (!pending.isEmpty()) {
            final Class<?> next = pending.remove();
            final List<Class<?>> supertypes = new ArrayList<>(List.of(next.getInterfaces()));
            if (next.getSuperclass() != null) {
                supertypes.add(next.getSuperclass());
            }
            for (final Class<?> supertype : supertypes) {
                if (seen.add(supertype) && supertype.getName().startsWith(MODULE_PREFIX)) {
                    if (!isApi(supertype)) {
                        hidden.add(supertype);
                    }
                    pending.add(supertype);
                }
            }
        }
        return hidden;
    }

    private static void checkExecutable(final String where, final Executable executable,
            final List<String> offenders) {
        checkTypes(where + " type parameters", executable.getTypeParameters(), offenders);
        checkTypes(where + " parameters", executable.getGenericParameterTypes(), offenders);
        checkTypes(where + " throws", executable.getGenericExceptionTypes(), offenders);
    }

    private static void checkTypes(final String where, final Type[] types, final List<String> offenders) {
        for (final Type type : types) {
            check(where, type, offenders);
        }
    }

    private static void check(final String where, final Type type, final List<String> offenders) {
        final Set<String> found = new TreeSet<>();
        collectOutside(type, found, new HashSet<>());
        for (final String name : found) {
            offenders.add(where + ": " + name);
        }
    }

    /// Adds to `found` each type that `type` names, its arguments, bounds and owners included, that is outside the
    /// exported API. `seen` holds the type variables walked, since a bound may name its own variable.
    private static void collectOutside(final Type type, final Set<String> found, final Set<TypeVariable<?>> seen) {
        switch (type) {
            case Class<?> raw -> {
                Class<?> named = raw;
                while (named.isArray()) {
                    named = named.getComponentType();
                }
                if (isOutside(named)) {
                    found.add(named.getName());
                }
            }
            case ParameterizedType parameterized -> {
                collectOutside(parameterized.getRawType(), found, seen);
                if (parameterized.getOwnerType() != null) {
                    collectOutside(parameterized.getOwnerType(), found, seen);
                }
                for (final Type argument : parameterized.getActualTypeArguments()) {
                    collectOutside(argument, found, seen);
                }
            }
            case WildcardType wildcard -> {
                for (final Type bound : wildcard.getUpperBounds()) {
                    collectOutside(bound, found, seen);
                }
                for (final Type bound : wildcard.getLowerBounds()) {
                    collectOutside(bound, found, seen);
                }
            }
            case GenericArrayType array -> collectOutside(array.getGenericComponentType(), found, seen);
            case TypeVariable<?> variable -> {
                if (seen.add(variable)) {
                    for (final Type bound : variable.getBounds()) {
                        collectOutside(bound, found, seen);
                    }
                }
            }
            default -> throw new IllegalStateException("unknown kind of type: " + type);
        }
    }

    private static boolean isOutside(final Class<?> type) {
        if (type.isPrimitive()) {
            return false;
        }
        final String name = type.getName();
        return name.startsWith(HIPPARCHUS) || NOT_EXPORTED.contains(type.getPackageName());
    }

    /// Whether a type is part of the API: public, or a public or protected member of a type that is, and neither
    /// local, anonymous nor synthetic.
    private static boolean isApi(final Class<?> type) {
        if (type.isAnonymousClass() || type.isLocalClass() || type.isSynthetic()) {
            return false;
        }
        final Class<?> enclosing = type.getDeclaringClass();
        if (enclosing == null) {
            return Modifier.isPublic(type.getModifiers());
        }
        return isApi(type.getModifiers()) && isApi(enclosing);
    }

    private static boolean isApi(final int modifiers) {
        return Modifier.isPublic(modifiers) || Modifier.isProtected(modifiers);
    }

    static String packageOf(final String className) {
        return className.substring(0, className.lastIndexOf('.'));
    }

    /// The directory on the test class path that holds a class's file.
    static Path classRoot(final Class<?> beside) throws URISyntaxException {
        final Path root = Path.of(beside.getProtectionDomain().getCodeSource().getLocation().toURI());
        assertThat(root).as("the classes are a directory on the test class path").isDirectory();
        return root;
    }

    /// The binary names of the classes in the directory that holds another class's file: the main classes, for
    /// [PricingEngine].
    static List<String> classNames(final Class<?> beside) throws IOException, URISyntaxException {
        final Path root = classRoot(beside);
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(file -> file.toString().endsWith(".class"))
                    .map(file -> root.relativize(file).toString())
                    .map(name -> name.substring(0, name.length() - ".class".length())
                            .replace(root.getFileSystem().getSeparator(), "."))
                    .filter(name -> !name.equals("module-info"))
                    .sorted()
                    .toList();
        }
    }

    /// A generic supertype whose public method returns its type variable.
    ///
    /// @param <T> the type the method returns
    public abstract static class GenericBase<T> {

        /// Returns a value of the type that a subtype binds.
        ///
        /// @return the value
        public abstract T value();
    }

    /// A supertype that is not public, whose public method a caller reaches through [Offending], and which binds
    /// [GenericBase]'s type variable to a Hipparchus type, so that `Offending.value()` returns one.
    @SuppressWarnings("unused")
    abstract static class HiddenBase extends GenericBase<org.hipparchus.analysis.differentiation.DerivativeStructure> {

        /// A Hipparchus type in an inherited method's return type.
        public abstract org.hipparchus.analysis.differentiation.DerivativeStructure inherited();

        /// A member type a caller names as `Offending.Nested`, though its declaring class is not public.
        public interface Nested {

            /// A Hipparchus type in an inherited member type's method.
            ///
            /// @return the value
            org.hipparchus.analysis.differentiation.DerivativeStructure nested();
        }
    }

    /// An interface that is not public, whose default method a caller reaches through [Offending].
    interface HiddenInterface {

        /// A type of `calc` in an inherited default method's parameter.
        ///
        /// @param compiled the compiled cash flows
        default void fromInterface(final com.soliscode.quant.calc.CompiledCashflows compiled) {
        }
    }

    /// A type whose signatures name seven types outside the exported API, three it declares and four it inherits, for
    /// the check's own test.
    @SuppressWarnings("unused")
    public abstract static class Offending extends HiddenBase implements HiddenInterface {

        /// A type of `calc` in a protected field.
        protected com.soliscode.quant.calc.CompiledCashflows compiled;

        /// A Hipparchus type in a parameter.
        public abstract void hipparchus(org.hipparchus.analysis.differentiation.DerivativeStructure value);

        /// A type of `math.algebra` in a type argument.
        public abstract List<? extends com.soliscode.quant.math.algebra.Algebra<Double>> algebra();
    }

    /// A supertype that is not public, one of whose member types extends it, so that the walk reaches it again.
    abstract static class Cyclic {

        /// A member type a caller names as `CyclicApi.Impl`, which extends its own owner.
        public static final class Impl extends Cyclic {
        }
    }

    /// A public type whose supertype is [Cyclic].
    public static class CyclicApi extends Cyclic {
    }

    /// A generic type with an inner class, for an owner type that names a type outside the exported API.
    ///
    /// @param <T> the type argument of the owner
    public static class Outer<T> {

        /// An inner class, whose parameterized type has [Outer] as its owner.
        public class Inner {
        }
    }

    /// A type whose signatures name types outside the exported API in each kind of type the walk follows, for the
    /// check's own test: nine offenders.
    ///
    /// @param <A> a type parameter bounded by a type of `math.algebra`
    @SuppressWarnings("unused")
    public abstract static class Walked<A extends com.soliscode.quant.math.algebra.Algebra<Double>> {

        /// A type of `calc` in a constructor's parameter.
        ///
        /// @param compiled the compiled cash flows
        public Walked(final com.soliscode.quant.calc.CompiledCashflows compiled) {
        }

        /// A Hipparchus type in a method type parameter's bound, reached through the parameter and the return.
        public abstract <N extends org.hipparchus.analysis.differentiation.DerivativeStructure> N bounded(N value);

        /// A Hipparchus type as an array's component.
        public abstract org.hipparchus.analysis.differentiation.DerivativeStructure[] array();

        /// A Hipparchus type in a generic array's component.
        public abstract List<org.hipparchus.analysis.differentiation.DerivativeStructure>[] genericArray();

        /// A Hipparchus type in a thrown type.
        public abstract void throwing() throws org.hipparchus.exception.MathIllegalStateException;

        /// A Hipparchus type in an owner type's argument.
        public abstract Outer<org.hipparchus.analysis.differentiation.DerivativeStructure>.Inner owned();
    }
}
