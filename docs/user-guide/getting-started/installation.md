# Installation

## Requirements

| Requirement | Version | Notes |
|---|---|---|
| Java | 25 | A JDK on the `PATH` |
| Maven | 3.9 or later | |
| Operating system | macOS or Linux | |
| Git | any recent version | To check out the release you install |

## Install

SolisCode Quant is an alpha, and no release of it is on Maven Central. You build it from its tag and install it into your local Maven repository, `~/.m2/repository`. The newest release, 0.1.2, is built on SolisCode releases that are not on Maven Central either, so you install those first, in this order, since each build needs the ones before it:

1. the SolisCode parent 0.1.8;
2. soliscode-test 0.1.3, then soliscode-common 0.1.3, whose tests use soliscode-test;
3. the SolisCode parent 0.1.14;
4. SolisCode Quant 0.1.2.

From the next release, only the last step is left: `main` builds on the SolisCode parent 1.1.0, soliscode-common 1.0.0 and soliscode-test 1.0.0, which Maven downloads from Maven Central.

Each step checks out a release's tag, from a public repository on GitHub.

### 1. The SolisCode parent

SolisCode Quant 0.1.2 builds on the SolisCode parent 0.1.14. The libraries of step 2 build on the parent 0.1.8, so you need both releases of the parent: install 0.1.8 now, and 0.1.14 after step 2. Each build tests the parent's own child projects first, and takes a few minutes.

```sh
git clone https://github.com/soliscode/soliscode-parent.git soliscode-parent
cd soliscode-parent
git checkout v0.1.8
mvn -B -Drevision=0.1.8 clean install
cd ..
```

### 2. The SolisCode libraries it depends on

SolisCode Quant 0.1.2 uses these SolisCode libraries, its tests' included: the install runs the tests, so a library they use, such as soliscode-test, must be installed too. Install them in this order, each from its own repository, at the version shown:

| Order | Library | Version | Repository |
|---|---|---|---|
| 1 | `com.soliscode:soliscode-test` | 0.1.3 | `https://github.com/soliscode/soliscode-test` |
| 2 | `com.soliscode:common-core` and `com.soliscode:common-collection` | 0.1.3 | `https://github.com/soliscode/soliscode-common` (one build installs both, with their parent POM, `com.soliscode:soliscode-common`) |

```sh
git clone https://github.com/soliscode/soliscode-test.git soliscode-test
cd soliscode-test
git checkout v0.1.3
mvn -B -Drevision=0.1.3 install
cd ..

git clone https://github.com/soliscode/soliscode-common.git soliscode-common
cd soliscode-common
git checkout v0.1.3
mvn -B -Drevision=0.1.3 install
cd ..
```

Then install the parent 0.1.14:

```sh
cd soliscode-parent
git checkout v0.1.14
mvn -B -Drevision=0.1.14 clean install
cd ..
```

### 3. SolisCode Quant

```sh
git clone https://github.com/soliscode/soliscode-quant.git soliscode-quant
cd soliscode-quant
git checkout v0.1.2
mvn -B -Drevision=0.1.2 install
```

The POM at a tag says `0.1-SNAPSHOT`. `-Drevision=0.1.2` gives the build the release's own version, so that it installs `0.1.2`. The build runs every test and gate first, and takes a few minutes.

### 4. Add it to your POM

```xml
<dependency>
  <groupId>com.soliscode</groupId>
  <artifactId>quant-analytics</artifactId>
  <version>0.1.2</version>
</dependency>
```

`quant-analytics` is the library's one module. It brings `common-core` and `common-collection` with it; you don't add them yourself.

### From source

To build `main` rather than a release, see [Prerequisites](../../design/reference/build-and-test.md#prerequisites) and the commands after it in `build-and-test.md`. Maven downloads everything `main` builds on from Maven Central, so none of the steps above are needed, and `mvn -B install` installs it as `0.2-SNAPSHOT`.

## Verify the installation

```sh
ls ~/.m2/repository/com/soliscode/quant-analytics/0.1.2/
```

It lists the installed jar and POM, beside Maven's own bookkeeping file:

```text
_remote.repositories
quant-analytics-0.1.2.jar
quant-analytics-0.1.2.pom
```

## Uninstall

```sh
rm -rf ~/.m2/repository/com/soliscode/quant-analytics/
```

That removes every version you installed. The clone you built it from stays where you made it; delete it too if you no longer need it.

## See also

- [First steps](first-steps.md)
- [Troubleshooting](../troubleshooting.md#installation)
