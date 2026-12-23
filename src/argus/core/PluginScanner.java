package argus.core;

import org.osgi.framework.Bundle;
import org.osgi.framework.BundleContext;
import org.osgi.framework.BundleException;
import org.osgi.framework.FrameworkUtil;

import java.util.ArrayList;
import java.util.List;

public class PluginScanner {

    public static List<String> scanPlugins() {
        List<String> plugins = new ArrayList<>();

        BundleContext context = bundleContext();

        if (context != null) {
        	Bundle[] bundles = context.getBundles();

            for (Bundle bundle : bundles) {
                String name = bundle.getSymbolicName();
                String version = bundle.getVersion().toString();

                plugins.add(name + ":" + version);
            }
            for (String plugin : plugins) {
            System.out.println(plugin);
            }
        }
        if (plugins.isEmpty()) {
            System.err.println("[Argus] Não foi possível listar os plugins do Eclipse");
        }
        return plugins;
    }

    // O Eclipse só entrega o contexto a um plugin ATIVADO, e carregar as classes dele não o ativa.
    // Sem ativar, a lista vinha sempre vazia.
    private static BundleContext bundleContext() {
        Bundle current = FrameworkUtil.getBundle(PluginScanner.class);
        if (current == null) {
            return null;
        }
        if (current.getBundleContext() == null) {
            try {
                current.start(Bundle.START_TRANSIENT);
            } catch (BundleException e) {
                System.err.println("[Argus] Falha ao ativar o plugin: " + e.getMessage());
            }
        }
        return current.getBundleContext();
    }
}
