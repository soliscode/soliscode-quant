# Java conventions

The conventions the code follows, and the rules the gates will enforce. Each section says whether the rule is **Built** (a gate enforces it today), **Designed** (a gate will, with the issue that adds it), or a **habit** of the code with no gate.

Since #40 the gates are soliscode-parent's, and its Checkstyle rules are soliscode-build-tools' `soliscode/checkstyle.xml`, shared by every SolisCode library: they are #4's rules, moved from this project's `config/checkstyle/checkstyle.xml` with one rule added ("Class layout"). A rule marked Built (#4) or (#5) below is enforced by the parent's gate today.

Related: [build-and-test.md](build-and-test.md) for how the gates run, [dependency-management.md](dependency-management.md) for versions.

## Language level

- Java 25 (Built, #3; the parent's `maven.compiler.release` since #40), with no `--enable-preview`: no preview feature is used. A task that uses one turns it on in the root POM and says which, and the parent's gate guard may need a change in soliscode-parent first.
- Records, sealed types, pattern matching and text blocks may be used freely.
- 4-space indentation, no tabs. Built (#4): lines at most 120 characters, files at most 2000 lines, no trailing whitespace, a newline at the end of each file.

## Packages

Built. Every package is under `com.soliscode.quant` (the table in [architecture.md](../system/architecture.md) section 3). Package names are lowercase. Most packages have a `package-info.java` that says what it holds (31 in `quant-analytics`'s main sources today); a new package gets one. The packages of soliscode-common and soliscode-test, which this project uses, are `com.soliscode.common.*` and `com.soliscode.test.*`.

## Public API

- The user's decision (#23): **before the first release, 0.1.1, public API may be broken freely**, without asking first, by a task whose acceptance criteria or approved feature design call for the break. A task does not break API outside what it is for. A change of accessor style across public API is the exception: it stays the user's decision ("Naming"). So is removing or narrowing a capability: anything a caller could do or choose before (an option convention or exercise strategy, a schedule, day-count or compounding choice, a builder setting, a calculation path) that a change takes away, ignores or overrides. A design, a requirement or a reviewer's finding is not that decision, and a bug fix keeps the choice; consolidating types is fine when every choice survives under the new names (the user's decision, 2026-11-09, #44; `CLAUDE.md`, "Tasks"). Each break (a type, method or signature removed, renamed or changed, a result that changes) is recorded under `## Unreleased` in [RELEASES.md](../../../RELEASES.md) in the task that makes it. Once 0.1.1 is released, a change that breaks callers is the user's decision again (`CLAUDE.md`, "Tasks").
- **Calculations are parameterized, not specialized.** Once a bond's cash flows, its option schedule (its embedded options and option convention) and its market convention are built, a calculation does not know what kind of bond it is calculating for, and never detects the class of a market convention: no test in calculation code of the kind of bond or convention (a bill, a zero, a municipal; an `instanceof`, type switch or class test on a bond, a market or its convention). Narrowing a cash flow to read what it carries (an interest payment's accrual dates, say) is not such a test. Each part of the convention is a parameter of the one calculation. Choices made when a bond or market is built, from its own properties, are allowed where the feature's design says so. Never weaken the design, or a test, to make a test pass.
- Designed (the user's decision, #23): each module gets a `module-info.java` that exports only its API, added as each area is redesigned ([architecture.md](../system/architecture.md) section 2). `quant-analytics`'s exports are specified by F-001 to F-005 (#34–#38). A package that is not exported is not public API, whatever the visibility of its types. Built (#75): F-001's exported list, every package of `quant-analytics` but `calc`, `math` and `math.algebra`, enforced by `ExportedApiTest` until `module-info.java` (D-7).

## Naming

| Element | Convention |
|---------|------------|
| Types | PascalCase, no `I` prefix, no `Impl` suffix |
| Methods, parameters, locals, fields | camelCase |
| Constants | `UPPER_SNAKE_CASE` |
| Accessors | The code uses JavaBean getters: main code has more than 300 public `getX()` methods. New code follows the class and package it is in. A change of accessor style across public API (to record-style `x()`, say) stays the user's decision, before 0.1.1 too; a feature design that proposes one asks the user. Don't rename public API outside a task that asks for it ("Public API") |
| Units in names | Suffix the unit where it is not obvious: `toleranceBps`, `days`, `yearFraction` |
| Exceptions | `<Subject>Exception`, unchecked. `quant-analytics` has seven: `MissingFactorException` and `market.quote.QuoteTypeNotSupported` (whose name breaks this rule), neither with a `serialVersionUID`, and `model.termstructure.CurveBootstrapException` (in `calc` until #78), `model.lattice.LatticeCalibrationException`, `time.calendar.YearNotCoveredException` (#62), `math.solver.SolverException` (#69) and `pricing.MeasureException` (#71), each with one; give new ones one. The builders' `IncompleteBuilderException` is `common-core`'s |

Built (#4): Checkstyle `TypeName`, `MethodName`, `ParameterName`, `LocalVariableName`, `MemberName`, `ConstantName`.

### Parameters that would hide a field

Built (#4): Checkstyle `HiddenField`, constructors and setters included. A constructor parameter that would have a field's name ends in `Arg`, and the check message uses the plain name:

```java
public FixedRateBond(final LocalDate maturityArg, final double couponArg) {
    this.maturity = Objects.requireNonNull(maturityArg, "maturity");
    this.coupon = coupon(couponArg);
}
```

An ordinary method parameter that would hide a field takes a different word instead. Record components are exempt.

## `final`

- Built (#4): parameters of methods, constructors, `catch` clauses and for-each loops are `final` (Checkstyle `FinalParameters`). Abstract and interface method parameters, lambda parameters and try-with-resources variables are not.
- Habit: locals are `final` where they are not reassigned.
- Fields are `private final` unless they must change.
- Built (#4): a class with only private constructors is `final` (`FinalClass`). A utility class is `final` with `private Foo() { }` (`HideUtilityClassConstructor`). Other classes are `final` unless they are designed for extension, and then their Javadoc says how.
- Visibility is as narrow as it can be: a type used by one package is package-private.

## Value types

- Values (instruments, quotes, curves, schedules, results) are final classes with final fields, most of them made by builders. No value type is a record: main code has no public record, and six private helper records. A record suits a new small value.
- The rule, not yet checked across the existing code: collections and arrays given to a constructor are copied, and getters return unmodifiable views or copies. Since #33 the curves, interpolators, rate and factor paths, term structures and `CustomScenario` follow it, and each builder's `build()` copies what the builder holds, so a later change to the builder does not reach the value.
- Built (#5): no arrays in records (ErrorProne `ArrayRecordComponent`).
- Builders build the larger values, on `common-core`'s `com.soliscode.common.core.builder` (`Builder`, `NestedBuilder`, `NestedAdder`). A builder refuses an incomplete value with `IncompleteBuilderException`.

## Numbers

- Habit: rates, prices and year fractions are `double`. A `double` is compared in tests with a tolerance that the test states, `assertEquals(expected, actual, 1e-10)` or AssertJ's `isCloseTo(expected, within(1e-10))`. Never compare with `==`.
- An expected figure in a test comes from an independent source (a published worked example, a hand calculation shown in the test, or another library's result) and the test names it.
- Solvers (`math`'s, configured by `math.solver.SolverConfig`) take a tolerance on the variable and on the residual and a maximum number of evaluations, and say what they do when either is reached: they throw `math.solver.SolverException` (F-001 R-27, R-28; #69).
- Dates are `java.time.LocalDate`. Day counts, calendars and adjustments are in `time.*`, each citing its source.

## Nullness

- Until #5 the code used JetBrains annotations: `@NotNull` (922 uses), `@Nullable` (26) and `@Contract` (171), which nothing checked.
- Built (#5): JSpecify (`org.jspecify:jspecify` 1.0.1, compile scope in every module, so that users' tools see the annotations). Its version is `jspecify.version` in the parent's `dependencyManagement` (the root POM's until #40), which also lifts the 1.0.0 that JUnit 6.1.3 brings, so dependency convergence holds. Every main package is `@NullMarked` in its `package-info.java`, so everything is non-null unless it is `@Nullable` (`org.jspecify.annotations.Nullable`). Test packages are not marked: NullAway does not check them. `@NotNull` goes: non-null is the default. NullAway checks main sources in every module with an `.errorprone` file, at ERROR, with `AnnotatedPackages=com.soliscode,org.soliscode` (the parent's; `com.soliscode.quant` until #40), so it also reads soliscode-common's `@NullMarked` packages as annotated; test sources and generated code are not checked (build-and-test.md, "ErrorProne in a module"). The JetBrains annotations go from main and test sources, `@Contract` with them (NullAway reads only a contract's `null` clauses, and none of the code's 171 has one), and so do the dependency, its managed entry and `jetbrains-annotations.version`.
- Built (#5): where NullAway shows that a public method can be given or can return null:
  - a null that gives a defined result today stays accepted, and the parameter or return becomes `@Nullable`;
  - a null that today throws later (a `NullPointerException` deep inside) or gives a wrong answer is refused at the start with `Objects.requireNonNull(xArg, "x")`, and the new refusal gets a test;
  - any other refusal, and any non-null return (`Optional`, an exception) in place of a null one, breaks callers and went to the user first (#5's rule; before 0.1.1 such a break is now allowed where the task calls for it, and recorded, "Public API").
- `@Nullable` goes on fields, parameters, return types, record components and type arguments. On a field or method it leads the declaration; on a parameter it follows `final`. JSpecify's `@Nullable` is a type annotation, so it sits next to the type it qualifies: a nested type takes it after the outer name (`Map.@Nullable Entry<K, V>`), and a nullable array is `String @Nullable []`, while `@Nullable String[]` is an array of nullable elements. NullAway's standard mode does not check `@Nullable` on a type argument.
- Arguments that must not be null are checked with `Objects.requireNonNull(xArg, "x")`. `Preconditions` checks values, and names the argument too since common-core 1.0.0 (#89): each check takes the value, then the name without its `Arg` ending (`Preconditions.notNegative(maxEvalsArg, "maxEvals")`), one call for each argument.
- A "not found" result is `@Nullable` or `Optional`; follow the API around it.
- Built (#5): no `@SuppressWarnings("NullAway")` in main code.
- Built (#5): an ErrorProne suppression only on code that is correct on purpose (the user's decision on #5), on the one method, naming the one check, with a one-line reason: `@SuppressWarnings("ReferenceEquality") // comparing by identity is what this method is for`. `quant-analytics`'s main code has five: `@SuppressWarnings("ReferenceEquality")` on `pricing.IdentityKey.equals`, whose equality is by identity (#70); `@SuppressWarnings("NamedLikeContextualKeyword")` on `pricing.Measures.yield(basis)`, which F-001 R-10 names and callers write qualified (#71); and `@SuppressWarnings("EqualsGetClass")` on the `equals` of `MartinLutherKingsBirthday`, `MemorialDay` and `WashingtonsBirthday`, whose equality is by class so that a subclass with another rule is not the statute's holiday (#44); those #5 added were in the modules that moved to soliscode-common and soliscode-test (#40). A suppression to quiet a finding that points at a fault is not allowed: fix the fault.

## Javadoc and comments

- Built (#4): every public and protected type, method, constructor and field has a doc comment, and so does each field of a `Serializable` class's serialized form. Both styles are in the code: Markdown `///` comments (JEP 467) and classic `/** ... */`. The user settled the style in #4: **a new file uses `///`**; a comment added to an existing file follows that file's style.
- Built (#4): `maven-javadoc-plugin` at `verify` with `doclint` all and `failOnWarnings`, on main sources, reading both styles, so a broken link, a missing `@param` or bad HTML fails the build. The custom block tags are `@apiNote`, `@implSpec`, `@implNote` and `@complexity` (methods only); any other fails.
- Checkstyle cannot read `///` comments, so it counts an import that only a `///` comment uses as unused. Write such a reference fully qualified (`@throws org.opentest4j.AssertionFailedError`) instead of importing it.
- A convention's source is cited in the doc comment of the type that implements it.
- Inline comments say why, not what.
- Built (#4): `TODO` is allowed; `FIXME:`, `HACK:` and `XXX:` fail Checkstyle (`TodoComment`). Empty blocks need a comment. An empty `catch` is allowed only if its variable is named `expected`, `ignore` or `ignored`.
- Built (#76): every Java file, main and test, begins with the block comment that the parent's Checkstyle rule `[CopyrightHeader]` (soliscode-parent 0.1.13) asks for, and a new file does too: `/*`, ` * Copyright 2025 Evan Bergstrom`, ` * SPDX-License-Identifier: Apache-2.0`, ` */`, then a blank line and the `package` line. The licence is `LICENSE.txt` at the root (`quant-core/LICENSE.txt` until #40). Until #76, 234 files carried the longer Apache 2.0 notice instead, which the rule does not accept; #76 replaced it.

## Imports

Built (#4): Checkstyle `ImportOrder`, with these groups, each separated by a blank line and sorted within the group:

1. `java`
2. `javax`
3. `jakarta`
4. `net`
5. `org`
6. `com`
7. anything else (none is used since #30 removed StreamEx, `one.util.streamex`)
8. static imports, last

No wildcard imports (`AvoidStarImport`; #4 expanded the 201 files that had them), and no unused or redundant imports (`UnusedImports`, `RedundantImport`). Static imports are for tests (JUnit and AssertJ assertions) and for `Math` functions.

## Class layout

Built (#4): Checkstyle `DeclarationOrder` (static fields, instance fields, constructors, methods, each by descending visibility), constructors kept together, one top-level type per file. Braces on every `if`, `else`, `for`, `while` and `do` (`NeedBraces`); `} else {` on one line (`RightCurly`); `@Override` on every method whose comment is `{@inheritDoc}` (`MissingOverride`, which checks only those; elsewhere `@Override` is a habit); uppercase `L` on long literals (`UpperEll`); at most four exceptions in a `throws` clause. No `System.out` or `System.err` in main or test code.

Built (#4), the other Checkstyle rules; soliscode-build-tools' `soliscode/checkstyle.xml` is the full list:
- Naming: `PackageName` (lowercase), `StaticVariableName` (camelCase), `ClassTypeParameterName`. Built (soliscode/soliscode-parent#2; here #40): `MethodName` applies to test sources too, and a method with a JUnit test annotation (`@Test`, `@ParameterizedTest`, `@RepeatedTest`, `@TestFactory`, `@TestTemplate`) is plain camelCase, with no underscores, the readable sentence in `@DisplayName` (`TestMethodName`). Until #40 `MethodName` was off under `src/test`; `quant-analytics`'s tests already met both rules.
- Fields are private, protected or package-private, never public unless constant (`VisibilityModifier`). An exception class has no mutable field (`MutableException`). An interface declares methods, not only constants (`InterfaceIsType`). A sealed class lists its `permits` (`SealedShouldHavePermitsList`).
- No assignment inside an expression, `super(this.x = y)` included (`InnerAssignment`); no `switch` fall-through (`FallThrough`) and `default` last (`DefaultComesLast`); no empty statement (`EmptyStatement`) or free-standing block (`AvoidNestedBlocks`); no double-brace initialisation; `equals` and `hashCode` together (`EqualsHashCode`), and no covariant `equals` (`CovariantEquals`).
- Annotations: each on its own line, except one without arguments (`AnnotationLocation`); `@Test`, not `@Test()`, and no trailing comma in an annotation array (`AnnotationUseStyle`); `@Deprecated` with a `@deprecated` tag (`MissingDeprecated`). Modifiers in the JLS order (`ModifierOrder`).
- Comments indented with the code (`CommentsIndentation`); `String[] args`, not `String args[]` (`ArrayTypeStyle`); Unicode escapes only for control and non-printable characters, or with a trailing comment (`AvoidEscapedUnicodeCharacters`); a `main` method only in a class named `*Main` or `*Application` (`UncommentedMain`).

## Tests

- JUnit 6 (Jupiter), with AssertJ where it reads better. Built (#3): Surefire runs only `**/*Test.java`, and JUnit runs no abstract class. A test class ends in `Test`; an abstract base class of tests that ends in `Test` begins with `Abstract`; a helper that is not a test does not end in `Test` (`*Contract`, `*Support`, `*TestData`, `*Utils`).
- A collection is tested with the contracts in soliscode-test (`com.soliscode:soliscode-test`, test scope; `quant-test` until #40): implement the contract interfaces for it rather than writing the same tests again.
- No `Thread.sleep` in tests (Built, #4: Checkstyle).
- A new bond type supports its market's yield convention (F-006; constitution section 6) through its market's `MarketConvention` parameters, which it takes when it is built, not through code of its own in the calculation ("Public API": calculations are parameterized). A market whose convention needs a parameter the value lacks adds the parameter, with its source cited in its Javadoc. The tests reproduce the source's worked examples to the precision the source prints, or, where the source publishes none, work its formula step by step outside the code, each citing the source; Excel's functions are not a source. No test holds market data copied from EMMA or TRACE (the user's decision, #29).
- Parameterised tests (`@ParameterizedTest` with `@CsvSource` or `@MethodSource`) for tables of conventions and calculations, each row citing its source where the table does not.

## Errors and validation

- Unchecked exceptions. A refused argument throws `IllegalArgumentException` (or `NullPointerException` for a null) with a message that names the argument and the value.
- An exception caught and rethrown keeps its cause.
