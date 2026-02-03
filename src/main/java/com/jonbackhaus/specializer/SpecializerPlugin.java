package com.jonbackhaus.specializer;

import com.jonbackhaus.specializer.actions.SpecializerAction;
import com.nomagic.actions.ActionsCategory;
import com.nomagic.actions.ActionsManager;
import com.nomagic.magicdraw.actions.ActionsConfiguratorsManager;
import com.nomagic.magicdraw.actions.BrowserContextAMConfigurator;
import com.nomagic.magicdraw.actions.MDActionsCategory;
import com.nomagic.magicdraw.plugins.Plugin;
import com.nomagic.magicdraw.ui.browser.Node;
import com.nomagic.magicdraw.ui.browser.Tree;
import com.nomagic.uml2.ext.magicdraw.classes.mdkernel.Package;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * Main plugin entry point for the MagicDraw Specializer plugin.
 * Registers browser context menu actions for bulk creating elements with Generalization relationships.
 */
public class SpecializerPlugin extends Plugin {

    private static final Logger LOG = LoggerFactory.getLogger(SpecializerPlugin.class);
    private static final String PLUGIN_ID = "com.jonbackhaus.specializer";
    private static final String PLUGIN_NAME = "Model Tools";

    @Override
    public void init() {
        LOG.info("Initializing {} plugin", PLUGIN_NAME);
        registerBrowserContextAction();
        LOG.info("{} plugin initialized successfully", PLUGIN_NAME);
    }

    /**
     * Registers the Specialize action in the browser context menu.
     */
    private void registerBrowserContextAction() {
        ActionsConfiguratorsManager manager = ActionsConfiguratorsManager.getInstance();
        manager.addContainmentBrowserContextConfigurator(new BrowserConfigurator());
    }

    /**
     * Browser context menu configurator that adds the Specialize action.
     */
    private static class BrowserConfigurator implements BrowserContextAMConfigurator {
        @Override
        public void configure(ActionsManager actionsManager, Tree tree) {
            // Get selected packages from the tree
            List<Package> selectedPackages = getSelectedPackages(tree);

            if (!selectedPackages.isEmpty()) {
                // Create action with selected packages
                SpecializerAction action = new SpecializerAction();
                action.setSelectedPackages(selectedPackages);

                // Add to Refactor category if it exists, otherwise add directly
                ActionsCategory refactorCategory = actionsManager.getCategory("REFACTOR");
                if (refactorCategory != null) {
                    refactorCategory.addAction(action);
                } else {
                    // Create our own category
                    ActionsCategory category = new MDActionsCategory(PLUGIN_ID, PLUGIN_NAME);
                    category.setNested(true);
                    category.addAction(action);
                    actionsManager.addCategory(category);
                }
            }
        }

        @Override
        public int getPriority() {
            return BrowserContextAMConfigurator.MEDIUM_PRIORITY;
        }

        private List<Package> getSelectedPackages(Tree tree) {
            List<Package> packages = new ArrayList<>();
            if (tree == null) {
                return packages;
            }

            Node[] selectedNodes = tree.getSelectedNodes();
            if (selectedNodes == null) {
                return packages;
            }

            for (Node node : selectedNodes) {
                Object userObject = node.getUserObject();
                if (userObject instanceof Package) {
                    packages.add((Package) userObject);
                }
            }

            return packages;
        }
    }

    @Override
    public boolean close() {
        LOG.info("Closing {} plugin", PLUGIN_NAME);
        return true;
    }

    @Override
    public boolean isSupported() {
        return true;
    }
}
