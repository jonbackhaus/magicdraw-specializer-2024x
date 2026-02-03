package com.jonbackhaus.specializer.model;

import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.Classifier;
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
}
