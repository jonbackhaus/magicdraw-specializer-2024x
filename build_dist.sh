#!/bin/bash
#
# Build distribution script for MagicDraw Specializer Plugin
# Creates a ZIP file compatible with MagicDraw's Resource Manager
#

set -e

# Configuration
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
VERSION="0.1.0"
PLUGIN_ID="com.jonbackhaus.specializer"
PLUGIN_NAME="Specializer"
PROVIDER="Jon Backhaus"
JAR_NAME="magicdraw-specializer-${VERSION}.jar"

# Paths
OUTPUT_DIR="dist"
BUILD_DIR="${OUTPUT_DIR}/build"
PLUGIN_DIR="${BUILD_DIR}/plugins/${PLUGIN_ID}"
BUNDLE_NAME="specializer-plugin-2024x-v${VERSION}.zip"

echo "Building Specializer Plugin v${VERSION}..."

# Clean previous build
rm -rf "${OUTPUT_DIR}"
rm -f target/*.jar

# Build with Maven
echo "Running Maven build..."
mvn clean package -q

if [ ! -f "target/${JAR_NAME}" ]; then
    echo "ERROR: Build failed - ${JAR_NAME} not found"
    exit 1
fi

# Create plugin directory structure
echo "Creating distribution package..."
mkdir -p "${PLUGIN_DIR}"

# Copy JAR
cp "target/${JAR_NAME}" "${PLUGIN_DIR}/"

# Template plugin.xml
echo "Generating plugin.xml..."
sed -e "s/@@PLUGIN_ID@@/${PLUGIN_ID}/g" \
    -e "s/@@PLUGIN_NAME@@/${PLUGIN_NAME}/g" \
    -e "s/@@VERSION@@/${VERSION}/g" \
    -e "s/@@PROVIDER@@/${PROVIDER}/g" \
    -e "s/@@JAR_NAME@@/${JAR_NAME}/g" \
    src/main/resources/plugin.xml.template > "${PLUGIN_DIR}/plugin.xml"

# Create Resource Descriptor
echo "Generating resource descriptor..."
cat > "${BUILD_DIR}/resourceDescriptor.xml" << EOF
<?xml version="1.0" encoding="UTF-8"?>
<resourceDescriptor critical="false" date="$(date -u +"%Y-%m-%dT%H:%M:%SZ")"
                    description="${PLUGIN_NAME} plugin for MagicDraw/Cameo 2024x - Bulk create specializations of classifier elements"
                    group="Plugins"
                    homePage=""
                    id="${PLUGIN_ID}"
                    mdVersionMax="2024.3.*"
                    mdVersionMin="2024.3.0"
                    name="${PLUGIN_NAME}"
                    product="MagicDraw"
                    type="Plugin"
                    version="${VERSION}">
    <installation>
        <file from="plugins/${PLUGIN_ID}/plugin.xml"
              to="plugins/${PLUGIN_ID}/plugin.xml"/>
        <file from="plugins/${PLUGIN_ID}/${JAR_NAME}"
              to="plugins/${PLUGIN_ID}/${JAR_NAME}"/>
    </installation>
</resourceDescriptor>
EOF

# Create distribution ZIP
echo "Creating ZIP bundle..."
cd "${BUILD_DIR}"
zip -r "../${BUNDLE_NAME}" resourceDescriptor.xml plugins/
cd ../..

# Clean up build directory, leaving only the ZIP in dist/
rm -rf "${BUILD_DIR}"

echo ""
echo "Build complete!"
echo "  Distribution: ${OUTPUT_DIR}/${BUNDLE_NAME}"
echo ""
echo "To install:"
echo "  1. Open MagicDraw"
echo "  2. Help > Resource Manager"
echo "  3. Import > Import from File"
echo "  4. Select the ZIP file"
echo ""
echo "Or manually copy to: <MagicDraw>/plugins/${PLUGIN_ID}/"
