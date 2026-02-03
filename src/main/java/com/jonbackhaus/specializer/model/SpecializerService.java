package com.jonbackhaus.specializer.model;

import com.nomagic.magicdraw.core.Project;
import com.nomagic.magicdraw.openapi.uml.ModelElementsManager;
import com.nomagic.magicdraw.openapi.uml.SessionManager;
import com.nomagic.uml2.ext.jmi.helpers.StereotypesHelper;
import com.nomagic.uml2.ext.magicdraw.classes.mdinterfaces.Interface;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.Classifier;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.Comment;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.Element;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.Enumeration;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.Generalization;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.Package;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.PackageableElement;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.DataType;
import com.nomagic.uml2.ext.magicdraw.mdprofiles.Stereotype;
import com.nomagic.uml2.impl.ElementsFactory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Service class that performs the actual model manipulation for creating elements with Generalization relationships.
 */
public class SpecializerService {

    private static final Logger LOG = LoggerFactory.getLogger(SpecializerService.class);

    private final Project project;
    private final ElementsFactory factory;
    private final ModelElementsManager elementsManager;

    public SpecializerService(Project project) {
        this.project = project;
        this.factory = project.getElementsFactory();
        this.elementsManager = ModelElementsManager.getInstance();
    }

    /**
     * Collects all classifiers from the source packages that match the filter criteria.
     *
     * @param config the Specializer configuration
     * @return list of classifiers to create target elements for
     */
    public List<Classifier> collectSourceClassifiers(SpecializerConfig config) {
        List<Classifier> classifiers = new ArrayList<>();
        Set<Stereotype> filter = config.getSourceStereotypeFilter();
        boolean hasFilter = config.hasSourceStereotypeFilter();

        for (Package sourcePackage : config.getSourcePackages()) {
            collectClassifiersFromPackage(sourcePackage, classifiers, config.isRecursive(), filter, hasFilter);
        }

        LOG.info("Collected {} classifiers from {} source package(s)", classifiers.size(), config.getSourcePackages().size());
        return classifiers;
    }

    private void collectClassifiersFromPackage(Package pkg, List<Classifier> classifiers,
                                                boolean recursive, Set<Stereotype> filter, boolean hasFilter) {
        Collection<PackageableElement> elements = pkg.getPackagedElement();

        for (PackageableElement element : elements) {
            if (element instanceof Classifier && !(element instanceof Package)) {
                Classifier classifier = (Classifier) element;

                // Apply stereotype filter if specified
                if (hasFilter) {
                    if (matchesAnyStereotype(classifier, filter)) {
                        classifiers.add(classifier);
                    }
                } else {
                    classifiers.add(classifier);
                }
            }

            // Recurse into sub-packages if enabled
            if (recursive && element instanceof Package) {
                collectClassifiersFromPackage((Package) element, classifiers, recursive, filter, hasFilter);
            }
        }
    }

    private boolean matchesAnyStereotype(Element element, Set<Stereotype> stereotypes) {
        for (Stereotype stereotype : stereotypes) {
            if (StereotypesHelper.hasStereotype(element, stereotype)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Creates target elements with Generalization relationships based on the configuration.
     * Handles SYNC, REFRESH, and OVERWRITE modes appropriately.
     *
     * @param config the Specializer configuration
     * @return the result of the operation
     */
    public SpecializerResult createSpecializations(SpecializerConfig config) {
        List<Classifier> sourceClassifiers = config.getSourceClassifiers();
        if (sourceClassifiers.isEmpty()) {
            return new SpecializerResult(0, 0, 0, "No source classifiers to specialize.");
        }

        int created = 0;
        int skipped = 0;
        int deleted = 0;
        int failed = 0;
        StringBuilder errors = new StringBuilder();

        SessionManager.getInstance().createSession(project, "Specializer: Create Elements");
        try {
            // Build package mapping if preserving structure
            Map<Package, Package> packageMapping = new HashMap<>();
            if (config.getPackageStructure() == SpecializerConfig.PackageStructure.PRESERVE) {
                packageMapping = buildPackageMapping(config);
            }

            // Collect existing target elements that match the target stereotypes
            Map<Classifier, Classifier> existingMappings = findExistingTargetElements(config, packageMapping);
            Set<Classifier> existingTargets = new HashSet<>(existingMappings.values());

            // Handle OVERWRITE mode - delete all matching target elements first
            if (config.getSyncMode() == SpecializerConfig.SyncMode.OVERWRITE) {
                for (Classifier target : existingTargets) {
                    try {
                        deleteElement(target);
                        deleted++;
                    } catch (Exception e) {
                        LOG.error("Failed to delete {}: {}", target.getName(), e.getMessage());
                    }
                }
                existingMappings.clear();
                existingTargets.clear();
            }

            // Track which existing targets are still valid (have a source)
            Set<Classifier> matchedTargets = new HashSet<>();

            // Process each source classifier
            for (Classifier source : sourceClassifiers) {
                try {
                    // Check if a matching target already exists
                    Classifier existingTarget = existingMappings.get(source);

                    if (existingTarget != null) {
                        // Target already exists with proper relationship - skip creation
                        matchedTargets.add(existingTarget);
                        skipped++;
                        LOG.debug("Skipped {} - already exists as {}", source.getName(), existingTarget.getName());
                    } else {
                        // Create new target element with Generalization
                        createTargetElement(source, config, packageMapping);
                        created++;
                    }
                } catch (Exception e) {
                    failed++;
                    LOG.error("Failed to create target element for {}: {}", source.getName(), e.getMessage(), e);
                    errors.append("Failed: ").append(source.getName()).append(" - ").append(e.getMessage()).append("\n");
                }
            }

            // Handle SYNC mode - delete unmatched targets (not in REFRESH mode)
            if (config.getSyncMode() == SpecializerConfig.SyncMode.SYNC) {
                for (Classifier target : existingTargets) {
                    if (!matchedTargets.contains(target)) {
                        try {
                            deleteElement(target);
                            deleted++;
                            LOG.debug("Deleted orphaned target: {}", target.getName());
                        } catch (Exception e) {
                            LOG.error("Failed to delete orphaned target {}: {}", target.getName(), e.getMessage());
                        }
                    }
                }
            }

            SessionManager.getInstance().closeSession(project);
            LOG.info("Specializer complete: {} created, {} skipped, {} deleted, {} failed",
                    created, skipped, deleted, failed);

        } catch (Exception e) {
            SessionManager.getInstance().cancelSession(project);
            LOG.error("Session failed: {}", e.getMessage(), e);
            return new SpecializerResult(0, 0, 0, "Session failed: " + e.getMessage());
        }

        String errorMsg = errors.length() > 0 ? errors.toString() : null;
        return new SpecializerResult(created, deleted, failed, errorMsg, skipped);
    }

    /**
     * Finds existing target elements that have the target stereotypes and are related to source elements.
     * Returns a mapping from source classifier to existing target classifier.
     */
    private Map<Classifier, Classifier> findExistingTargetElements(SpecializerConfig config,
                                                                    Map<Package, Package> packageMapping) {
        Map<Classifier, Classifier> sourceToTarget = new HashMap<>();
        Set<Stereotype> targetStereotypes = config.getTargetStereotypes();
        boolean hasTargetStereotypes = config.hasTargetStereotypes();

        // Collect all target packages to search
        Set<Package> targetPackages = new HashSet<>();
        targetPackages.add(config.getTargetPackage());
        if (config.getPackageStructure() == SpecializerConfig.PackageStructure.PRESERVE) {
            targetPackages.addAll(packageMapping.values());
        }

        // Find all classifiers in target packages
        for (Package targetPkg : targetPackages) {
            collectTargetClassifiers(targetPkg, config, sourceToTarget, targetStereotypes, hasTargetStereotypes);
        }

        return sourceToTarget;
    }

    /**
     * Collects target classifiers from a package and maps them to their source elements.
     */
    private void collectTargetClassifiers(Package pkg, SpecializerConfig config,
                                          Map<Classifier, Classifier> sourceToTarget,
                                          Set<Stereotype> targetStereotypes, boolean hasTargetStereotypes) {
        for (PackageableElement element : pkg.getPackagedElement()) {
            if (element instanceof Classifier && !(element instanceof Package)) {
                Classifier target = (Classifier) element;

                // Check if target has the required stereotypes (if stereotypes are configured)
                if (hasTargetStereotypes && !matchesAllStereotypes(target, targetStereotypes)) {
                    continue;
                }

                // Find the source element this target is related to
                Classifier source = findRelatedSource(target, config);
                if (source != null && config.getSourceClassifiers().contains(source)) {
                    sourceToTarget.put(source, target);
                }
            }

            // Recurse into sub-packages if preserving structure
            if (element instanceof Package && config.getPackageStructure() == SpecializerConfig.PackageStructure.PRESERVE) {
                collectTargetClassifiers((Package) element, config, sourceToTarget, targetStereotypes, hasTargetStereotypes);
            }
        }
    }

    /**
     * Checks if an element has ALL the specified stereotypes.
     */
    private boolean matchesAllStereotypes(Element element, Set<Stereotype> stereotypes) {
        for (Stereotype stereotype : stereotypes) {
            if (!StereotypesHelper.hasStereotype(element, stereotype)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Finds the source classifier that a target is related to via Generalization.
     */
    private Classifier findRelatedSource(Classifier target, SpecializerConfig config) {
        boolean targetToSource = config.getRelationshipDirection() == SpecializerConfig.RelationshipDirection.TARGET_TO_SOURCE;

        if (targetToSource) {
            // Target specializes source - look at target's generalizations
            for (Generalization gen : target.getGeneralization()) {
                Classifier general = gen.getGeneral();
                if (general != null) {
                    return general;
                }
            }
        } else {
            // Source specializes target - look at elements that specialize this target
            // This is trickier - we need to find Generalizations where target is the general
            for (Element ownedElement : target.getOwnedElement()) {
                if (ownedElement instanceof Generalization) {
                    Generalization gen = (Generalization) ownedElement;
                    if (gen.getGeneral() == target) {
                        return gen.getSpecific();
                    }
                }
            }
        }

        return null;
    }

    /**
     * Deletes an element from the model.
     */
    private void deleteElement(Element element) throws Exception {
        elementsManager.removeElement(element);
    }

    /**
     * Builds a mapping from source packages to target packages, creating target packages as needed.
     */
    private Map<Package, Package> buildPackageMapping(SpecializerConfig config) {
        Map<Package, Package> mapping = new HashMap<>();
        Package targetRoot = config.getTargetPackage();

        for (Package sourceRoot : config.getSourcePackages()) {
            mapPackages(sourceRoot, targetRoot, mapping, config.isRecursive());
        }

        return mapping;
    }

    private void mapPackages(Package sourcePackage, Package targetParent,
                             Map<Package, Package> mapping, boolean recursive) {
        // Map this source package to a corresponding target package
        Package targetPackage = findOrCreatePackage(targetParent, sourcePackage.getName());
        mapping.put(sourcePackage, targetPackage);

        if (recursive) {
            for (PackageableElement element : sourcePackage.getPackagedElement()) {
                if (element instanceof Package) {
                    mapPackages((Package) element, targetPackage, mapping, recursive);
                }
            }
        }
    }

    private Package findOrCreatePackage(Package parent, String name) {
        // Look for existing package with the same name
        for (PackageableElement element : parent.getPackagedElement()) {
            if (element instanceof Package && name.equals(element.getName())) {
                return (Package) element;
            }
        }

        // Create new package
        Package newPackage = factory.createPackageInstance();
        newPackage.setName(name);
        try {
            elementsManager.addElement(newPackage, parent);
        } catch (Exception e) {
            LOG.error("Failed to create package {}: {}", name, e.getMessage());
            throw new RuntimeException("Failed to create package: " + name, e);
        }
        return newPackage;
    }

    private void createTargetElement(Classifier source, SpecializerConfig config,
                                      Map<Package, Package> packageMapping) throws Exception {
        // Determine target package
        Package targetPackage;
        if (config.getPackageStructure() == SpecializerConfig.PackageStructure.PRESERVE) {
            Package sourceParent = (Package) source.getOwner();
            targetPackage = packageMapping.getOrDefault(sourceParent, config.getTargetPackage());
        } else {
            targetPackage = config.getTargetPackage();
        }

        // Create the specialized element (same type as source)
        Classifier specialized = createClassifierOfSameType(source);
        specialized.setName(source.getName());
        elementsManager.addElement(specialized, targetPackage);

        // Create the relationship
        createRelationship(source, specialized, config);

        // Apply target stereotypes
        for (Stereotype stereotype : config.getTargetStereotypes()) {
            StereotypesHelper.addStereotype(specialized, stereotype);
        }

        LOG.debug("Created target element for {} in {}", source.getName(), targetPackage.getName());
    }

    private Classifier createClassifierOfSameType(Classifier source) {
        // Handle the most common classifier types
        if (source instanceof Interface) {
            return factory.createInterfaceInstance();
        } else if (source instanceof Enumeration) {
            return factory.createEnumerationInstance();
        } else if (source instanceof DataType) {
            return factory.createDataTypeInstance();
        } else {
            // Default to Class for all other classifier types
            return factory.createClassInstance();
        }
    }

    private void createRelationship(Classifier source, Classifier specialized,
                                    SpecializerConfig config) throws Exception {
        // Determine which is general and which is specific based on direction
        Classifier general, specific;
        if (config.getRelationshipDirection() == SpecializerConfig.RelationshipDirection.TARGET_TO_SOURCE) {
            // Target specializes source (default) - source is the general element
            general = source;
            specific = specialized;
        } else {
            // Source specializes target - target is the general element
            general = specialized;
            specific = source;
        }

        // Always use Generalization (Realization requires more complex handling)
        // Future enhancement: support InterfaceRealization for interfaces
        Generalization gen = factory.createGeneralizationInstance();
        gen.setGeneral(general);
        gen.setSpecific(specific);
        elementsManager.addElement(gen, specific);
    }

    // ===== Configuration persistence methods =====

    private static final String CONFIG_COMMENT_NAME = "Specializer Configuration";

    /**
     * Saves the configuration to the target package as a Comment element.
     * If a config comment already exists, it will be updated.
     *
     * @param config the configuration to save
     */
    public void saveConfiguration(SpecializerConfig config) {
        if (config.getTargetPackage() == null) {
            LOG.warn("Cannot save config: no target package");
            return;
        }

        Package targetPackage = config.getTargetPackage();
        String serialized = config.serialize();

        SessionManager.getInstance().createSession(project, "Save Specializer Config");
        try {
            // Look for existing config comment
            Comment existingComment = findConfigComment(targetPackage);

            if (existingComment != null) {
                // Update existing comment
                existingComment.setBody(serialized);
                LOG.info("Updated existing config in {}", targetPackage.getName());
            } else {
                // Create new comment
                Comment configComment = factory.createCommentInstance();
                configComment.setBody(serialized);
                configComment.getAnnotatedElement().add(targetPackage);
                elementsManager.addElement(configComment, targetPackage);
                LOG.info("Created new config comment in {}", targetPackage.getName());
            }

            SessionManager.getInstance().closeSession(project);
        } catch (Exception e) {
            SessionManager.getInstance().cancelSession(project);
            LOG.error("Failed to save config: {}", e.getMessage(), e);
        }
    }

    /**
     * Loads configuration from a Comment element in the given package.
     *
     * @param sourcePackage the package to search for configuration
     * @return loaded configuration, or null if not found
     */
    public SpecializerConfig loadConfiguration(Package sourcePackage) {
        if (sourcePackage == null) {
            return null;
        }

        Comment configComment = findConfigComment(sourcePackage);
        if (configComment == null) {
            LOG.debug("No config found in {}", sourcePackage.getName());
            return null;
        }

        String body = configComment.getBody();
        if (body == null || !body.startsWith(SpecializerConfig.CONFIG_MARKER)) {
            return null;
        }

        SpecializerConfig config = new SpecializerConfig();
        if (config.deserialize(body, project)) {
            LOG.info("Loaded config from {}", sourcePackage.getName());
            return config;
        }

        return null;
    }

    /**
     * Finds a Specializer config comment in the given package.
     *
     * @param pkg the package to search
     * @return the config Comment, or null if not found
     */
    private Comment findConfigComment(Package pkg) {
        for (Element ownedElement : pkg.getOwnedElement()) {
            if (ownedElement instanceof Comment) {
                Comment comment = (Comment) ownedElement;
                String body = comment.getBody();
                if (body != null && body.startsWith(SpecializerConfig.CONFIG_MARKER)) {
                    return comment;
                }
            }
        }
        return null;
    }

    /**
     * Checks if a package has a saved Specializer configuration.
     *
     * @param pkg the package to check
     * @return true if a config exists
     */
    public boolean hasConfiguration(Package pkg) {
        return findConfigComment(pkg) != null;
    }

    /**
     * Result of a Specializer operation.
     */
    public static class SpecializerResult {
        private final int created;
        private final int deleted;
        private final int failed;
        private final int skipped;
        private final String errorMessage;

        public SpecializerResult(int created, int deleted, int failed, String errorMessage) {
            this(created, deleted, failed, errorMessage, 0);
        }

        public SpecializerResult(int created, int deleted, int failed, String errorMessage, int skipped) {
            this.created = created;
            this.deleted = deleted;
            this.failed = failed;
            this.errorMessage = errorMessage;
            this.skipped = skipped;
        }

        public int getCreated() {
            return created;
        }

        public int getDeleted() {
            return deleted;
        }

        public int getFailed() {
            return failed;
        }

        public int getSkipped() {
            return skipped;
        }

        public String getErrorMessage() {
            return errorMessage;
        }

        public boolean hasErrors() {
            return errorMessage != null && !errorMessage.isEmpty();
        }

        public boolean isSuccess() {
            return failed == 0 && (created > 0 || skipped > 0);
        }
    }
}
