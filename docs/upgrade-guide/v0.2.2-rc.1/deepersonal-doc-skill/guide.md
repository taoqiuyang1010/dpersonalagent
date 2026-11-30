---
kind: upgrade-guide
description: "Creator mode replaces its four skills with one `deepersonal-doc` skill, and the repository documentation skill becomes `deepersonal-doc-writing`."
---

# `deepersonal-doc` replaces the Creator mode skills

English | [中文](guide.zh.md)

## Change

Creator mode offered four skills from `@deepersonal/agent-preset`: `cordis-plugin-development`, `editing-cordis-compositions`, `cordis-composition-reference`, and `agent-experience`. It now offers one skill, `deepersonal-doc`. Its former content is in files that `deepersonal-doc` reads on demand, under `skills/deepersonal-doc/references/` and `skills/deepersonal-doc/templates/` of that package. The old skill names no longer appear in the skill catalog, and loading one by name fails.

In a DEEPERSONAL source checkout, the documentation-writing skill `.deepersonal-agents/skills/deepersonal-doc` is now `.deepersonal-agents/skills/deepersonal-doc-writing`, named `deepersonal-doc-writing`.

This affects Creator mode users whose prompts, saved instructions, or own skills name an old skill, and compositions or scripts that read files at the old paths.

## Migration

1. Replace each old skill name in prompts, instructions, and skills with `deepersonal-doc`; for the source checkout documentation skill, use `deepersonal-doc-writing`.
2. Replace file paths under `@deepersonal/agent-preset/skills/` as follows:

   | Old path | New path |
   |---|---|
   | `cordis-plugin-development/SKILL.md` | `deepersonal-doc/references/plugin-development.md` |
   | `cordis-plugin-development/references/<file>` | `deepersonal-doc/references/<file>` |
   | `cordis-plugin-development/templates/<name>/` | `deepersonal-doc/templates/<name>/` |
   | `editing-cordis-compositions/SKILL.md` | `deepersonal-doc/references/compositions.md` |
   | `cordis-composition-reference/SKILL.md` | `deepersonal-doc/references/composition-reference.md` |
   | `cordis-composition-reference/references/packages.md` | `deepersonal-doc/references/packages.md` |
   | `agent-experience/SKILL.md` | `deepersonal-doc/references/tool-design.md` |

3. A composition that sets `customSkillDirs` to the package's `skills` directory needs no change.
4. Rename or remove a skill named `deepersonal-doc` in a project's `.deepersonal/skills/` or `.deepersonal-agents/skills/`: project skills take precedence and would hide the packaged one. In a DEEPERSONAL source checkout, update the checkout to a revision that contains this change, which renames the repository skill.
5. Start a new Creator mode session with an installation or revision that contains this change, and confirm that the skill catalog lists `deepersonal-doc` and none of the four skills this package shipped before.
