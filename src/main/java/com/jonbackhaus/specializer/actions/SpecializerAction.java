package com.jonbackhaus.specializer.actions;

import com.jonbackhaus.specializer.ui.SpecializerWizard;
import com.nomagic.magicdraw.actions.MDAction;
import com.nomagic.magicdraw.core.Application;
import com.nomagic.magicdraw.core.Project;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.Element;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.Package;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Browser context menu action that opens the Specializer wizard.
 * Enabled only when one or more Packages are selected in the browser.
 */
public class SpecializerAction extends MDAction {

    private static final Logger LOG = LoggerFactory.getLogger(SpecializerAction.class);
    private static final String ACTION_ID = "com.jonbackhaus.specializer.action";
    private static final String ACTION_NAME = "Specialize...";

    private List<Package> selectedPackages = new ArrayList<>();

    public SpecializerAction() {
        super(ACTION_ID, ACTION_NAME, null, null);
    }

    /**
     * Set the selected packages from the browser configurator.
     */
    public void setSelectedPackages(List<Package> packages) {
        this.selectedPackages = packages != null ? packages : new ArrayList<>();
    }

    @Override
    public void actionPerformed(ActionEvent event) {
        Project project = Application.getInstance().getProject();
        if (project == null) {
            LOG.warn("No project is open");
            return;
        }

        if (selectedPackages.isEmpty()) {
            JOptionPane.showMessageDialog(
                    null,
                    "Please select one or more packages in the browser.",
                    "No Packages Selected",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        LOG.info("Opening Specializer wizard with {} selected package(s)", selectedPackages.size());
        SpecializerWizard wizard = new SpecializerWizard(project, selectedPackages);
        wizard.setVisible(true);
    }

    @Override
    public void updateState() {
        Project project = Application.getInstance().getProject();
        setEnabled(project != null && !selectedPackages.isEmpty());
    }
}
