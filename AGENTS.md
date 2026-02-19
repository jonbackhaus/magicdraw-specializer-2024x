# AGENTS.md

## Project Overview

MagicDraw Specializer is a Java plugin for MagicDraw/Cameo 2024x that implements a custom wizard to bulk create "specializations" of existing (classifier) elements, with options for target package, source recursion (boolean), package structure (preserve vs. flatten), source stereotypes (picker), target stereotypes (picker), relationship (default: generalization), and relationship direction (default: target to source).

## Build Commands

- build JAR (for testing): `mvn clean package`
- build bundle (for distribution): `./build_dist.sh`

## Development Setup

- **Java Version:** 17 (OpenJDK 17 at `/opt/homebrew/opt/openjdk@17`)
- **MagicDraw Installation Path:** `/Applications/MagicDraw 2024xR3` (configured in pom.xml `md.path` property)

## Architecture

```
src/main/java/com/jonbackhaus/specializer/
├── SpecializerPlugin.java          # Plugin entry point, registers browser action
├── actions/
│   └── SpecializerAction.java      # Browser context action, opens wizard
├── ui/
│   ├── SpecializerWizard.java      # Main wizard dialog with navigation
│   └── WizardPanels.java           # Individual wizard step panels
└── model/
    ├── SpecializerConfig.java      # Configuration POJO (source, target, options)
    └── SpecializerService.java     # Model manipulation logic (creates elements)

src/main/resources/
└── plugin.xml.template              # MagicDraw plugin descriptor (templated; built by build_dist.sh)
```

**Key Classes:**

- `SpecializerPlugin`: Entry point extending `Plugin`, registers `BrowserContextAMConfigurator`
- `SpecializerAction`: MDAction triggered from browser context menu on Package selection
- `SpecializerWizard`: Multi-step wizard dialog (Source → Target → Stereotypes → Relationship → Preview)
- `WizardPanels`: Panel implementations for each wizard step
- `SpecializerConfig`: Configuration POJO holding all wizard settings
- `SpecializerService`: Performs model manipulation using MagicDraw API (SessionManager, ElementsFactory)

## Gotchas

- **System-scope dependencies:** All MagicDraw JARs use Maven `system` scope pointing to the local install at `md.path`. Builds fail if MagicDraw is not installed at `/Applications/MagicDraw 2024xR3`.
- **Dual version maintenance:** Plugin version is hardcoded in both `pom.xml` (`<version>`) and `build_dist.sh` (`VERSION=`). Update both when bumping.
- **No tests:** The project has no `src/test` directory. Validation is done by loading the plugin in MagicDraw.
- **JAVA_HOME:** `build_dist.sh` sets `JAVA_HOME=/opt/homebrew/opt/openjdk@17` internally, but `mvn clean package` alone requires it on `PATH` or set in your environment.

## Distribution

The plugin uses MagicDraw's Resource Manager format:

- Plugin ID: `com.jonbackhaus.specializer`
- Output: `dist/specializer-plugin-2024x-v{VERSION}.zip`

## Installation

After building with `./build_dist.sh`:
1. Open MagicDraw → Help → Resource Manager
2. Import → Import from File → select `dist/specializer-plugin-2024x-v{VERSION}.zip`

Or manually copy `target/magicdraw-specializer-{VERSION}.jar` and generated `plugin.xml` to `<MagicDraw>/plugins/com.jonbackhaus.specializer/`.

## Landing the Plane (Session Completion)

### MANDATORY WORKFLOW

**When ending a work session**, you MUST complete ALL steps below.

1. **File issues for remaining work** - Create issues for anything that needs follow-up
2. **Run quality gates** (if code changed) - Tests, linters, builds
3. **Update issue status** - Close finished work, update in-progress items
4. **Beads Sync** - This is MANDATORY: `bd sync`
5. **Git Add** - Stage all changes to the Git index (`git add`)
6. **Git Commit** - Author a meaningful commit message following Conventional Commit syntax and commit changes. Use the prefix '[agent] ' in the first line of the commit message **before the CC syntax** so I know the commit was made by an agent.
7. **Hand off** - Provide context for next session

### PROHIBITED

The following actions are not permitted.

- Never automatically run `git push`. The user will push changes manually.
