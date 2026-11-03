# Dependency management

Where versions are set, what the project depends on, and how to change a version.

## Where versions are set

Built: the root `pom.xml` holds the outside libraries' and plugins' versions as properties (`<commons-lang3.version>` and the like), and the module POMs use them. But the module POMs also set versions of their own:
- they name their sibling modules with a literal `<version>0.1-SNAPSHOT</version>`;
- each sets `maven.compiler.source` and `maven.compiler.target` to 23.

Designed (#3):
- a `dependencyManagement` and a `pluginManagement` section in the root POM set every dependency and plugin version, and the module POMs name artifacts without versions;
- sibling modules are named with `${project.version}`;
- the version itself is `${revision}`, `0.1-SNAPSHOT` (see [RELEASES.md](../../../RELEASES.md)).

## What the project depends on

Built. As of 2026-11-03:

| Library | Version | Used by | Scope |
|---------|---------|---------|-------|
| Apache Commons Lang (`org.apache.commons:commons-lang3`) | 3.13.0 | `quant-core`, `quant-analytics` | compile |
| Apache Commons Math (`org.apache.commons:commons-math3`) | 3.6.1 | `quant-analytics` | compile |
| StreamEx (`one.util:streamex`) | 0.8.1 | `quant-analytics` | compile |
| JetBrains annotations (`org.jetbrains:annotations`) | 24.1.0 | every module | compile. To be replaced by JSpecify (#5) |
| JUnit Jupiter | 5.10.1 | `quant-test` (compile: it is a test library), the others (test) | |
| JUnit Platform test kit | 1.10.1 | `quant-test`, `quant-collection`, `quant-analytics` | |
| AssertJ | 3.24.2 | Declared by `quant-analytics` (test). `quant-test` (main), `quant-core` and `quant-collection` use it too, without declaring it: it reaches them through the JUnit Platform test kit | test, and compile in `quant-test` through the test kit |

Plugins, Built: compiler 3.13.0, Surefire 3.0.0, JaCoCo 0.8.12, Checkstyle plugin 3.3.0, Javadoc 3.4.1, site 3.12.1, OWASP dependency-check 9.2.0, and the toolchains plugin 1.1. #3 moves them to current releases.

Every dependency comes from Maven Central. Nothing depends on another local project or a path outside the repository (constitution section 5).

## Changing a version

1. Change the property, or (after #3) the `dependencyManagement` or `pluginManagement` entry, in the root POM only.
2. Read the library's release notes for changes in behaviour, and say what they are in the task.
3. Run the full verify (the `gates` skill).
4. If the change reaches users of the libraries (a new compile-scope dependency, or a changed version of one), record it under `## Unreleased` in `RELEASES.md`.

## Adding a dependency

A new compile-scope dependency is a decision for the user: it becomes a dependency of everyone who uses the libraries. Propose it with the reason, the licence and the alternatives. Test-scope dependencies need only the task's agreement.

## Security

Designed (#3): OWASP dependency-check as a profile, reading the NVD key from the `NVD_API_KEY` environment variable. A key is never written in a file in the repository.
