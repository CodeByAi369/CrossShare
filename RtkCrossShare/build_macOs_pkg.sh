#!/bin/bash

# ============================================================================
# CrossShare macOS Application Complete Packaging and Notarization Script
# ============================================================================
#
# Function Description:
#   Automatically builds, signs, packages, and notarizes CrossShare macOS application
#
# Usage:
#   Run in project root directory:
#   ./build_macOs_pkg.sh
#
# Output Results:
#   - Temporary Archive files: ~/Library/Developer/Xcode/Archives/YYYY-MM-DD/
#   - Final output directory: client/platform/macOs/build/Archive/
#   - Included files: 
#     * CrossShare.app (Signed)
#     * CrossShare.pkg (Unsigned)
#     * CrossShareSetup.pkg (Signed + Notarized)
#
# Notarization Requirements:
#   - Create AuthKey folder in the script directory
#   - Place API Key file at: client/platform/macOs/build/AuthKey/AuthKey_8V9XYSNNX4.p8
#   - Notarization step will be skipped if API Key doesn't exist (packaging still works)
#
# ============================================================================

set -e  # Exit script immediately on any error

# ============================================================================
# Configuration Variables
# ============================================================================

WORKSPACE_PATH="client/platform/macOs/CrossShare_mac/CrossShare.xcworkspace"  # Xcode workspace relative path
SCHEME_NAME="CrossShare"                    # Scheme name to build
PRODUCT_NAME="CrossShare"                   # Product name
BUNDLE_IDENTIFIER="com.realtek.crossshare.macos"  # Bundle ID
BUILD_CONFIGURATION="Release"               # Build configuration (Release/Debug)

# Output file names
APP_NAME="CrossShare.app"
UNSIGNED_PKG_NAME="CrossShare.pkg"
SIGNED_PKG_NAME="CrossShareSetup.pkg"

# Signing Configuration
APP_SIGN_IDENTITY="Developer ID Application: Wei Cheng Lin (JZKQ3RMSQL)"
PKG_SIGN_IDENTITY="Developer ID Installer: Wei Cheng Lin (JZKQ3RMSQL)"

# Notarization Configuration
KEYCHAIN_PROFILE="crossShare"                   # Keychain profile name
API_KEY_ID="8V9XYSNNX4"                         # API Key ID
API_ISSUER_ID="2afb956a-8532-4251-9369-a9b9d39be372"  # Issuer ID

# Global variable for notarization submission ID
SUBMISSION_ID=""

# Global variable for output path
FINAL_OUTPUT_DIR=""

# ============================================================================
# Function Definitions
# ============================================================================

# ----------------------------------------------------------------------------
# Function: print_header
# Description: Prints a header with separators
# Parameter: $1 - Header text
# ----------------------------------------------------------------------------
print_header() {
    echo ""
    echo "========================================"
    echo "$1"
    echo "========================================"
}

# ----------------------------------------------------------------------------
# Function: exit_with_error
# Description: Remove output path before exit
# Purpose:
#   1. Invoke exit_with_error if building error
#   2. Remove all of the files in output path
#   3. Avoid treating pkg as compiled successfully
# ----------------------------------------------------------------------------
exit_with_error() {
    if [ -n "$FINAL_OUTPUT_DIR" ] && [ -d "$FINAL_OUTPUT_DIR" ]; then
        rm -rf "$FINAL_OUTPUT_DIR"/* "$FINAL_OUTPUT_DIR"/.[!.]*
        echo "Clean existed files due to error"
    fi
    exit 1
}

# ----------------------------------------------------------------------------
# Function: check_xcode_environment
# Description: Checks and configures Xcode developer environment
# Purpose:
#   1. Checks current developer directory settings
#   2. Verifies Xcode.app is being used (not CommandLineTools)
#   3. Verifies xcodebuild command availability
# ----------------------------------------------------------------------------
check_xcode_environment() {
    print_header "Step 1: Checking Xcode Developer Environment"
    
    CURRENT_DEV_DIR=$(xcode-select --print-path 2>/dev/null || echo "")
    
    # Check if pointing to CommandLineTools
    if [[ "$CURRENT_DEV_DIR" == *"CommandLineTools"* ]] || [[ -z "$CURRENT_DEV_DIR" ]]; then
        echo "Error: Current developer directory points to Command Line Tools"
        echo "Please run: sudo xcode-select --switch /Applications/Xcode.app/Contents/Developer"
        exit_with_error
    fi
    
    # Verify xcodebuild command
    if ! command -v xcodebuild &> /dev/null; then
        echo "Error: xcodebuild command is not available"
        exit_with_error
    fi
    
    echo "Xcode environment validated"
}

# ----------------------------------------------------------------------------
# Function: setup_directories
# Description: Initializes script working directory and output paths
# Purpose:
#   1. Changes to script directory
#   2. Creates timestamp
#   3. Sets Archive and export paths
#   4. Creates necessary directories
# ----------------------------------------------------------------------------
setup_directories() {
    print_header "Step 2: Initializing Directories and Paths"
    
    # Get script directory (project root directory)
    SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
    cd "$SCRIPT_DIR"
    
    # Generate timestamp for file naming
    TIMESTAMP=$(date +%Y%m%d-%H%M%S)
    
    # Configure output paths
    ARCHIVE_DIR="$HOME/Library/Developer/Xcode/Archives/$(date +%Y-%m-%d)"
    ARCHIVE_PATH="$ARCHIVE_DIR/${PRODUCT_NAME}-${TIMESTAMP}.xcarchive"
    
    # Final output directory: relative to project root
    FINAL_OUTPUT_DIR="$SCRIPT_DIR/client/platform/macOs/build/Archive"
    
    # Create necessary directories
    mkdir -p "$ARCHIVE_DIR"
    mkdir -p "$FINAL_OUTPUT_DIR"
    echo "Directories initialized"
}

# ----------------------------------------------------------------------------
# Function: validate_workspace
# Description: Validates if Xcode workspace file exists
# Purpose:
#   Checks if workspace file exists, exits if not
# ----------------------------------------------------------------------------
validate_workspace() {
    print_header "Step 3: Validating Project Files"
    
    if [ ! -d "$WORKSPACE_PATH" ]; then
        echo "Error: Cannot find workspace file: $WORKSPACE_PATH"
        exit_with_error
    fi
    
    echo "Workspace validated"
}

# ----------------------------------------------------------------------------
# Function: clean_build
# Description: Cleans previous build artifacts
# Purpose:
#   Uses xcodebuild clean to clean previous builds, ensuring a fresh build
# ----------------------------------------------------------------------------
clean_build() {
    print_header "Step 4: Cleaning Previous Builds"
    
    # Execute clean command, continue if it fails
    xcodebuild clean \
        -workspace "$WORKSPACE_PATH" \
        -scheme "$SCHEME_NAME" \
        -configuration "$BUILD_CONFIGURATION" \
        -quiet 2>&1 || true
    
    echo "Build cleaned"

    if [ -d "$FINAL_OUTPUT_DIR" ]; then
        rm -rf "$FINAL_OUTPUT_DIR"/* "$FINAL_OUTPUT_DIR"/.[!.]*
        echo "Existed files cleaned"
    fi
}

# ----------------------------------------------------------------------------
# Function: build_archive
# Description: Builds Xcode Archive
# Purpose:
#   Uses xcodebuild archive command to build the application's archive package
#   This step compiles source code, links libraries, packages resources, etc.
# ----------------------------------------------------------------------------
build_archive() {
    print_header "Step 5: Building Archive"
    
    echo "Building archive..."
    
    # Execute archive build
    xcodebuild archive \
        -workspace "$WORKSPACE_PATH" \
        -scheme "$SCHEME_NAME" \
        -configuration "$BUILD_CONFIGURATION" \
        -archivePath "$ARCHIVE_PATH" \
        -destination 'generic/platform=macOS' \
        ONLY_ACTIVE_ARCH=NO ARCHS="arm64 x86_64" \
        -allowProvisioningUpdates \
        >/dev/null
    
    # Verify if archive was created successfully
    if [ ! -d "$ARCHIVE_PATH" ]; then
        echo "Error: Archive creation failed"
        exit_with_error
    fi
    
    echo "Archive built successfully"
}

# ----------------------------------------------------------------------------
# Function: export_build_products
# Description: Exports build products from Archive
# Purpose:
#   Directly copies build products from the Archive's Products directory
#   This simulates the "Custom -> Build Products" operation in Xcode GUI
# Principle:
#   The Products directory in the Archive contains all built application files
#   Directly copying these files is sufficient, no additional signing or packaging required
# ----------------------------------------------------------------------------
export_and_prepare_app() {
    print_header "Step 6: Exporting and Preparing Application"
    
    echo "Exporting application..."
    
    # Application path in Archive
    ARCHIVE_APP_PATH="$ARCHIVE_PATH/Products/Applications/$APP_NAME"
    
    # Verify if application exists
    if [ ! -d "$ARCHIVE_APP_PATH" ]; then
        echo "Error: Cannot find $APP_NAME in Archive"
        exit_with_error
    fi
    
    # Copy application to final output directory
    FINAL_APP_PATH="$FINAL_OUTPUT_DIR/$APP_NAME"
    
    # Remove destination if it already exists
    if [ -d "$FINAL_APP_PATH" ]; then
        rm -rf "$FINAL_APP_PATH"
    fi
    
    # Copy application
    cp -R "$ARCHIVE_APP_PATH" "$FINAL_APP_PATH"
    
    # Verify successful copy
    if [ ! -d "$FINAL_APP_PATH" ]; then
        echo "Error: Application copy failed"
        exit 1
    fi
    
    echo "Application exported successfully"
}

# ----------------------------------------------------------------------------
# Function: sign_app
# Description: Code signs the application
# Purpose:
#   Performs deep signing on the .app using Developer ID Application certificate
# ----------------------------------------------------------------------------
sign_app() {
    print_header "Step 7: Signing Application"
    
    echo "Signing application..."
    
    cd "$FINAL_OUTPUT_DIR"
    
    # Execute code signing
    if ! codesign --deep --force --options runtime \
      --sign "$APP_SIGN_IDENTITY" \
      "./$APP_NAME"  >/dev/null; then
        echo "Error: Application signing failed"
        exit_with_error
    fi
    
    # Verify signature
    if ! codesign --verify --deep --strict --verbose=2 "./$APP_NAME" 2>&1; then
        echo "Error: Application signature verification failed"
        exit_with_error
    fi
    
    echo "Application signed successfully"
}

# ----------------------------------------------------------------------------
# Function: create_pkg
# Description: Packages application into PKG file with preinstall/postinstall scripts
# Purpose:
#   Uses pkgbuild to create component package, then productbuild to create final package
#   Uses --root method to avoid automatic relocate tag addition
# ----------------------------------------------------------------------------
create_pkg() {
    print_header "Step 8: Creating PKG Installation Package"
    
    echo "Creating PKG with installation scripts..."
    
    cd "$FINAL_OUTPUT_DIR"
    
    # Scripts directory path (project root directory)
    local SCRIPTS_DIR="$SCRIPT_DIR"
    local COMPONENT_PKG_NAME="CrossShareComponent.pkg"
    local COMPONENT_PKG_PATH="$FINAL_OUTPUT_DIR/$COMPONENT_PKG_NAME"
    local PKG_PATH="$FINAL_OUTPUT_DIR/$UNSIGNED_PKG_NAME"
    
    # Remove if they already exist
    if [ -f "$COMPONENT_PKG_PATH" ]; then
        rm -f "$COMPONENT_PKG_PATH"
    fi
    if [ -f "$PKG_PATH" ]; then
        rm -f "$PKG_PATH"
    fi
    
    # Verify scripts directory exists (optional, for preinstall/postinstall)
    local HAS_SCRIPTS=false
    if [ -d "$SCRIPTS_DIR" ] && [ -f "$SCRIPTS_DIR/preinstall.sh" ] && [ -f "$SCRIPTS_DIR/postinstall.sh" ]; then
        HAS_SCRIPTS=true
        echo "Found installation scripts, will include them in package"
    else
        echo "No installation scripts found, creating package without scripts"
    fi
    
    # Prepare scripts directory if scripts exist
    local TEMP_SCRIPTS_DIR=""
    if [ "$HAS_SCRIPTS" = true ]; then
        TEMP_SCRIPTS_DIR=$(mktemp -d)
        cp "$SCRIPTS_DIR/preinstall.sh" "$TEMP_SCRIPTS_DIR/preinstall"
        cp "$SCRIPTS_DIR/postinstall.sh" "$TEMP_SCRIPTS_DIR/postinstall"
        chmod +x "$TEMP_SCRIPTS_DIR/preinstall"
        chmod +x "$TEMP_SCRIPTS_DIR/postinstall"
    fi

    if ! create_component_pkg \
            "$FINAL_OUTPUT_DIR" \
            "$APP_NAME" \
            "$BUNDLE_IDENTIFIER" \
            "$COMPONENT_PKG_NAME" \
            "$TEMP_SCRIPTS_DIR" \
            "$HAS_SCRIPTS"
    then
        exit_with_error
    fi

    if ! handle_relocate_tag \
            "$FINAL_OUTPUT_DIR" \
            "$COMPONENT_PKG_PATH"
    then
        exit_with_error
    fi

    if ! create_destribution_pkg \
            "$FINAL_OUTPUT_DIR" \
            "$COMPONENT_PKG_NAME" \
            "$UNSIGNED_PKG_NAME" \
            "$BUNDLE_IDENTIFIER"
    then
        exit_with_error
    fi

    echo "PKG created successfully with correct installation location"
}

create_component_pkg() {
    local FINAL_OUTPUT_DIR="$1"
    local APP_NAME="$2"
    local BUNDLE_IDENTIFIER="$3"
    local COMPONENT_PKG_NAME="$4"
    local TEMP_SCRIPTS_DIR="$5"
    local HAS_SCRIPTS="$6"

    echo "Step 8.1: Creating component package..."
    
    # Method: Copy app to temporary directory and use --root method
    # This avoids pkgbuild automatically adding relocate tag
    local TEMP_APP_DIR=$(mktemp -d)
    local APP_BASENAME=$(basename "./$APP_NAME")
    local TEMP_APP_PATH="$TEMP_APP_DIR/$APP_BASENAME"
    
    echo "  Copying application to temporary directory..."
    cp -R "./$APP_NAME" "$TEMP_APP_PATH"
    
    # Use --root method to create component package (instead of --component)
    # --root method doesn't automatically add relocate tag
    # install-location set to /Applications, app in temp dir will install to /Applications/CrossShare.app
    if [ "$HAS_SCRIPTS" = true ] && [ -n "$TEMP_SCRIPTS_DIR" ]; then
        # Create component package with scripts
        if ! pkgbuild \
          --root "$TEMP_APP_DIR" \
          --install-location /Applications \
          --identifier "$BUNDLE_IDENTIFIER" \
          --version "1.0.0" \
          --scripts "$TEMP_SCRIPTS_DIR" \
          "./$COMPONENT_PKG_NAME" 2>&1; then
            echo "Error: Component PKG creation failed"
            rm -rf "$TEMP_APP_DIR"
            [ -n "$TEMP_SCRIPTS_DIR" ] && rm -rf "$TEMP_SCRIPTS_DIR"
            return 1
        fi
    else
        # Create component package without scripts
        if ! pkgbuild \
          --root "$TEMP_APP_DIR" \
          --install-location /Applications \
          --identifier "$BUNDLE_IDENTIFIER" \
          --version "1.0.0" \
          "./$COMPONENT_PKG_NAME" 2>&1; then
            echo "Error: Component PKG creation failed"
            rm -rf "$TEMP_APP_DIR"
            return 1
        fi
    fi
    
    # Clean up temporary app directory
    rm -rf "$TEMP_APP_DIR"
    
    # Verify component package was created
    if [ ! -f "$COMPONENT_PKG_PATH" ]; then
        echo "Error: Component PKG file not found after creation"
        [ -n "$TEMP_SCRIPTS_DIR" ] && rm -rf "$TEMP_SCRIPTS_DIR"
        return 1
    fi

    return 0
}

handle_relocate_tag(){
    local FINAL_OUTPUT_DIR="$1"
    local COMPONENT_PKG_PATH="$2"

    # Remove the existed relocate tag in PackageInfo
    echo "Step 8.2: Fixing PackageInfo (removing relocate tag if present)..."
    local COMPONENT_DIR=$(mktemp -d)
    cd "$COMPONENT_DIR"

    if ! xar -xf "$COMPONENT_PKG_PATH" 2>/dev/null; then
        echo "Err: Fail at xar $COMPONENT_PKG_PATH" >&2
        return 1
    fi

    PKG_INFO_FILE=$(find . -name "PackageInfo" -type f | head -1)
    if [[ -z "$PKG_INFO_FILE" || ! -f "$PKG_INFO_FILE" ]]; then
        echo "Dont need to modify PackageInfo. Skip it" >&2
        return 0
    fi

    if ! grep -q '<relocate>' "$PKG_INFO_FILE"; then
        echo "PackageInfo doesn't contain relocate tag, no fix needed"
        return 0
    fi

    echo "Found relocate tag, removing..."
    sed -i '' '/<relocate>/,/<\/relocate>/d' "$PKG_INFO_FILE"
    if grep -q '<relocate>' "$PKG_INFO_FILE"; then
        echo "Err: Replace relocate failed" >&2
        return 1
    fi

    echo "Relocate tag removed from PackageInfo"
    # Rebuild component package using pkgutil --flatten
    if ! pkgutil --flatten . "$COMPONENT_PKG_PATH.fixed" 2>/dev/null; then
        echo "Err: Repack flatten failed" >&2
        return 1
    fi

    if [[ ! -f "$COMPONENT_PKG_PATH.fixed" ]]; then
        echo "Err: Not found component fixed pkg" >&2
        return 1
    fi

    # Verify the fixed package
    local TEST_DIR=$(mktemp -d)

    if ! xar -xf "$COMPONENT_PKG_PATH.fixed" -C "$TEST_DIR" 2>/dev/null; then
        echo "Warning: Cannot verify rebuilt package, using original"
        rm -rf "$TEST_DIR"
        rm -f "$COMPONENT_PKG_PATH.fixed"
        return 1
    fi

    if [[ ! -f "$TEST_DIR/PackageInfo" ]] || grep -q '<relocate>' "$TEST_DIR/PackageInfo" 2>/dev/null; then
        echo "Warning: Verification failed, using original package"
        rm -rf "$TEST_DIR"
        rm -f "$COMPONENT_PKG_PATH.fixed"
        return 1
    fi

    mv "$COMPONENT_PKG_PATH.fixed" "$COMPONENT_PKG_PATH"
    echo "Component package rebuilt without relocate tag"
    rm -rf "$TEST_DIR"

    cd "$FINAL_OUTPUT_DIR"
    rm -rf "$COMPONENT_DIR"
    
    # Clean up temporary scripts directory
    if [ -n "$TEMP_SCRIPTS_DIR" ]; then
        rm -rf "$TEMP_SCRIPTS_DIR"
    fi
    return 0
}

create_destribution_pkg() {
    local FINAL_OUTPUT_DIR="$1"
    local COMPONENT_PKG_NAME="$2"
    local UNSIGNED_PKG_NAME="$3"
    local BUNDLE_IDENTIFIER="$4"

    echo "Step 8.3: Creating final distribution package..."
    
    # Create Distribution.xml file to ensure correct installation location
    local DIST_XML=$(mktemp)
    cat > "$DIST_XML" << EOF
<?xml version="1.0" encoding="utf-8"?>
<installer-gui-script minSpecVersion="1">
    <pkg-ref id="$BUNDLE_IDENTIFIER">
        <bundle-version>
            <bundle CFBundleShortVersionString="1.0.0" CFBundleVersion="1" id="$BUNDLE_IDENTIFIER" path="CrossShare.app"/>
        </bundle-version>
    </pkg-ref>
    <options customize="never" require-scripts="false" hostArchitectures="x86_64,arm64"/>
    <choices-outline>
        <line choice="default">
            <line choice="$BUNDLE_IDENTIFIER"/>
        </line>
    </choices-outline>
    <choice id="default"/>
    <choice id="$BUNDLE_IDENTIFIER" visible="false" customLocation="/Applications">
        <pkg-ref id="$BUNDLE_IDENTIFIER"/>
    </choice>
    <pkg-ref id="$BUNDLE_IDENTIFIER" version="1.0.0" onConclusion="none" installKBytes="79325" updateKBytes="0">#CrossShareComponent.pkg</pkg-ref>
    <product id="$BUNDLE_IDENTIFIER" version="1.0.0"/>
</installer-gui-script>
EOF
    
    # Use productbuild to create final distribution package with Distribution file
    if ! productbuild \
      --distribution "$DIST_XML" \
      --package-path "$FINAL_OUTPUT_DIR" \
      --identifier "$BUNDLE_IDENTIFIER" \
      --version "1.0.0" \
      "./$UNSIGNED_PKG_NAME" 2>&1; then
        echo "Error: Final PKG creation failed"
        rm -f "$DIST_XML"
        return 1
    fi
    
    # Clean up Distribution.xml
    rm -f "$DIST_XML"
    
    # Verify final package was created
    if [ ! -f "$PKG_PATH" ]; then
        echo "Error: Final PKG file not found after creation"
        return 1
    fi
    
    return 0
}

# ----------------------------------------------------------------------------
# Function: sign_pkg
# Description: Signs the PKG file
# Purpose:
#   Uses Developer ID Installer certificate to sign the PKG
# ----------------------------------------------------------------------------
sign_pkg() {
    print_header "Step 9: Signing PKG Installation Package"
    
    echo "Signing PKG..."
    
    cd "$FINAL_OUTPUT_DIR"
    
    SIGNED_PKG_PATH="$FINAL_OUTPUT_DIR/$SIGNED_PKG_NAME"
    
    # Remove if it already exists
    if [ -f "$SIGNED_PKG_PATH" ]; then
        rm -f "$SIGNED_PKG_PATH"
    fi
    
    # Sign the PKG
    if ! productsign --sign "$PKG_SIGN_IDENTITY" \
      "./$UNSIGNED_PKG_NAME" \
      "./$SIGNED_PKG_NAME"; then
        echo "Error: PKG signing failed"
        exit_with_error
    fi
    
    # Verify if signed PKG was created successfully
    if [ ! -f "$SIGNED_PKG_PATH" ]; then
        echo "Error: Signed PKG file not found after signing"
        exit_with_error
    fi
    
    echo "PKG signed successfully"
}

# ----------------------------------------------------------------------------
# Function: verify_pkg_signature
# Description: Verifies PKG signature
# Purpose:
#   Uses pkgutil to verify PKG signature information
# ----------------------------------------------------------------------------
verify_pkg_signature() {
    print_header "Step 10: Verifying PKG Signature"
    
    echo "Verifying PKG signature..."
    
    cd "$FINAL_OUTPUT_DIR"
    
    # Verify signature
    if ! pkgutil --check-signature "./$SIGNED_PKG_NAME" 2>&1; then
        echo "Error: PKG signature verification failed"
        exit_with_error
    fi
    
    echo "PKG signature verified successfully"
}

# ----------------------------------------------------------------------------
# Function: store_notarization_credentials
# Description: Stores notarization credentials in Keychain
# Purpose:
#   Uses notarytool to store API credentials in Keychain for later use
# ----------------------------------------------------------------------------
store_notarization_credentials() {
    print_header "Step 11: Storing Notarization Credentials"
    
    # API Key path: AuthKey subdirectory in script directory
    API_KEY_PATH="$SCRIPT_DIR/client/platform/macOs/build/AuthKey/AuthKey_${API_KEY_ID}.p8"
    
    # Check if API Key file exists
    if [ ! -f "$API_KEY_PATH" ]; then
        echo "Skipping notarization: API Key file not found"
        return 1
    fi
    
    # Check if credentials already exist
    if xcrun notarytool history --keychain-profile "$KEYCHAIN_PROFILE" &> /dev/null; then
        echo "Using existing notarization credentials"
        return 0
    fi
    
    echo "Storing notarization credentials..."
    
    # Store credentials
    if xcrun notarytool store-credentials "$KEYCHAIN_PROFILE" \
        --key "$API_KEY_PATH" \
        --key-id "$API_KEY_ID" \
        --issuer "$API_ISSUER_ID"; then
        echo "Credentials stored successfully"
        return 0
    else
        echo "Error: Credential storage failed"
        return 1
    fi
}

# ----------------------------------------------------------------------------
# Function: submit_for_notarization
# Description: Submits PKG for notarization
# Purpose:
#   Uploads PKG to Apple servers for notarization, waits for completion
# ----------------------------------------------------------------------------
submit_for_notarization() {
    print_header "Step 12: Submitting Notarization Request"
    
    SIGNED_PKG_PATH="$FINAL_OUTPUT_DIR/$SIGNED_PKG_NAME"
    
    echo "Submitting PKG for notarization..."
    echo "This may take several minutes..."
    
    # Submit for notarization and wait for result
    NOTARIZATION_OUTPUT=$(xcrun notarytool submit "$SIGNED_PKG_PATH" \
        --keychain-profile "$KEYCHAIN_PROFILE" \
        --wait 2>&1 | tee /dev/tty)
    
    # Extract Submission ID from output
    SUBMISSION_ID=$(echo "$NOTARIZATION_OUTPUT" | grep -Eo 'id: [a-f0-9-]+' | head -1 | cut -d' ' -f2)
    
    if [ -z "$SUBMISSION_ID" ]; then
        echo "Error: Cannot retrieve Submission ID"
        return 1
    fi
    
    echo "Notarization submitted (ID: $SUBMISSION_ID)"
    
    # Wait 10 seconds for notarization results to take effect
    sleep 10
    
    return 0
}

# ----------------------------------------------------------------------------
# Function: check_notarization_status
# Description: Checks notarization status
# Purpose:
#   Queries detailed status and logs of notarization request
# ----------------------------------------------------------------------------
check_notarization_status() {
    print_header "Step 13: Checking Notarization Status"
    
    if [ -z "$SUBMISSION_ID" ]; then
        echo "Warning: Submission ID not found"
        return 1
    fi
    
    echo "Checking notarization status..."
    
    # Query status
    xcrun notarytool info "$SUBMISSION_ID" --keychain-profile "$KEYCHAIN_PROFILE"
    
    echo "Status check completed"
}

# ----------------------------------------------------------------------------
# Function: staple_notarization
# Description: Attaches notarization ticket to PKG
# Purpose:
#   Uses stapler to attach notarization ticket to PKG for offline verification
# ----------------------------------------------------------------------------
staple_notarization() {
    print_header "Step 14: Attaching Notarization Ticket"
    
    SIGNED_PKG_PATH="$FINAL_OUTPUT_DIR/$SIGNED_PKG_NAME"
    
    echo "Stapling notarization ticket..."
    
    if xcrun stapler staple "$SIGNED_PKG_PATH" 2>&1; then
        echo "Notarization ticket stapled successfully"
        return 0
    else
        echo "Warning: Notarization ticket stapling failed"
        return 1
    fi
}

# ----------------------------------------------------------------------------
# Function: verify_notarization
# Description: Verifies signature and notarization
# Purpose:
#   Uses spctl to verify PKG signature and notarization status
# ----------------------------------------------------------------------------
verify_notarization() {
    print_header "Step 15: Verifying Signature and Notarization"
    
    SIGNED_PKG_PATH="$FINAL_OUTPUT_DIR/$SIGNED_PKG_NAME"
    
    echo "Verifying notarization..."
    
    # Use spctl to verify
    if spctl -a -vv -t install "$SIGNED_PKG_PATH" 2>&1; then
        echo "Notarization verified successfully"
        return 0
    else
        echo "Warning: Notarization verification failed (may still be processing)"
        return 1
    fi
}

# ----------------------------------------------------------------------------
# Function: print_summary
# Description: Prints final result summary
# Purpose:
#   Displays paths and information about all output files
# ----------------------------------------------------------------------------
print_summary() {
    print_header "Packaging Complete"
    
    echo ""
    echo "Output directory: $FINAL_OUTPUT_DIR"
    echo ""
    echo "Generated files:"
    echo "  - $APP_NAME (Signed)"
    echo "  - $UNSIGNED_PKG_NAME (Unsigned)"
    echo "  - $SIGNED_PKG_NAME (Signed${NOTARIZATION_STATUS})"
    echo ""
    
    # Display Submission ID if available
    if [ -n "$SUBMISSION_ID" ]; then
        echo "Notarization ID: $SUBMISSION_ID"
        echo ""
    fi
    
    # Open output directory
    open "$FINAL_OUTPUT_DIR"
    
    echo "All steps completed"
}

# ============================================================================
# Main Program Flow
# ============================================================================

main() {
    echo "========================================"
    echo "CrossShare macOS Complete Packaging"
    echo "========================================"
    
    # Initialize notarization status
    NOTARIZATION_STATUS=""
    
    # Execute each step
    check_xcode_environment     # Step 1: Check Xcode environment
    setup_directories           # Step 2: Initialize directories
    validate_workspace          # Step 3: Validate project files
    clean_build                 # Step 4: Clean builds
    build_archive               # Step 5: Build Archive
    export_and_prepare_app      # Step 6: Export and prepare app
    sign_app                    # Step 7: Sign app
    create_pkg                  # Step 8: Create PKG
    sign_pkg                    # Step 9: Sign PKG
    verify_pkg_signature        # Step 10: Verify PKG signature
    
    # Notarization process (optional, if API Key exists)
    RESULT=0
    if store_notarization_credentials; then
        NOTARIZATION_STATUS=" + Notarized"

        if submit_for_notarization; then
            check_notarization_status || true
            staple_notarization || true
            verify_notarization || true
        else
            RESULT=1
            NOTARIZATION_STATUS=" + Notarization Failed"
        fi
    else
        RESULT=1
        NOTARIZATION_STATUS=" (Not Notarized)"
    fi
    
    print_summary               # Print result summary

    if [ "$RESULT" -eq 1 ]; then
        exit_with_error
    fi
}

# Run main program
main
