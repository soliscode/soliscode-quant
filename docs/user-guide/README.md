# SolisCode Quant user guide

This guide is for **fixed-income analysts and developers who use SolisCode Quant as a Java library** who want to price bonds, including bonds with embedded options, from a price, yield or spread quote, to value interest-rate swaps, and to read their yields, spreads and risk measures. It assumes you know Java and Maven, and the basics of bond pricing: a bond's price, its yield, accrued interest and its market's conventions.

> **SolisCode Quant is an alpha**, not ready for a 1.0 release: any release may change the public API ([Version support](upgrading.md#version-support)).
>
> This guide describes `main`. The newest release is 0.1.2; [Upgrading](upgrading.md) says what changed.

## How this guide is organised

The guide follows the [Diátaxis](https://diataxis.fr/) framework. Each part answers a different kind of question:

| Part | Use it when you want to… | Style |
|---|---|---|
| [Getting started](getting-started/installation.md) | **learn** by doing | Guided lessons, start to finish |
| [How-to guides](how-to/README.md) | **do** a specific task | Recipes for one goal each |
| [Reference](reference/api.md) | **look up** exact details | Complete, short, structured |

More how-to guides, and concepts, are to come.

## Contents

### Getting started
1. [Installation](getting-started/installation.md)
2. [First steps](getting-started/first-steps.md)

### How-to guides
- [How to add an instrument](how-to/adding-an-instrument.md)

### Reference
- [Configuration](reference/configuration.md)
- [API reference](reference/api.md) (the Javadoc)
- [Error messages](reference/errors.md)

### Other
- [Troubleshooting and FAQ](troubleshooting.md)
- [Upgrading](upgrading.md)
- [Glossary](glossary.md)

## See also

- [The design documents](../design/system/constitution.md): what the library is for, and why it is built as it is
- [RELEASES.md](../../RELEASES.md): what changed in each release
