---
kind: upgrade-guide
description: "The `agent-instructions` row no longer accepts `deepersonalHome`; instruction loading always resolves the harness home from `$DEEPERSONAL_HOME` or `~/.deepersonal`."
---

# Instruction loading resolves one harness home

English | [中文](guide.zh.md)

## Change

`@deepersonal/agent-instructions` removed its `deepersonalHome` config field. The plugin resolves the harness home through `resolveDeepersonalHome()` from `@deepersonal/home-paths`, like every other harness consumer: the home is `$DEEPERSONAL_HOME` when it is set and non-blank, otherwise `~/.deepersonal`, with tilde expansion.

A `deepersonal.yml`, profile patch, or `--patch` overlay that still sets `deepersonalHome` on the `agent-instructions` row has no effect: the row keeps the stray key and the plugin ignores it, so instruction loading follows the process home. Other providers, such as `deepersonal-skill-filesystem` and `deepersonal-shell-env`, keep their own home fields; this removal covers the instruction loader only.

## Migration

1. Delete `deepersonalHome` from the `agent-instructions` row in `deepersonal.yml`, `$DEEPERSONAL_HOME/deepersonal.patch.yml`, `$DEEPERSONAL_HOME/profiles/<profile>/deepersonal.patch.yml`, and any `--patch` overlay.
2. Where the override pointed at a non-default home, export `DEEPERSONAL_HOME` for the process instead, so every harness consumer reads that home.
3. Confirm with `deepersonal --profile <profile> --dump-config` that the `agent-instructions` row lists only its remaining fields, and that a new session's first request shows `Instructions from: $DEEPERSONAL_HOME/AGENTS.md` (or `~/.deepersonal/AGENTS.md`) when that file exists.
