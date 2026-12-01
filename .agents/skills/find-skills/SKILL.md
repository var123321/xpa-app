---
name: find-skills
description: Helps users discover, evaluate, and install skills using the skills.sh ecosystem CLI (npx skills). Use whenever the user asks for new skills, asks "how do I do X" with tools/agents, or needs specialized domain expertise not currently available in the environment.
---

# Find Skills

A meta-skill for discovering, evaluating, and installing agent skills from the open ecosystem (skills.sh).

## When to Use

- The user asks how to accomplish a specific task and no local skill covers it.
- The user explicitly asks to find, search for, or install new skills.
- The user asks "is there a skill for X?"

## Workflow

1. **Understand Intent**: Identify the user's specific problem or requirement.
2. **Search the Ecosystem**:
   - Run `npx skills find "<query>"` to discover available skills for the topic.
   - Or check top community skills on [skills.sh](https://skills.sh/).
3. **Evaluate Quality**:
   - Prefer verified or popular packages with high install counts.
   - Inspect the skill's capabilities and safety before installing.
4. **Install Skill**:
   - Install using `npx skills add <owner/repo> --skill <skill-name>` or globally if preferred.
