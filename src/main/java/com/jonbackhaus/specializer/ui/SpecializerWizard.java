package com.jonbackhaus.specializer.ui;

import com.jonbackhaus.specializer.model.SpecializerConfig;
import com.jonbackhaus.specializer.model.SpecializerService;
import com.jonbackhaus.specializer.model.SpecializerService.SpecializerResult;
import com.jonbackhaus.specializer.ui.WizardPanels.*;
import com.nomagic.magicdraw.core.Application;
import com.nomagic.magicdraw.core.Project;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.Package;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * Main wizard dialog for the Specializer plugin.
 * Provides a multi-step wizard for configuring and executing bulk element creation with Generalization relationships.
 */
public class SpecializerWizard extends JDialog {

    private static final Logger LOG = LoggerFactory.getLogger(SpecializerWizard.class);
    private static final String WIZARD_TITLE = "Specializer";

    private final Project project;
    private final SpecializerConfig config;
    private final List<WizardPanel> panels;
    private int currentStep;

    // UI components
    private final JPanel cardPanel;
    private final CardLayout cardLayout;
    private final JButton backButton;
    private final JButton nextButton;
    private final JButton cancelButton;
    private final JLabel stepLabel;
    private final JPanel stepIndicatorPanel;

    private boolean loadedFromSavedConfig = false;

    public SpecializerWizard(Project project, List<Package> initialPackages) {
        super((Frame) null, WIZARD_TITLE, true);
        this.project = project;
        this.panels = new ArrayList<>();

        // Check for saved configuration in the first source package
        SpecializerService service = new SpecializerService(project);
        SpecializerConfig loadedConfig = null;
        for (Package pkg : initialPackages) {
            loadedConfig = service.loadConfiguration(pkg);
            if (loadedConfig != null) {
                LOG.info("Found saved configuration in package: {}", pkg.getName());
                break;
            }
        }

        if (loadedConfig != null) {
            this.config = loadedConfig;
            this.loadedFromSavedConfig = true;
            // Jump to preview step (index 5)
            this.currentStep = 5;
        } else {
            this.config = new SpecializerConfig();
            this.config.setSourcePackages(initialPackages);
            this.currentStep = 0;
        }

        // Create panels (need to pass the config which may be loaded)
        panels.add(new SourcePackagePanel(project, config,
                loadedFromSavedConfig ? config.getSourcePackages() : initialPackages));
        panels.add(new TargetPackagePanel(project, config));
        panels.add(new StereotypePanel(project, config));
        panels.add(new RelationshipPanel(project, config));
        panels.add(new SyncModePanel(project, config));
        panels.add(new PreviewPanel(project, config));

        // Setup card layout for panels
        cardLayout = new CardLayout();
        cardPanel = new JPanel(cardLayout);
        for (int i = 0; i < panels.size(); i++) {
            cardPanel.add(panels.get(i), String.valueOf(i));
        }

        // Step indicator
        stepIndicatorPanel = createStepIndicatorPanel();
        stepLabel = new JLabel();

        // Navigation buttons
        backButton = new JButton("< Back");
        nextButton = new JButton("Next >");
        cancelButton = new JButton("Cancel");

        backButton.addActionListener(this::onBack);
        nextButton.addActionListener(this::onNext);
        cancelButton.addActionListener(e -> dispose());

        // Layout
        setLayout(new BorderLayout(10, 10));

        // Header with step indicator
        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setBorder(new EmptyBorder(10, 15, 5, 15));
        headerPanel.add(stepIndicatorPanel, BorderLayout.CENTER);
        headerPanel.add(stepLabel, BorderLayout.SOUTH);
        add(headerPanel, BorderLayout.NORTH);

        // Main content
        add(cardPanel, BorderLayout.CENTER);

        // Button panel
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonPanel.setBorder(new EmptyBorder(5, 15, 10, 15));
        buttonPanel.add(backButton);
        buttonPanel.add(nextButton);
        buttonPanel.add(Box.createHorizontalStrut(20));
        buttonPanel.add(cancelButton);
        add(buttonPanel, BorderLayout.SOUTH);

        // Show the correct step
        if (loadedFromSavedConfig) {
            cardLayout.show(cardPanel, String.valueOf(currentStep));
        }

        // Initialize state
        updateNavigationState();

        // Window settings
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        pack();
        setMinimumSize(new Dimension(550, 500));
        setLocationRelativeTo(getParent());

        // Show info if loaded from saved config
        if (loadedFromSavedConfig) {
            SwingUtilities.invokeLater(() -> {
                JOptionPane.showMessageDialog(this,
                        "Loaded saved configuration. Review the preview and click Finish to execute,\n" +
                        "or use Back to modify settings.",
                        "Configuration Loaded",
                        JOptionPane.INFORMATION_MESSAGE);
            });
        }
    }

    private JPanel createStepIndicatorPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 5));
        String[] steps = {"Source", "Target", "Stereotypes", "Relationship", "Sync", "Preview"};

        for (int i = 0; i < steps.length; i++) {
            JLabel label = new JLabel(String.format("%d. %s", i + 1, steps[i]));
            label.setName("step-" + i);
            panel.add(label);
            if (i < steps.length - 1) {
                panel.add(new JLabel(" > "));
            }
        }
        return panel;
    }

    private void updateNavigationState() {
        // Update back button
        backButton.setEnabled(currentStep > 0);

        // Update next/finish button
        boolean isLastStep = currentStep == panels.size() - 1;
        nextButton.setText(isLastStep ? "Finish" : "Next >");

        // Update step indicator
        for (Component comp : stepIndicatorPanel.getComponents()) {
            if (comp instanceof JLabel && comp.getName() != null && comp.getName().startsWith("step-")) {
                int stepIndex = Integer.parseInt(comp.getName().substring(5));
                JLabel label = (JLabel) comp;
                if (stepIndex == currentStep) {
                    label.setFont(label.getFont().deriveFont(Font.BOLD));
                    label.setForeground(new Color(0, 100, 200));
                } else if (stepIndex < currentStep) {
                    label.setFont(label.getFont().deriveFont(Font.PLAIN));
                    label.setForeground(new Color(100, 100, 100));
                } else {
                    label.setFont(label.getFont().deriveFont(Font.PLAIN));
                    label.setForeground(Color.GRAY);
                }
            }
        }

        // Update step label
        WizardPanel currentPanel = panels.get(currentStep);
        stepLabel.setText(String.format("Step %d of %d: %s",
                currentStep + 1, panels.size(), currentPanel.getTitle()));
        stepLabel.setFont(stepLabel.getFont().deriveFont(Font.BOLD, 12f));

        // Call onShow for current panel
        currentPanel.onShow();
    }

    private void onBack(ActionEvent e) {
        if (currentStep > 0) {
            panels.get(currentStep).saveToConfig();
            currentStep--;
            cardLayout.show(cardPanel, String.valueOf(currentStep));
            updateNavigationState();
        }
    }

    private void onNext(ActionEvent e) {
        WizardPanel currentPanel = panels.get(currentStep);

        // Save current panel state
        currentPanel.saveToConfig();

        // Validate current panel
        String error = currentPanel.validateInput();
        if (error != null) {
            JOptionPane.showMessageDialog(this, error, "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (currentStep < panels.size() - 1) {
            // Move to next step
            currentStep++;
            cardLayout.show(cardPanel, String.valueOf(currentStep));
            updateNavigationState();
        } else {
            // Execute on last step
            execute();
        }
    }

    private void execute() {
        // Final validation
        String error = config.validate();
        if (error != null) {
            JOptionPane.showMessageDialog(this, error, "Validation Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        if (config.getSourceClassifiers().isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "No classifiers found to specialize.",
                    "Nothing to Do",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        // Confirm execution
        int result = JOptionPane.showConfirmDialog(this,
                String.format("Create %d element(s) with Generalization relationships?", config.getSourceClassifiers().size()),
                "Confirm",
                JOptionPane.YES_NO_OPTION);

        if (result != JOptionPane.YES_OPTION) {
            return;
        }

        // Execute in a worker thread
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        nextButton.setEnabled(false);
        backButton.setEnabled(false);
        cancelButton.setEnabled(false);

        SwingWorker<SpecializerResult, Void> worker = new SwingWorker<SpecializerResult, Void>() {
            @Override
            protected SpecializerResult doInBackground() {
                SpecializerService service = new SpecializerService(project);
                SpecializerResult result = service.createSpecializations(config);

                // Save configuration to target package on success
                if (result.getCreated() > 0) {
                    service.saveConfiguration(config);
                }

                return result;
            }

            @Override
            protected void done() {
                setCursor(Cursor.getDefaultCursor());
                try {
                    SpecializerResult opResult = get();
                    showResult(opResult);
                } catch (Exception ex) {
                    LOG.error("Specializer operation failed", ex);
                    JOptionPane.showMessageDialog(SpecializerWizard.this,
                            "Operation failed: " + ex.getMessage(),
                            "Error",
                            JOptionPane.ERROR_MESSAGE);
                    nextButton.setEnabled(true);
                    backButton.setEnabled(true);
                    cancelButton.setEnabled(true);
                }
            }
        };
        worker.execute();
    }

    private void showResult(SpecializerResult result) {
        StringBuilder message = new StringBuilder();
        message.append("Operation complete:\n");
        message.append(String.format("  Created: %d\n", result.getCreated()));

        if (result.getSkipped() > 0) {
            message.append(String.format("  Unchanged: %d\n", result.getSkipped()));
        }

        if (result.getDeleted() > 0) {
            message.append(String.format("  Deleted: %d\n", result.getDeleted()));
        }

        if (result.getFailed() > 0) {
            message.append(String.format("  Failed: %d\n", result.getFailed()));
        }

        if (result.hasErrors()) {
            message.append("\nErrors:\n").append(result.getErrorMessage());
        }

        int messageType = result.isSuccess() ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE;
        JOptionPane.showMessageDialog(this, message.toString(), "Specializer Complete", messageType);

        if (result.isSuccess()) {
            dispose();
        } else {
            nextButton.setEnabled(true);
            backButton.setEnabled(true);
            cancelButton.setEnabled(true);
        }
    }
}
