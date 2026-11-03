# Features

There are no feature folders yet. The code imported on 2026-11-03 is described by the system documents ([constitution](../system/constitution.md), [architecture](../system/architecture.md)), not by features.

A task that adds or changes behaviour worth its own design starts a feature folder, `NNN-<kebab-name>/`, numbered from `001`, with two files:

- **`requirements.md`**: what the feature must do and why. Each rule is numbered `R-01`, `R-02`, and so on, and is one a test could check. It names its sources: the published convention, the paper, or the user's decision. A rule that changes later keeps its number, and the text says what changed and when.
- **`design.md`**: how the code meets the requirements. The types and where they live (module and package), the public API, the algorithm, with its precision, tolerances and convergence, the edge cases and what the caller sees for each, and the tests, with where their expected figures come from. Each part is marked Built, Partly built or Designed.

The feature's design is reviewed before its code (the `codex-review` skill, "Design"). Its task's issue links the folder, and the folder never holds a to-do list.

Before the first feature, ask the user how its GitLab label is to be named (the `gitlab-task` skill, "Labels").
