package gal.biblioteca;

/**
 * Punto de entrada que NON estende Application. Permite lanzar JavaFX desde
 * o classpath (jar executable / jpackage) sen configurar o module-path.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        if (args.length > 0 && "--check".equals(args[0])) {
            // Comprobación sen interface: abre a BD e sae (útil para probar o instalador)
            gal.biblioteca.db.Database.init(gal.biblioteca.db.Database.defaultPath());
            System.out.println("OK " + gal.biblioteca.db.Database.getPath());
            return;
        }
        App.main(args);
    }
}
