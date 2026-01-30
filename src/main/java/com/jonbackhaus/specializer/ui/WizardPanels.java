package com.jonbackhaus.specializer.ui;

import com.jonbackhaus.specializer.model.SpecializerConfig;
import com.jonbackhaus.specializer.model.SpecializerConfig.PackageStructure;
import com.jonbackhaus.specializer.model.SpecializerConfig.RelationshipDirection;
import com.jonbackhaus.specializer.model.SpecializerConfig.RelationshipType;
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

        public SourcePackagePanel(Project project, SpecializerConfig config, List<Package> initialPackages) {
            super(project, config);

            JPanel mainPanel = new JPanel(new BorderLayout(10, 10));

            // Package list (read-only display of selected packages)
            packageListModel = new DefaultListModel<>();
            for (Package pkg : initialPackages) {
                packageListModel.addElement(pkg);
            }
            packageList = new JList<>(packageListModel);
            packageList.setCellRenderer(new PackageListCellRenderer());
            packageList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);

            JScrollPane scrollPane = new JScrollPane(packageList);
            scrollPane.setBorder(new TitledBorder("Source Packages (from browser selection)"));

            JPanel listPanel = new JPanel(new BorderLayout());
            listPanel.add(scrollPane, BorderLayout.CENTER);

            // Info label
            JLabel infoLabel = new JLabel("<html><i>Select packages in the browser before opening this wizard to change source packages.</i></html>");
            infoLabel.setForeground(Color.GRAY);
            listPanel.add(infoLabel, BorderLayout.SOUTH);

            // Options
            JPanel optionsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
            recursiveCheckbox = new JCheckBox("Include sub-packages (recursive)", config.isRecursive());
            optionsPanel.add(recursiveCheckbox);

            mainPanel.add(listPanel, BorderLayout.CENTER);
            mainPanel.add(optionsPanel, BorderLayout.SOUTH);

            add(createHeaderLabel("Source packages containing classifiers to specialize:"), BorderLayout.NORTH);
            add(mainPanel, BorderLayout.CENTER);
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
            treeScroll.setPreferredSize(new Dimension(450, 200));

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

            mainPanel.add(treeScroll, BorderLayout.CENTER);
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

            // Build list of available stereotypes
            List<Stereotype> availableStereotypes = collectAvailableStereotypes(project);

            // Source filter section
            JPanel sourcePanel = new JPanel(new BorderLayout(5, 5));
            sourcePanel.setBorder(new TitledBorder("Filter Source Elements by Stereotype (optional)"));

            sourceFilterModel = new DefaultListModel<>();
            for (Stereotype s : config.getSourceStereotypeFilter()) {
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
            JButton addSourceFilter = new JButton("Add to Filter");
            addSourceFilter.addActionListener(e -> addStereotype(sourceFilterModel, stereotypeCombo));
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
            for (Stereotype s : config.getTargetStereotypes()) {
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
            JButton addTargetStereotype = new JButton("Add to Apply");
            addTargetStereotype.addActionListener(e -> addStereotype(targetStereotypesModel, targetCombo));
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

        private void addStereotype(DefaultListModel<Stereotype> model, JComboBox<StereotypeWrapper> combo) {
            StereotypeWrapper selected = (StereotypeWrapper) combo.getSelectedItem();
            if (selected != null && selected.stereotype != null) {
                if (!listContains(model, selected.stereotype)) {
                    model.addElement(selected.stereotype);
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
     * Step 5: Preview and execute.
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
