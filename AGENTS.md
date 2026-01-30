# AGENTS.md

## Project Overview

MagicDraw Specializer is a Java plugin for MagicDraw/Cameo 2024x that implements a custom wizard to bulk create "specializations" of existing (classifier) elements, with options for target package, recursion, structure, stereotypes, and relationship (default: generalization).

## Build Commands

- build JAR (for testing): `mvn clean package`
- build bundle (for distribution): `./build_dist.sh`

## Development Setup

- **Java Version:** 11
- **MagicDraw Installation Path:** `/Applications/MagicDraw 2024xR3` (configured in pom.xml `md.path` property)

## Architecture

TBD

## Distribution

The plugin uses MagicDraw's Resource Manager format:

- Plugin ID: `com.jonbackhaus.specializer`
- Output: `dist/specializer-plugin-2024x-v{VERSION}.zip`

## Landing the Plane (Session Completion)

**When ending a work session**, you MUST complete ALL steps below. Work is NOT complete until `git push` succeeds.

**MANDATORY WORKFLOW:**

1. **File issues for remaining work** - Create issues for anything that needs follow-up
2. **Run quality gates** (if code changed) - Tests, linters, builds
3. **Update issue status** - Close finished work, update in-progress items
4. **Beads Sync** - This is MANDATORY: `bd sync`
5. **Hand off** - Provide context for next session
