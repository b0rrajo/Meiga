package gal.biblioteca.ui;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.dao.ConfigDao;
import gal.biblioteca.dao.ReportDao;
import gal.biblioteca.util.Csv;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/** Listaxes e estatísticas, exportables a CSV (Excel / LibreOffice). */
public class ListaxesView extends BorderPane implements Refrescable {

    private final ReportDao dao = new ReportDao();
    private final ComboBox<ReportDao.Tipo> tipo = new ComboBox<>();
    private final DatePicker desde = new DatePicker();
    private final DatePicker ata = new DatePicker();
    private final TableView<List<String>> taboa = new TableView<>();
    private final Label contador = new Label();
    private final ConfigDao config = new ConfigDao();
    private ReportDao.Informe actual;
    private Boolean escolarActual;

    public ListaxesView() {
        tipo.setValue(ReportDao.Tipo.VENCIDOS);
        tipo.setOnAction(e -> refrescar());
        ata.setValue(LocalDate.now());
        desde.setOnAction(e -> refrescar());
        ata.setOnAction(e -> refrescar());
        desde.setPrefWidth(130);
        ata.setPrefWidth(130);

        Button exportar = Ui.boton(tr("Exportar CSV…"), Iconas.EXPORTAR, this::exportar);
        taboa.setPlaceholder(new Label(tr("Sen datos")));

        Button imprimir = Ui.boton(tr("Imprimir…"), Iconas.IMPRIMIR, this::imprimir);
        setTop(Ui.barra(new Label(tr("Listaxe:")), tipo, new Label(tr("Desde:")), desde, new Label(tr("Ata:")), ata,
                Ui.espazo(), imprimir, exportar));
        setCenter(taboa);
        setBottom(Ui.barra(contador, new Label(tr("  (As datas aplícanse aos informes de actividade.)"))));
    }

    @Override
    public void refrescar() {
        Ui.safe(() -> {
            boolean escolar = config.moduloEscolar();
            if (escolarActual == null || escolarActual != escolar) {
                aplicarModulo(escolar);
            }
            actual = dao.xerarTraducido(tipo.getValue(), desde.getValue(), ata.getValue(), escolar);
            taboa.getColumns().clear();
            for (int i = 0; i < actual.cabeceiras().size(); i++) {
                final int idx = i;
                TableColumn<List<String>, String> c = new TableColumn<>(actual.cabeceiras().get(i));
                c.setCellValueFactory(cd -> new ReadOnlyStringWrapper(
                        idx < cd.getValue().size() ? cd.getValue().get(idx) : ""));
                c.setPrefWidth(i == 0 ? 160 : 140);
                // Ordenar numericamente se a columna é numérica
                c.setComparator((a, b) -> {
                    try {
                        return Double.compare(Double.parseDouble(a), Double.parseDouble(b));
                    } catch (NumberFormatException e) {
                        return a.compareToIgnoreCase(b);
                    }
                });
                taboa.getColumns().add(c);
            }
            taboa.setItems(FXCollections.observableArrayList(actual.filas()));
            contador.setText(tr("{0} filas", actual.filas().size()));
        });
    }

    /**
     * Lista de informes e período por defecto: curso escolar (desde o 1 de setembro)
     * ou ano natural (desde o 1 de xaneiro) se non hai módulo escolar.
     */
    private void aplicarModulo(boolean escolar) {
        escolarActual = escolar;
        ReportDao.Tipo sel = tipo.getValue();
        var tipos = ReportDao.tipos(escolar);
        tipo.setOnAction(null);
        tipo.getItems().setAll(tipos);
        tipo.setValue(tipos.contains(sel) ? sel : ReportDao.Tipo.VENCIDOS);
        tipo.setOnAction(e -> refrescar());
        LocalDate hoxe = LocalDate.now();
        desde.setOnAction(null);
        if (escolar) {
            int anoInicio = hoxe.getMonthValue() >= 9 ? hoxe.getYear() : hoxe.getYear() - 1;
            desde.setValue(LocalDate.of(anoInicio, 9, 1));
        } else {
            desde.setValue(LocalDate.of(hoxe.getYear(), 1, 1));
        }
        desde.setOnAction(e -> refrescar());
    }

    private void imprimir() {
        if (actual == null) {
            return;
        }
        String periodo = tipo.getValue() == ReportDao.Tipo.ACTIVOS || tipo.getValue() == ReportDao.Tipo.VENCIDOS
                || tipo.getValue() == ReportDao.Tipo.POR_CDU ? ""
                : tr("Período: {0} – {1}", Ui.data(desde.getValue()), Ui.data(ata.getValue()));
        gal.biblioteca.ui.impresion.Impresion.vistaPrevia(actual.titulo(),
                gal.biblioteca.ui.impresion.Paxinas.taboa(actual.titulo(), periodo, actual.cabeceiras(),
                        actual.filas()),
                actual.cabeceiras().size() > 5 ? javafx.print.PageOrientation.LANDSCAPE
                        : javafx.print.PageOrientation.PORTRAIT);
    }

    private void exportar() {
        if (actual == null) {
            return;
        }
        FileChooser fc = new FileChooser();
        fc.setTitle(tr("Exportar listaxe"));
        fc.setInitialFileName(actual.titulo().replaceAll("[^\\p{L}\\p{N}]+", "_") + "_" + LocalDate.now() + ".csv");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV", "*.csv"));
        File f = fc.showSaveDialog(Ui.owner());
        if (f == null) {
            return;
        }
        try {
            Csv.escribir(f.toPath(), actual.cabeceiras(), actual.filas());
            Ui.info(tr("Listaxe exportada a:\n{0}", f.getAbsolutePath()));
        } catch (IOException e) {
            Ui.aviso(tr("Non se puido gardar: {0}", e.getMessage()));
        }
    }
}
