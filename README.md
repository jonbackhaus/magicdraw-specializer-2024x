# MagicDraw Specializer Plugin

A plugin for MagicDraw/Cameo 2024x that bulk creates "specializations" of existing classifier elements via a guided wizard.

## What It Does

Right-click a Package in the Containment tree, launch the Specializer wizard, and bulk-create new elements that specialize (or realize) the classifiers in your source package(s). The wizard walks through:

1. **Source** - Pick one or more source packages; optionally recurse into sub-packages and filter by stereotype
2. **Target** - Choose a destination package; preserve or flatten the source package structure
3. **Stereotypes** - Apply stereotypes to the newly created elements
4. **Relationship** - Generalization (default) or Realization, with configurable direction
5. **Sync Mode** - Sync (minimum changes), Refresh (additions only), or Overwrite
6. **Preview** - Review what will be created before committing

The wizard configuration is persisted as a Comment in the target package so it can be re-loaded on subsequent runs.

## Requirements

- MagicDraw or Cameo Systems Modeler **2024x R3**
- Java 17

## Installation

Download the latest release ZIP (`specializer-plugin-2024x-v{VERSION}.zip`), then:

1. Open MagicDraw
2. **Help > Resource Manager**
3. **Import > Import from File** and select the ZIP

Or manually extract the ZIP contents into your MagicDraw installation's `plugins/` directory.

## Building from Source

Requires MagicDraw 2024x R3 installed at `/Applications/MagicDraw 2024xR3` (configurable via `md.path` in `pom.xml`).

```bash
# Build JAR only
mvn clean package

# Build distributable ZIP
./build_dist.sh
```

Output: `dist/specializer-plugin-2024x-v{VERSION}.zip`

## License

[MIT](LICENSE)
