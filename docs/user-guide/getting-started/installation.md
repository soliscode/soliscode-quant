# Installation

## Requirements

| Requirement | Version | Notes |
|---|---|---|
| Java | 25 | A JDK on the `PATH` |
| Maven | 3.9 or later | |
| Operating system | macOS or Linux | |
| Git | any recent version | To check out the release you install |

## Install

Before 1.0.0, no SolisCode release is deployed to a remote repository. You build each one from its tag and install it into your local Maven repository, `~/.m2/repository`. Do it in this order, since each build needs the ones before it:

1. the SolisCode parent 0.1.8;
2. soliscode-test 0.1.3, then soliscode-common 0.1.3, whose tests use soliscode-test;
3. the SolisCode parent 0.1.14;
4. SolisCode Quant 0.1.2.

Each step checks out a release's tag. If a tag is not on GitLab, check out the release's commit instead: each release's entry in its project's `RELEASES.md` names it (`a750e6c` for SolisCode Quant 0.1.2), as the parent's guide does for its own releases.

soliscode-parent and soliscode-test are public. soliscode-common and soliscode-quant are private: you need to be a member of each, and to clone it over SSH with your GitLab key, as below.

### 1. The SolisCode parent

SolisCode Quant 0.1.2 builds on the SolisCode parent 0.1.14. The libraries of step 2 build on the parent 0.1.8, so you need both releases of the parent: install 0.1.8 now, and 0.1.14 after step 2. Install each as the parent's guide says, in [Installing a release on another machine](https://gitlab.com/soliscode/soliscode-parent/-/blob/v0.1.14/docs/guide/08-maintainers.md#installing-a-release-on-another-machine), from its tag, `v0.1.8` and `v0.1.14`.

### 2. The SolisCode libraries it depends on

SolisCode Quant 0.1.2 uses these SolisCode libraries, its tests' included: the install runs the tests, so a library they use, such as soliscode-test, must be installed too. Install them in this order, each from its own repository, at the version shown:

| Order | Library | Version | Repository |
|---|---|---|---|
| 1 | `com.soliscode:soliscode-test` | 0.1.3 | `https://gitlab.com/soliscode/soliscode-test` (public) |
| 2 | `com.soliscode:common-core` and `com.soliscode:common-collection` | 0.1.3 | `git@gitlab.com:soliscode/soliscode-common.git` (private; one build installs both, with their parent POM, `com.soliscode:soliscode-common`) |

```sh
git clone https://gitlab.com/soliscode/soliscode-test.git soliscode-test
cd soliscode-test
git checkout v0.1.3
mvn -B -Drevision=0.1.3 install
cd ..

git clone git@gitlab.com:soliscode/soliscode-common.git soliscode-common
cd soliscode-common
git checkout v0.1.3
mvn -B -Drevision=0.1.3 install
cd ..
```

Then install the parent 0.1.14, as step 1 says.

[Prerequisites](../../design/reference/build-and-test.md#prerequisites) in `build-and-test.md` lists every artifact the build needs, with its version.

### 3. SolisCode Quant

```sh
git clone git@gitlab.com:soliscode/soliscode-quant.git soliscode-quant
cd soliscode-quant
git checkout v0.1.2
mvn -B -Drevision=0.1.2 install
```

The POM at a tag says `0.1-SNAPSHOT`. `-Drevision=0.1.2` gives the build the release's own version, so that it installs `0.1.2`. The build runs every test and gate first, and takes a few minutes.

The project is private: you need to be a member of it, and a GitLab key for SSH.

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

To build `main` rather than a release, see [Prerequisites](../../design/reference/build-and-test.md#prerequisites) and the commands after it in `build-and-test.md`. `main` builds on the same releases as 0.1.2.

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
