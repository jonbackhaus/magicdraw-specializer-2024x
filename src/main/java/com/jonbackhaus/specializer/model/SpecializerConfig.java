package com.jonbackhaus.specializer.model;

import com.nomagic.magicdraw.core.Project;
import com.nomagic.magicdraw.uml.BaseElement;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.Classifier;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.Element;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.Package;
import com.nomagic.uml2.ext.magicdraw.mdprofiles.Stereotype;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Configuration POJO that holds all wizard settings for the specialization operation.
 */
public class SpecializerConfig {

    /**
     * Relationship types that can be created between specialized and source elements.
     */
    public enum RelationshipType {
        GENERALIZATION("Generalization"),
        REALIZATION("Realization");

        private final String displayName;

        RelationshipType(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    /**
     * Direction of the relationship from perspective of the specialized element.
     */
    public enum RelationshipDirection {
        TARGET_TO_SOURCE("Target specializes Source (default)"),
        SOURCE_TO_TARGET("Source specializes Target");

        private final String displayName;

        RelationshipDirection(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    /**
     * Package structure preservation options.
     */
    public enum PackageStructure {
        PRESERVE("Preserve package structure"),
        FLATTEN("Flatten to target package");

        private final String displayName;

        PackageStructure(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    /**
     * Sync mode options when target package is not empty.
     */
    public enum SyncMode {
        SYNC("Sync (minimum changes to reach desired state)"),
        REFRESH("Refresh (additions only; do not remove)"),
        OVERWRITE("Overwrite (replace all existing elements)");

        private final String displayName;

        SyncMode(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    // Source configuration
    private List<Package> sourcePackages = new ArrayList<>();
    private boolean recursive = true;
    private Set<Stereotype> sourceStereotypeFilter = new HashSet<>();

    // Target configuration
    private Package targetPackage;
    private PackageStructure packageStructure = PackageStructure.PRESERVE;
    private Set<Stereotype> targetStereotypes = new HashSet<>();

    // Relationship configuration
    private RelationshipType relationshipType = RelationshipType.GENERALIZATION;
    private RelationshipDirection relationshipDirection = RelationshipDirection.TARGET_TO_SOURCE;

    // Sync mode configuration
    private SyncMode syncMode = SyncMode.SYNC;

    // Computed source classifiers (populated during preview)
    private List<Classifier> sourceClassifiers = new ArrayList<>();

    // Getters and setters

    public List<Package> getSourcePackages() {
        return sourcePackages;
    }

    public void setSourcePackages(List<Package> sourcePackages) {
        this.sourcePackages = sourcePackages != null ? sourcePackages : new ArrayList<>();
    }

    public boolean isRecursive() {
        return recursive;
    }

    public void setRecursive(boolean recursive) {
        this.recursive = recursive;
    }

    public Set<Stereotype> getSourceStereotypeFilter() {
        return sourceStereotypeFilter;
    }

    public void setSourceStereotypeFilter(Set<Stereotype> sourceStereotypeFilter) {
        this.sourceStereotypeFilter = sourceStereotypeFilter != null ? sourceStereotypeFilter : new HashSet<>();
    }

    public Package getTargetPackage() {
        return targetPackage;
    }

    public void setTargetPackage(Package targetPackage) {
        this.targetPackage = targetPackage;
    }

    public PackageStructure getPackageStructure() {
        return packageStructure;
    }

    public void setPackageStructure(PackageStructure packageStructure) {
        this.packageStructure = packageStructure;
    }

    public Set<Stereotype> getTargetStereotypes() {
        return targetStereotypes;
    }

    public void setTargetStereotypes(Set<Stereotype> targetStereotypes) {
        this.targetStereotypes = targetStereotypes != null ? targetStereotypes : new HashSet<>();
    }

    public RelationshipType getRelationshipType() {
        return relationshipType;
    }

    public void setRelationshipType(RelationshipType relationshipType) {
        this.relationshipType = relationshipType;
    }

    public RelationshipDirection getRelationshipDirection() {
        return relationshipDirection;
    }

    public void setRelationshipDirection(RelationshipDirection relationshipDirection) {
        this.relationshipDirection = relationshipDirection;
    }

    public SyncMode getSyncMode() {
        return syncMode;
    }

    public void setSyncMode(SyncMode syncMode) {
        this.syncMode = syncMode;
    }

    public List<Classifier> getSourceClassifiers() {
        return sourceClassifiers;
    }

    public void setSourceClassifiers(List<Classifier> sourceClassifiers) {
        this.sourceClassifiers = sourceClassifiers != null ? sourceClassifiers : new ArrayList<>();
    }

    /**
     * Validates the configuration for completeness.
     *
     * @return error message if invalid, null if valid
     */
    public String validate() {
        if (sourcePackages.isEmpty()) {
            return "At least one source package must be selected.";
        }
        if (targetPackage == null) {
            return "A target package must be selected.";
        }
        return null;
    }

    /**
     * Checks if any source stereotype filter is applied.
     *
     * @return true if filtering by stereotype
     */
    public boolean hasSourceStereotypeFilter() {
        return !sourceStereotypeFilter.isEmpty();
    }

    /**
     * Checks if any target stereotypes should be applied.
     *
     * @return true if stereotypes should be applied to created elements
     */
    public boolean hasTargetStereotypes() {
        return !targetStereotypes.isEmpty();
    }

    // ===== Serialization for saving/loading config =====

    /** Marker prefix for identifying Specializer config comments */
    public static final String CONFIG_MARKER = "[Specializer Config]";

    /**
     * Serializes the configuration to a string format for storage in a Comment.
     * Format: key=value pairs separated by newlines, with element IDs for references.
     *
     * @return serialized configuration string
     */
    public String serialize() {
        StringBuilder sb = new StringBuilder();
        sb.append(CONFIG_MARKER).append("\n");

        // Source packages (by ID)
        sb.append("sourcePackages=");
        for (int i = 0; i < sourcePackages.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(sourcePackages.get(i).getID());
        }
        sb.append("\n");

        // Recursive flag
        sb.append("recursive=").append(recursive).append("\n");

        // Source stereotype filter (by ID)
        sb.append("sourceStereotypeFilter=");
        int idx = 0;
        for (Stereotype s : sourceStereotypeFilter) {
            if (idx++ > 0) sb.append(",");
            sb.append(s.getID());
        }
        sb.append("\n");

        // Target package (by ID)
        sb.append("targetPackage=").append(targetPackage != null ? targetPackage.getID() : "").append("\n");

        // Package structure
        sb.append("packageStructure=").append(packageStructure.name()).append("\n");

        // Target stereotypes (by ID)
        sb.append("targetStereotypes=");
        idx = 0;
        for (Stereotype s : targetStereotypes) {
            if (idx++ > 0) sb.append(",");
            sb.append(s.getID());
        }
        sb.append("\n");

        // Relationship type and direction
        sb.append("relationshipType=").append(relationshipType.name()).append("\n");
        sb.append("relationshipDirection=").append(relationshipDirection.name()).append("\n");

        // Sync mode
        sb.append("syncMode=").append(syncMode.name()).append("\n");

        return sb.toString();
    }

    /**
     * Deserializes configuration from a string and populates this config object.
     * Resolves element IDs to actual model elements using the provided project.
     *
     * @param data the serialized configuration string
     * @param project the project to resolve element IDs
     * @return true if deserialization was successful, false otherwise
     */
    public boolean deserialize(String data, Project project) {
        if (data == null || !data.startsWith(CONFIG_MARKER)) {
            return false;
        }

        try {
            String[] lines = data.split("\n");
            for (String line : lines) {
                if (line.equals(CONFIG_MARKER) || line.trim().isEmpty()) {
                    continue;
                }

                int eqIdx = line.indexOf('=');
                if (eqIdx < 0) continue;

                String key = line.substring(0, eqIdx);
                String value = line.substring(eqIdx + 1);

                switch (key) {
                    case "sourcePackages":
                        sourcePackages.clear();
                        if (!value.isEmpty()) {
                            for (String id : value.split(",")) {
                                BaseElement el = project.getElementByID(id.trim());
                                if (el instanceof Package) {
                                    sourcePackages.add((Package) el);
                                }
                            }
                        }
                        break;

                    case "recursive":
                        recursive = Boolean.parseBoolean(value);
                        break;

                    case "sourceStereotypeFilter":
                        sourceStereotypeFilter.clear();
                        if (!value.isEmpty()) {
                            for (String id : value.split(",")) {
                                BaseElement el = project.getElementByID(id.trim());
                                if (el instanceof Stereotype) {
                                    sourceStereotypeFilter.add((Stereotype) el);
                                }
                            }
                        }
                        break;

                    case "targetPackage":
                        if (!value.isEmpty()) {
                            BaseElement el = project.getElementByID(value);
                            if (el instanceof Package) {
                                targetPackage = (Package) el;
                            }
                        }
                        break;

                    case "packageStructure":
                        try {
                            packageStructure = PackageStructure.valueOf(value);
                        } catch (IllegalArgumentException e) {
                            // Keep default
                        }
                        break;

                    case "targetStereotypes":
                        targetStereotypes.clear();
                        if (!value.isEmpty()) {
                            for (String id : value.split(",")) {
                                BaseElement el = project.getElementByID(id.trim());
                                if (el instanceof Stereotype) {
                                    targetStereotypes.add((Stereotype) el);
                                }
                            }
                        }
                        break;

                    case "relationshipType":
                        try {
                            relationshipType = RelationshipType.valueOf(value);
                        } catch (IllegalArgumentException e) {
                            // Keep default
                        }
                        break;

                    case "relationshipDirection":
                        try {
                            relationshipDirection = RelationshipDirection.valueOf(value);
                        } catch (IllegalArgumentException e) {
                            // Keep default
                        }
                        break;

                    case "syncMode":
                        try {
                            syncMode = SyncMode.valueOf(value);
                        } catch (IllegalArgumentException e) {
                            // Keep default
                        }
                        break;
                }
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
