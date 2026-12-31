package gal.biblioteca.ui;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.io.CatalogoIO;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextArea;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;

/** Diálogos de importación e exportación do catálogo (CSV e MARCXML). */
public final class CatalogoIOUi {

    private static final FileChooser.ExtensionFilter CSV =
            new FileChooser.ExtensionFilter(tr("CSV – Excel / LibreOffice (*.csv)"), "*.csv", "*.txt");
    private static final FileChooser.ExtensionFilter MARCXML =
            new FileChooser.ExtensionFilter(tr("MARCXML – MARC21, compatible con Koha (*.xml)"), "*.xml", "*.marcxml");

    private CatalogoIOUi() {
    }

    public static void exportar() {
        FileChooser fc = new FileChooser();
        fc.setTitle(tr("Exportar catálogo"));
        fc.getExtensionFilters().addAll(CSV, MARCXML);
        fc.setSelectedExtensionFilter(CSV);
        fc.setInitialFileName("catalogo_" + LocalDate.now());
        File f = fc.showSaveDialog(Ui.owner());
        if (f == null) {
            return;
        }
        boolean marc = fc.getSelectedExtensionFilter() == MARCXML || f.getName().toLowerCase().endsWith(".xml");
        if (!f.getName().contains(".")) {
            f = new File(f.getParentFile(), f.getName() + (marc ? ".xml" : ".csv"));
        }
        try {
            CatalogoIO io = new CatalogoIO();
            if (marc) {
                int n = io.exportarMarcXml(f.toPath());
                Ui.info(tr("{0} rexistros bibliográficos exportados en MARCXML a:\n{1}", n, f.getAbsolutePath()));
            } else {
                int n = io.exportarCsv(f.toPath());
                Ui.info(tr("{0} filas (unha por exemplar) exportadas a:\n{1}", n, f.getAbsolutePath()));
            }
        } catch (IOException e) {
            Ui.aviso(tr("Non se puido gardar: {0}", e.getMessage()));
        }
    }

    /**
     * @param alRematar acción para recargar a vista despois de importar
     */
    public static void importar(Runnable alRematar) {
        FileChooser fc = new FileChooser();
        fc.setTitle(tr("Importar catálogo"));
        fc.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter(tr("CSV ou MARCXML"), "*.csv", "*.txt", "*.xml", "*.marcxml"),
                CSV, MARCXML);
        File f = fc.showOpenDialog(Ui.owner());
        if (f == null) {
            return;
        }
        boolean marc = f.getName().toLowerCase().matches(".*\\.(xml|marcxml)$");
        if (!Ui.confirmar(tr("Importar «{0}» ({1})?\n\n• As obras que xa existen (mesmo ISBN, ou mesmo título e autor) non se duplican:\n   só se lles engaden os exemplares novos.\n• Os exemplares cun número de rexistro que xa existe omítense.\n• Se falta o número de rexistro, xérase automaticamente.\n• A importación faise enteira ou non se fai: se hai un erro grave non se garda nada.\n\nRecoméndase facer antes unha copia de seguridade (Utilidades).", f.getName(), (marc ? "MARCXML" : "CSV")))) {
            return;
        }
        try {
            CatalogoIO io = new CatalogoIO();
            CatalogoIO.Resultado r = marc ? io.importarMarcXml(f.toPath()) : io.importarCsv(f.toPath());
            alRematar.run();
            amosarResultado(r);
        } catch (IOException e) {
            Ui.aviso(tr("Non se puido ler o ficheiro: {0}", e.getMessage()));
        }
    }

    private static void amosarResultado(CatalogoIO.Resultado r) {
        Alert a = new Alert(r.erros().isEmpty() ? Alert.AlertType.INFORMATION : Alert.AlertType.WARNING, "",
                Ui.aceptar());
        a.initOwner(Ui.owner());
        a.setTitle(tr("Importación rematada"));
        a.setHeaderText(tr("Importación rematada"));
        TextArea t = new TextArea(r.resumo());
        t.setEditable(false);
        t.setWrapText(true);
        t.setPrefRowCount(Math.min(18, 6 + r.erros().size()));
        a.getDialogPane().setContent(t);
        a.showAndWait();
    }
}
