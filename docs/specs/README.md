# Feature specs

A spec describes one feature before it is built: the problem, who it is for, what the user sees, the data it changes, and how we will know it works. It is written for the person or agent who will build it, and for the reviewer who checks the PR against it.

## When to write one

- **Write a spec** for any feature a user can see, any new data (Room table or column, Firestore path or field), and anything that changes how sync behaves.
- **No spec needed** for bug fixes, refactors and tooling. Their PR description is enough.
- **Write an ADR as well** ([`docs/adr/`](../adr/README.md)) when the feature changes anything [AGENTS.md section 6](../../AGENTS.md#6-change-only-with-an-adr) lists, or makes another structural decision such as a new architectural pattern. The spec links to it.

## How

1. Copy [`_template.md`](_template.md) to `short-feature-name.md` and fill in every section.
2. Open a PR with the spec alone, status `Draft`. Agree on it, resolve or assign the open questions, set the status to `Agreed` and merge.
3. Build the feature in a later PR that links the spec and follows the feature part of the definition of done ([AGENTS.md section 5](../../AGENTS.md#5-definition-of-done)). Tick the acceptance criteria in that PR, and set the status to `Built in #NN`.
4. If the spec turns out wrong while building, change the spec in the same PR and say what changed.

## Specs

| Spec | Status |
| :--- | :--- |
| *(none yet; P5-03 turns the V2 ideas in `docs/archive/` into specs)* | |
