package com.jonbackhaus.specializer.ui;

import com.jonbackhaus.specializer.model.SpecializerConfig;
import com.jonbackhaus.specializer.model.SpecializerConfig.PackageStructure;
import com.jonbackhaus.specializer.model.SpecializerConfig.RelationshipDirection;
import com.jonbackhaus.specializer.model.SpecializerConfig.RelationshipType;
import com.jonbackhaus.specializer.model.SpecializerConfig.SyncMode;
import com.jonbackhaus.specializer.model.SpecializerService;
import com.nomagic.magicdraw.core.Application;
import com.nomagic.magicdraw.core.Project;
import com.nomagic.magicdraw.uml.Finder;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.Classifier;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.Element;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.NamedElement;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.Package;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.PackageableElement;
import com.nomagic.uml2.ext.magicdraw.mdprofiles.Profile;
import com.nomagic.uml2.ext.magicdraw.mdprofiles.Stereotype;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import java.awt.*;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Collection of wizard panel implementations for the Specializer wizard.
 */
public class WizardPanels {

    private static final int PANEL_WIDTH = 500;
    private static final int PANEL_HEIGHT = 400;

    /**
     * Base class for wizard panels.
     */
    public static abstract class WizardPanel extends JPanel {
        protected final Project project;
        protected final SpecializerConfig config;

        public WizardPanel(Project project, SpecializerConfig config) {
            this.project = project;
            this.config = config;
            setLayout(new BorderLayout(10, 10));
            setBorder(new EmptyBorder(15, 15, 15, 15));
            setPreferredSize(new Dimension(PANEL_WIDTH, PANEL_HEIGHT));
        }

        /**
         * Called when the panel is shown.
         */
        public void onShow() {
            // Override in subclasses
        }

        /**
         * Saves the panel state to the config.
         */
        public abstract void saveToConfig();

        /**
         * Validates the panel state.
         *
         * @return error message if invalid, null if valid
         */
        public abstract String validateInput();

        /**
         * Gets the panel title.
         */
        public abstract String getTitle();
    }

    /**
     * Step 1: Source package selection and recursion option.
     */
    public static class SourcePackagePanel extends WizardPanel {
        private final DefaultListModel<Package> packageListModel;
        private final JList<Package> packageList;
        private final JCheckBox recursiveCheckbox;
        private final JTree packageTree;

        public SourcePackagePanel(Project project, SpecializerConfig config, List<Package> initialPackages) {
            super(project, config);

            JPanel mainPanel = new JPanel(new BorderLayout(10, 10));

            // Left side: Package tree for selection
            DefaultMutableTreeNode root = buildPackageTree(project.getPrimaryModel());
            DefaultTreeModel treeModel = new DefaultTreeModel(root);
            packageTree = new JTree(treeModel);
            packageTree.setRootVisible(true);
            packageTree.setCellRenderer(new PackageTreeCellRenderer());

            JScrollPane treeScroll = new JScrollPane(packageTree);
            treeScroll.setBorder(new TitledBorder("Available Packages"));
            treeScroll.setPreferredSize(new Dimension(200, 200));

            // Right side: Selected packages list
            packageListModel = new DefaultListModel<>();
            for (Package pkg : initialPackages) {
                packageListModel.addElement(pkg);
            }
            packageList = new JList<>(packageListModel);
            packageList.setCellRenderer(new PackageListCellRenderer());
            packageList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);

            JScrollPane listScroll = new JScrollPane(packageList);
            listScroll.setBorder(new TitledBorder("Selected Source Packages"));
            listScroll.setPreferredSize(new Dimension(200, 200));

            // Center: Add/Remove buttons
            JPanel buttonPanel = new JPanel(new GridLayout(2, 1, 5, 5));
            JButton addButton = new JButton("Add >");
            addButton.addActionListener(e -> addSelectedPackage());
            JButton removeButton = new JButton("< Remove");
            removeButton.addActionListener(e -> removeSelectedPackage());
            buttonPanel.add(addButton);
            buttonPanel.add(removeButton);

            JPanel centerPanel = new JPanel(new BorderLayout());
            centerPanel.add(Box.createVerticalGlue(), BorderLayout.NORTH);
            centerPanel.add(buttonPanel, BorderLayout.CENTER);
            centerPanel.add(Box.createVerticalGlue(), BorderLayout.SOUTH);

            // Combine left, center, right
            JPanel selectionPanel = new JPanel(new BorderLayout(10, 10));
            selectionPanel.add(treeScroll, BorderLayout.WEST);
            selectionPanel.add(centerPanel, BorderLayout.CENTER);
            selectionPanel.add(listScroll, BorderLayout.EAST);

            // Options panel at bottom
            JPanel optionsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
            recursiveCheckbox = new JCheckBox("Include sub-packages (recursive)", config.isRecursive());
            optionsPanel.add(recursiveCheckbox);

            mainPanel.add(selectionPanel, BorderLayout.CENTER);
            mainPanel.add(optionsPanel, BorderLayout.SOUTH);

            add(createHeaderLabel("Select source packages containing classifiers to specialize:"), BorderLayout.NORTH);
            add(mainPanel, BorderLayout.CENTER);
        }

        private DefaultMutableTreeNode buildPackageTree(Package rootPkg) {
            DefaultMutableTreeNode node = new DefaultMutableTreeNode(new PackageWrapper(rootPkg));
            for (PackageableElement element : rootPkg.getPackagedElement()) {
                if (element instanceof Package) {
                    node.add(buildPackageTree((Package) element));
                }
            }
            return node;
        }

        private void addSelectedPackage() {
            TreePath path = packageTree.getSelectionPath();
            if (path != null) {
                DefaultMutableTreeNode node = (DefaultMutableTreeNode) path.getLastPathComponent();
                Object userObj = node.getUserObject();
                if (userObj instanceof PackageWrapper) {
                    Package pkg = ((PackageWrapper) userObj).pkg;
                    if (!listContainsPackage(packageListModel, pkg)) {
                        packageListModel.addElement(pkg);
                    }
                }
            }
        }

        private void removeSelectedPackage() {
            int[] selected = packageList.getSelectedIndices();
            for (int i = selected.length - 1; i >= 0; i--) {
                packageListModel.remove(selected[i]);
            }
        }

        private boolean listContainsPackage(DefaultListModel<Package> model, Package pkg) {
            for (int i = 0; i < model.getSize(); i++) {
                if (model.get(i).equals(pkg)) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public void saveToConfig() {
            List<Package> packages = new ArrayList<>();
            for (int i = 0; i < packageListModel.getSize(); i++) {
                packages.add(packageListModel.get(i));
            }
            config.setSourcePackages(packages);
            config.setRecursive(recursiveCheckbox.isSelected());
        }

        @Override
        public String validateInput() {
            if (packageListModel.isEmpty()) {
                return "At least one source package must be selected.";
            }
            return null;
        }

        @Override
        public String getTitle() {
            return "Source Packages";
        }
    }

    /**
     * Step 2: Target package selection and structure option.
     */
    public static class TargetPackagePanel extends WizardPanel {
        private Package selectedPackage;
        private final JTextField packageField;
        private final JComboBox<PackageStructure> structureCombo;
        private final JTree packageTree;
        private final DefaultTreeModel treeModel;

        public TargetPackagePanel(Project project, SpecializerConfig config) {
            super(project, config);

            // Initialize packageField first (needed by tree listener)
            packageField = new JTextField();
            packageField.setEditable(false);

            JPanel mainPanel = new JPanel(new BorderLayout(10, 10));

            // Package tree for selection
            DefaultMutableTreeNode root = buildPackageTree(project.getPrimaryModel());
            treeModel = new DefaultTreeModel(root);
            packageTree = new JTree(treeModel);
            packageTree.setRootVisible(true);
            packageTree.setCellRenderer(new PackageTreeCellRenderer());
            packageTree.addTreeSelectionListener(e -> {
                TreePath path = packageTree.getSelectionPath();
                if (path != null) {
                    DefaultMutableTreeNode node = (DefaultMutableTreeNode) path.getLastPathComponent();
                    Object userObj = node.getUserObject();
                    if (userObj instanceof PackageWrapper) {
                        selectedPackage = ((PackageWrapper) userObj).pkg;
                        packageField.setText(getQualifiedName(selectedPackage));
                    }
                }
            });

            JScrollPane treeScroll = new JScrollPane(packageTree);
            treeScroll.setBorder(new TitledBorder("Select Target Package"));
            treeScroll.setPreferredSize(new Dimension(450, 180));

            // Create new package button
            JPanel treeButtonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
            JButton createPackageButton = new JButton("Create New Package...");
            createPackageButton.addActionListener(e -> createNewPackage());
            treeButtonPanel.add(createPackageButton);

            JPanel treePanel = new JPanel(new BorderLayout());
            treePanel.add(treeScroll, BorderLayout.CENTER);
            treePanel.add(treeButtonPanel, BorderLayout.SOUTH);

            // Selected package display
            JPanel selectionPanel = new JPanel(new BorderLayout(5, 5));
            selectionPanel.add(new JLabel("Selected:"), BorderLayout.WEST);
            selectionPanel.add(packageField, BorderLayout.CENTER);

            // Package structure option
            JPanel optionsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
            optionsPanel.add(new JLabel("Package Structure:"));
            structureCombo = new JComboBox<>(PackageStructure.values());
            structureCombo.setSelectedItem(config.getPackageStructure());
            optionsPanel.add(structureCombo);

            JPanel bottomPanel = new JPanel(new BorderLayout(5, 10));
            bottomPanel.add(selectionPanel, BorderLayout.NORTH);
            bottomPanel.add(optionsPanel, BorderLayout.SOUTH);

            mainPanel.add(treePanel, BorderLayout.CENTER);
            mainPanel.add(bottomPanel, BorderLayout.SOUTH);

            add(createHeaderLabel("Select target package for specialized elements:"), BorderLayout.NORTH);
            add(mainPanel, BorderLayout.CENTER);

            // Initialize from config
            if (config.getTargetPackage() != null) {
                selectedPackage = config.getTargetPackage();
                packageField.setText(getQualifiedName(selectedPackage));
            }
        }

        private DefaultMutableTreeNode buildPackageTree(Package rootPkg) {
            DefaultMutableTreeNode node = new DefaultMutableTreeNode(new PackageWrapper(rootPkg));
            for (PackageableElement element : rootPkg.getPackagedElement()) {
                if (element instanceof Package) {
                    node.add(buildPackageTree((Package) element));
                }
            }
            return node;
        }

        private void createNewPackage() {
            TreePath path = packageTree.getSelectionPath();
            Package parentPackage;
            DefaultMutableTreeNode parentNode;

            if (path != null) {
                parentNode = (DefaultMutableTreeNode) path.getLastPathComponent();
                Object userObj = parentNode.getUserObject();
                if (userObj instanceof PackageWrapper) {
                    parentPackage = ((PackageWrapper) userObj).pkg;
                } else {
                    parentPackage = project.getPrimaryModel();
                    parentNode = (DefaultMutableTreeNode) treeModel.getRoot();
                }
            } else {
                parentPackage = project.getPrimaryModel();
                parentNode = (DefaultMutableTreeNode) treeModel.getRoot();
            }

            String name = JOptionPane.showInputDialog(this,
                    "Enter name for new package:",
                    "Create New Package",
                    JOptionPane.PLAIN_MESSAGE);

            if (name != null && !name.trim().isEmpty()) {
                try {
                    // Create package in model
                    com.nomagic.magicdraw.openapi.uml.SessionManager.getInstance().createSession(project, "Create Package");
                    Package newPackage = project.getElementsFactory().createPackageInstance();
                    newPackage.setName(name.trim());
                    com.nomagic.magicdraw.openapi.uml.ModelElementsManager.getInstance().addElement(newPackage, parentPackage);
                    com.nomagic.magicdraw.openapi.uml.SessionManager.getInstance().closeSession(project);

                    // Add to tree
                    DefaultMutableTreeNode newNode = new DefaultMutableTreeNode(new PackageWrapper(newPackage));
                    parentNode.add(newNode);
                    treeModel.reload(parentNode);

                    // Select the new package
                    TreePath newPath = new TreePath(newNode.getPath());
                    packageTree.setSelectionPath(newPath);
                    packageTree.scrollPathToVisible(newPath);
                    selectedPackage = newPackage;
                    packageField.setText(getQualifiedName(newPackage));

                } catch (Exception ex) {
                    com.nomagic.magicdraw.openapi.uml.SessionManager.getInstance().cancelSession(project);
                    JOptionPane.showMessageDialog(this,
                            "Failed to create package: " + ex.getMessage(),
                            "Error",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        }

        @Override
        public void saveToConfig() {
            config.setTargetPackage(selectedPackage);
            config.setPackageStructure((PackageStructure) structureCombo.getSelectedItem());
        }

        @Override
        public String validateInput() {
            if (selectedPackage == null) {
                return "A target package must be selected.";
            }
            return null;
        }

        @Override
        public String getTitle() {
            return "Target Package";
        }
    }

    /**
     * Step 3: Stereotype configuration.
     */
    public static class StereotypePanel extends WizardPanel {
        private final DefaultListModel<Stereotype> sourceFilterModel;
        private final DefaultListModel<Stereotype> targetStereotypesModel;
        private final JList<Stereotype> sourceFilterList;
        private final JList<Stereotype> targetStereotypesList;
        private final JComboBox<StereotypeWrapper> stereotypeCombo;

        public StereotypePanel(Project project, SpecializerConfig config) {
            super(project, config);

            JPanel mainPanel = new JPanel(new GridLayout(2, 1, 10, 10));

            // Build list of available stereotypes (sorted)
            List<Stereotype> availableStereotypes = collectAvailableStereotypes(project);

            // Source filter section
            JPanel sourcePanel = new JPanel(new BorderLayout(5, 5));
            sourcePanel.setBorder(new TitledBorder("Filter Source Elements by Stereotype (optional)"));

            sourceFilterModel = new DefaultListModel<>();
            List<Stereotype> sortedSourceFilter = new ArrayList<>(config.getSourceStereotypeFilter());
            sortedSourceFilter.sort(Comparator.comparing(s -> s.getName().toLowerCase()));
            for (Stereotype s : sortedSourceFilter) {
                sourceFilterModel.addElement(s);
            }
            sourceFilterList = new JList<>(sourceFilterModel);
            sourceFilterList.setCellRenderer(new StereotypeListCellRenderer());

            JPanel sourceButtonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
            stereotypeCombo = new JComboBox<>();
            stereotypeCombo.addItem(new StereotypeWrapper(null, "-- Select Stereotype --"));
            for (Stereotype s : availableStereotypes) {
                stereotypeCombo.addItem(new StereotypeWrapper(s, getStereotypeDisplayName(s)));
            }
            JButton addSourceFilter = new JButton("Add Stereotype");
            addSourceFilter.addActionListener(e -> addStereotypeSorted(sourceFilterModel, stereotypeCombo));
            JButton removeSourceFilter = new JButton("Remove");
            removeSourceFilter.addActionListener(e -> removeSelected(sourceFilterList, sourceFilterModel));
            sourceButtonPanel.add(stereotypeCombo);
            sourceButtonPanel.add(addSourceFilter);
            sourceButtonPanel.add(removeSourceFilter);

            sourcePanel.add(new JLabel("Only process elements with these stereotypes:"), BorderLayout.NORTH);
            sourcePanel.add(new JScrollPane(sourceFilterList), BorderLayout.CENTER);
            sourcePanel.add(sourceButtonPanel, BorderLayout.SOUTH);

            // Target stereotypes section
            JPanel targetPanel = new JPanel(new BorderLayout(5, 5));
            targetPanel.setBorder(new TitledBorder("Apply Stereotypes to Created Elements (optional)"));

            targetStereotypesModel = new DefaultListModel<>();
            List<Stereotype> sortedTargetStereotypes = new ArrayList<>(config.getTargetStereotypes());
            sortedTargetStereotypes.sort(Comparator.comparing(s -> s.getName().toLowerCase()));
            for (Stereotype s : sortedTargetStereotypes) {
                targetStereotypesModel.addElement(s);
            }
            targetStereotypesList = new JList<>(targetStereotypesModel);
            targetStereotypesList.setCellRenderer(new StereotypeListCellRenderer());

            JPanel targetButtonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
            JComboBox<StereotypeWrapper> targetCombo = new JComboBox<>();
            targetCombo.addItem(new StereotypeWrapper(null, "-- Select Stereotype --"));
            for (Stereotype s : availableStereotypes) {
                targetCombo.addItem(new StereotypeWrapper(s, getStereotypeDisplayName(s)));
            }
            JButton addTargetStereotype = new JButton("Add Stereotype");
            addTargetStereotype.addActionListener(e -> addStereotypeSorted(targetStereotypesModel, targetCombo));
            JButton removeTargetStereotype = new JButton("Remove");
            removeTargetStereotype.addActionListener(e -> removeSelected(targetStereotypesList, targetStereotypesModel));
            targetButtonPanel.add(targetCombo);
            targetButtonPanel.add(addTargetStereotype);
            targetButtonPanel.add(removeTargetStereotype);

            targetPanel.add(new JLabel("Apply these stereotypes to specialized elements:"), BorderLayout.NORTH);
            targetPanel.add(new JScrollPane(targetStereotypesList), BorderLayout.CENTER);
            targetPanel.add(targetButtonPanel, BorderLayout.SOUTH);

            mainPanel.add(sourcePanel);
            mainPanel.add(targetPanel);

            add(createHeaderLabel("Configure stereotype filtering and application:"), BorderLayout.NORTH);
            add(mainPanel, BorderLayout.CENTER);
        }

        private List<Stereotype> collectAvailableStereotypes(Project project) {
            List<Stereotype> stereotypes = new ArrayList<>();
            // Collect from all available stereotypes in the project
            Collection<Stereotype> allStereotypes = com.nomagic.uml2.ext.jmi.helpers.StereotypesHelper.getAllStereotypes(project);
            if (allStereotypes != null) {
                stereotypes.addAll(allStereotypes);
            }
            // Sort stereotypes alphabetically (case-insensitive)
            stereotypes.sort(Comparator.comparing(s -> s.getName().toLowerCase()));
            return stereotypes;
        }

        private void collectStereotypesFromProfile(Profile profile, List<Stereotype> stereotypes) {
            for (PackageableElement element : profile.getPackagedElement()) {
                if (element instanceof Stereotype) {
                    stereotypes.add((Stereotype) element);
                } else if (element instanceof Package) {
                    // Recurse into nested packages
                    collectStereotypesFromPackage((Package) element, stereotypes);
                }
            }
        }

        private void collectStereotypesFromPackage(Package pkg, List<Stereotype> stereotypes) {
            for (PackageableElement element : pkg.getPackagedElement()) {
                if (element instanceof Stereotype) {
                    stereotypes.add((Stereotype) element);
                } else if (element instanceof Package) {
                    collectStereotypesFromPackage((Package) element, stereotypes);
                }
            }
        }

        private String getStereotypeDisplayName(Stereotype stereotype) {
            Profile profile = getProfileForStereotype(stereotype);
            String profileName = profile != null ? profile.getName() : "?";
            return String.format("%s [%s]", stereotype.getName(), profileName);
        }

        private Profile getProfileForStereotype(Stereotype stereotype) {
            Element owner = stereotype.getOwner();
            while (owner != null) {
                if (owner instanceof Profile) {
                    return (Profile) owner;
                }
                owner = owner.getOwner();
            }
            return null;
        }

        private void addStereotypeSorted(DefaultListModel<Stereotype> model, JComboBox<StereotypeWrapper> combo) {
            StereotypeWrapper selected = (StereotypeWrapper) combo.getSelectedItem();
            if (selected != null && selected.stereotype != null) {
                if (!listContains(model, selected.stereotype)) {
                    // Insert in sorted position (case-insensitive)
                    String newName = selected.stereotype.getName().toLowerCase();
                    int insertIndex = 0;
                    for (int i = 0; i < model.getSize(); i++) {
                        String existingName = model.get(i).getName().toLowerCase();
                        if (newName.compareTo(existingName) > 0) {
                            insertIndex = i + 1;
                        } else {
                            break;
                        }
                    }
                    model.add(insertIndex, selected.stereotype);
                }
            }
        }

        private boolean listContains(DefaultListModel<Stereotype> model, Stereotype stereotype) {
            for (int i = 0; i < model.getSize(); i++) {
                if (model.get(i).equals(stereotype)) {
                    return true;
                }
            }
            return false;
        }

        private void removeSelected(JList<Stereotype> list, DefaultListModel<Stereotype> model) {
            int[] selected = list.getSelectedIndices();
            for (int i = selected.length - 1; i >= 0; i--) {
                model.remove(selected[i]);
            }
        }

        @Override
        public void saveToConfig() {
            Set<Stereotype> sourceFilter = new HashSet<>();
            for (int i = 0; i < sourceFilterModel.getSize(); i++) {
                sourceFilter.add(sourceFilterModel.get(i));
            }
            config.setSourceStereotypeFilter(sourceFilter);

            Set<Stereotype> targetStereotypes = new HashSet<>();
            for (int i = 0; i < targetStereotypesModel.getSize(); i++) {
                targetStereotypes.add(targetStereotypesModel.get(i));
            }
            config.setTargetStereotypes(targetStereotypes);
        }

        @Override
        public String validateInput() {
            return null; // Stereotypes are optional
        }

        @Override
        public String getTitle() {
            return "Stereotypes";
        }
    }

    /**
     * Step 4: Relationship configuration.
     */
    public static class RelationshipPanel extends WizardPanel {
        private final JComboBox<RelationshipType> typeCombo;
        private final JComboBox<RelationshipDirection> directionCombo;

        public RelationshipPanel(Project project, SpecializerConfig config) {
            super(project, config);

            JPanel mainPanel = new JPanel(new GridBagLayout());
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(10, 5, 10, 5);
            gbc.anchor = GridBagConstraints.WEST;

            // Relationship type (only Generalization for now)
            gbc.gridx = 0;
            gbc.gridy = 0;
            mainPanel.add(new JLabel("Relationship Type:"), gbc);

            gbc.gridx = 1;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.weightx = 1.0;
            typeCombo = new JComboBox<>(new RelationshipType[]{RelationshipType.GENERALIZATION});
            typeCombo.setSelectedItem(config.getRelationshipType());
            mainPanel.add(typeCombo, gbc);

            // Relationship direction
            gbc.gridx = 0;
            gbc.gridy = 1;
            gbc.fill = GridBagConstraints.NONE;
            gbc.weightx = 0;
            mainPanel.add(new JLabel("Relationship Direction:"), gbc);

            gbc.gridx = 1;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.weightx = 1.0;
            directionCombo = new JComboBox<>(RelationshipDirection.values());
            directionCombo.setSelectedItem(config.getRelationshipDirection());
            mainPanel.add(directionCombo, gbc);

            // Description panel
            gbc.gridx = 0;
            gbc.gridy = 2;
            gbc.gridwidth = 2;
            gbc.fill = GridBagConstraints.BOTH;
            gbc.weighty = 1.0;

            JTextArea descriptionArea = new JTextArea();
            descriptionArea.setEditable(false);
            descriptionArea.setLineWrap(true);
            descriptionArea.setWrapStyleWord(true);
            descriptionArea.setBackground(mainPanel.getBackground());
            descriptionArea.setText(
                    "Relationship Type:\n\n" +
                    "- Generalization: Creates an inheritance relationship (specialized element extends source)\n\n\n" +
                    "Relationship Direction:\n\n" +
                    "- Target specializes Source (default): The created element inherits from the source element\n\n" +
                    "- Source specializes Target: The source element inherits from the created element"
            );
            mainPanel.add(new JScrollPane(descriptionArea), gbc);

            add(createHeaderLabel("Configure the relationship between source and specialized elements:"), BorderLayout.NORTH);
            add(mainPanel, BorderLayout.CENTER);
        }

        @Override
        public void saveToConfig() {
            config.setRelationshipType((RelationshipType) typeCombo.getSelectedItem());
            config.setRelationshipDirection((RelationshipDirection) directionCombo.getSelectedItem());
        }

        @Override
        public String validateInput() {
            return null; // Always valid
        }

        @Override
        public String getTitle() {
            return "Relationship";
        }
    }

    /**
     * Step 5: Sync mode configuration.
     */
    public static class SyncModePanel extends WizardPanel {
        private final JComboBox<SyncMode> syncModeCombo;

        public SyncModePanel(Project project, SpecializerConfig config) {
            super(project, config);

            JPanel mainPanel = new JPanel(new GridBagLayout());
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(10, 5, 10, 5);
            gbc.anchor = GridBagConstraints.WEST;

            // Sync mode selection
            gbc.gridx = 0;
            gbc.gridy = 0;
            mainPanel.add(new JLabel("When target package is not empty:"), gbc);

            gbc.gridx = 1;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.weightx = 1.0;
            syncModeCombo = new JComboBox<>(SyncMode.values());
            syncModeCombo.setSelectedItem(config.getSyncMode());
            mainPanel.add(syncModeCombo, gbc);

            // Description panel
            gbc.gridx = 0;
            gbc.gridy = 1;
            gbc.gridwidth = 2;
            gbc.fill = GridBagConstraints.BOTH;
            gbc.weighty = 1.0;

            JTextArea descriptionArea = new JTextArea();
            descriptionArea.setEditable(false);
            descriptionArea.setLineWrap(true);
            descriptionArea.setWrapStyleWord(true);
            descriptionArea.setBackground(mainPanel.getBackground());
            descriptionArea.setText(
                    "Sync Mode Options:\n\n" +
                    "- Sync (default): Make minimum changes to reach the desired state. " +
                    "Existing elements that match will be kept, new elements will be added, " +
                    "and elements that no longer match the source will be removed.\n\n" +
                    "- Refresh: Additions only. New elements will be created, but no existing " +
                    "elements or relationships will be removed. Use this to add new specializations " +
                    "without affecting existing work.\n\n" +
                    "- Overwrite: Replace all existing elements. All elements in the target package " +
                    "will be deleted and recreated from scratch based on the current source."
            );
            mainPanel.add(new JScrollPane(descriptionArea), gbc);

            add(createHeaderLabel("Configure behavior when target package already contains elements:"), BorderLayout.NORTH);
            add(mainPanel, BorderLayout.CENTER);
        }

        @Override
        public void saveToConfig() {
            config.setSyncMode((SyncMode) syncModeCombo.getSelectedItem());
        }

        @Override
        public String validateInput() {
            return null; // Always valid
        }

        @Override
        public String getTitle() {
            return "Sync Mode";
        }
    }

    /**
     * Step 6: Preview and execute.
     */
    public static class PreviewPanel extends WizardPanel {
        private final JTable previewTable;
        private final PreviewTableModel tableModel;
        private final JLabel summaryLabel;
        private final SpecializerService service;

        public PreviewPanel(Project project, SpecializerConfig config) {
            super(project, config);
            this.service = new SpecializerService(project);

            JPanel mainPanel = new JPanel(new BorderLayout(10, 10));

            // Summary
            summaryLabel = new JLabel();
            mainPanel.add(summaryLabel, BorderLayout.NORTH);

            // Preview table
            tableModel = new PreviewTableModel();
            previewTable = new JTable(tableModel);
            previewTable.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
            previewTable.getColumnModel().getColumn(0).setPreferredWidth(200);
            previewTable.getColumnModel().getColumn(1).setPreferredWidth(150);
            previewTable.getColumnModel().getColumn(2).setPreferredWidth(150);

            JScrollPane scrollPane = new JScrollPane(previewTable);
            scrollPane.setBorder(new TitledBorder("Elements to be Created"));
            mainPanel.add(scrollPane, BorderLayout.CENTER);

            add(createHeaderLabel("Review the specializations to be created:"), BorderLayout.NORTH);
            add(mainPanel, BorderLayout.CENTER);
        }

        @Override
        public void onShow() {
            // Collect source classifiers based on config
            List<Classifier> classifiers = service.collectSourceClassifiers(config);
            config.setSourceClassifiers(classifiers);

            // Update table
            tableModel.setClassifiers(classifiers, config);

            // Update summary
            int count = classifiers.size();
            String packageInfo = config.getTargetPackage() != null ? config.getTargetPackage().getName() : "?";
            summaryLabel.setText(String.format(
                    "<html><b>%d</b> specialization(s) will be created in <b>%s</b></html>",
                    count, packageInfo
            ));
        }

        @Override
        public void saveToConfig() {
            // Config is already updated in onShow
        }

        @Override
        public String validateInput() {
            if (config.getSourceClassifiers().isEmpty()) {
                return "No classifiers found to specialize. Check your source packages and filter settings.";
            }
            return null;
        }

        @Override
        public String getTitle() {
            return "Preview";
        }
    }

    // ===== Helper components =====

    private static JLabel createHeaderLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 14f));
        label.setBorder(new EmptyBorder(0, 0, 10, 0));
        return label;
    }

    private static String getQualifiedName(Element element) {
        if (element == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        Element current = element;
        while (current != null && current.getOwner() != null) {
            if (sb.length() > 0) {
                sb.insert(0, "::");
            }
            if (current instanceof NamedElement) {
                sb.insert(0, ((NamedElement) current).getName());
            }
            current = current.getOwner();
        }
        return sb.toString();
    }

    /**
     * Wrapper for Package in tree nodes.
     */
    private static class PackageWrapper {
        final Package pkg;

        PackageWrapper(Package pkg) {
            this.pkg = pkg;
        }

        @Override
        public String toString() {
            return pkg.getName();
        }
    }

    /**
     * Tree cell renderer for Package elements with UML package icon.
     */
    private static class PackageTreeCellRenderer extends javax.swing.tree.DefaultTreeCellRenderer {
        private static final Icon PACKAGE_ICON = createPackageIcon();

        private static Icon createPackageIcon() {
            // Create a simple UML-style package icon
            return new Icon() {
                @Override
                public void paintIcon(Component c, Graphics g, int x, int y) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                    // Package tab
                    g2.setColor(new Color(255, 220, 100));
                    g2.fillRect(x, y, 6, 4);
                    g2.setColor(Color.DARK_GRAY);
                    g2.drawRect(x, y, 6, 4);

                    // Package body
                    g2.setColor(new Color(255, 220, 100));
                    g2.fillRect(x, y + 4, 14, 10);
                    g2.setColor(Color.DARK_GRAY);
                    g2.drawRect(x, y + 4, 14, 10);

                    g2.dispose();
                }

                @Override
                public int getIconWidth() {
                    return 16;
                }

                @Override
                public int getIconHeight() {
                    return 16;
                }
            };
        }

        @Override
        public Component getTreeCellRendererComponent(JTree tree, Object value, boolean sel, boolean expanded,
                                                       boolean leaf, int row, boolean hasFocus) {
            super.getTreeCellRendererComponent(tree, value, sel, expanded, leaf, row, hasFocus);
            setIcon(PACKAGE_ICON);
            return this;
        }
    }

    /**
     * Wrapper for Stereotype in combo box.
     */
    private static class StereotypeWrapper {
        final Stereotype stereotype;
        final String displayName;

        StereotypeWrapper(Stereotype stereotype, String displayName) {
            this.stereotype = stereotype;
            this.displayName = displayName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    /**
     * List cell renderer for Package elements.
     */
    private static class PackageListCellRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                       boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            if (value instanceof Package) {
                setText(getQualifiedName((Package) value));
            }
            return this;
        }
    }

    /**
     * List cell renderer for Stereotype elements.
     */
    private static class StereotypeListCellRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                       boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            if (value instanceof Stereotype) {
                Stereotype stereotype = (Stereotype) value;
                Profile profile = getProfileForStereotype(stereotype);
                String profileName = profile != null ? profile.getName() : "?";
                setText(String.format("%s [%s]", stereotype.getName(), profileName));
            }
            return this;
        }

        private Profile getProfileForStereotype(Stereotype stereotype) {
            Element owner = stereotype.getOwner();
            while (owner != null) {
                if (owner instanceof Profile) {
                    return (Profile) owner;
                }
                owner = owner.getOwner();
            }
            return null;
        }
    }

    /**
     * Table model for preview of elements to be created.
     */
    private static class PreviewTableModel extends AbstractTableModel {
        private static final String[] COLUMNS = {"Source Element", "Type", "Target Package"};
        private final List<Object[]> data = new ArrayList<>();

        public void setClassifiers(List<Classifier> classifiers, SpecializerConfig config) {
            data.clear();
            for (Classifier classifier : classifiers) {
                String name = classifier.getName();
                String type = classifier.getClass().getSimpleName().replace("Impl", "");
                String targetPkg;
                if (config.getPackageStructure() == PackageStructure.PRESERVE) {
                    Element owner = classifier.getOwner();
                    if (owner instanceof Package) {
                        targetPkg = config.getTargetPackage().getName() + "::" + ((Package) owner).getName();
                    } else {
                        targetPkg = config.getTargetPackage().getName();
                    }
                } else {
                    targetPkg = config.getTargetPackage().getName();
                }
                data.add(new Object[]{name, type, targetPkg});
            }
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return data.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNS[column];
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            if (rowIndex < data.size()) {
                return data.get(rowIndex)[columnIndex];
            }
            return null;
        }
    }
}
