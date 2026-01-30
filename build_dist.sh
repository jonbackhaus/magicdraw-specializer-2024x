#!/bin/bash
#
# Build distribution script for MagicDraw Specializer Plugin
# Creates a ZIP file compatible with MagicDraw's Resource Manager
#

set -e

JAVA_HOME=/opt/homebrew/opt/openjdk@17
VERSION="1.0.0"
PLUGIN_ID="com.jonbackhaus.specializer"
OUTPUT_DIR="dist"
PLUGIN_DIR="${OUTPUT_DIR}/plugins/${PLUGIN_ID}"

echo "Building Specializer Plugin v${VERSION}..."

# Clean previous build
rm -rf "${OUTPUT_DIR}"
rm -f target/specializer.jar

# Build with Maven
echo "Running Maven build..."
mvn clean package -q

if [ ! -f "target/specializer.jar" ]; then
    echo "ERROR: Build failed - specializer.jar not found"
    exit 1
fi

# Create plugin directory structure
echo "Creating distribution package..."
mkdir -p "${PLUGIN_DIR}"

# Copy plugin files
cp target/specializer.jar "${PLUGIN_DIR}/"
cp src/main/resources/plugin.xml "${PLUGIN_DIR}/"

# Create distribution ZIP
cd "${OUTPUT_DIR}"
zip -r "../specializer-plugin-2024x-v${VERSION}.zip" plugins/

echo ""
echo "Build complete!"
echo "  Distribution: specializer-plugin-2024x-v${VERSION}.zip"
echo ""
echo "To install:"
echo "  1. Open MagicDraw"
echo "  2. Help > Resource Manager"
echo "  3. Import > Import from File"
echo "  4. Select the ZIP file"
echo ""
echo "Or manually copy to: <MagicDraw>/plugins/${PLUGIN_ID}/"
