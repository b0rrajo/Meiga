package gal.biblioteca.ui;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.dao.ConfigDao;
import gal.biblioteca.db.Database;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Configuración da biblioteca, copias de seguridade e exportacións. */
public class UtilidadesView extends BorderPane implements Refrescable {

    private final ConfigDao config = new ConfigDao();
    private final TextField nome = new TextField();
    private final Spinner<Integer> dias = new Spinner<>(1, 365, 15);
    private final Spinner<Integer> max = new Spinner<>(1, 50, 3);
    private final Spinner<Integer> renov = new Spinner<>(0, 10, 1);
    private final javafx.scene.control.CheckBox escolar =
            new javafx.scene.control.CheckBox(tr("Módulo escolar (biblioteca dun centro educativo)"));
    private final Label ruta = new Label();
    private final Runnable alCambiarDatos;

    public UtilidadesView(Runnable alCambiarDatos) {
        this.alCambiarDatos = alCambiarDatos;
        dias.setEditable(true);
        max.setEditable(true);
        renov.setEditable(true);

        Formulario f = new Formulario();
        f.engadir(tr("Nome da biblioteca"), nome);
        f.engadir(tr("Días de empréstimo"), dias);
        f.engadir(tr("Máx. empréstimos por lector"), max);
        f.engadir(tr("Máx. renovacións"), renov);
        f.engadir(tr("Tipo de biblioteca"), escolar);
        Label axudaEscolar = new Label(tr("Activado: lectores con curso e grupo, tipos «Alumnado / Profesorado», cambio de curso e listaxe por curso.\nDesactivado: biblioteca pública ou doutro tipo. Os datos de curso e grupo xa gardados non se borran."));
        axudaEscolar.setWrapText(true);
        axudaEscolar.getStyleClass().add("axuda");
        f.engadir("", axudaEscolar);
        Button gardar = Ui.boton(tr("Gardar configuración"), Iconas.GARDAR, this::gardar);
        gardar.getStyleClass().add("primario");
        f.engadir("", gardar);
        TitledPane pConf = new TitledPane(tr("Configuración"), f);
        pConf.setCollapsible(false);

        Button copia = Ui.boton(tr("Facer copia de seguridade…"), Iconas.COPIA, this::copia);
        Button restaurar = Ui.boton(tr("Restaurar copia…"), Iconas.IMPORTAR, this::restaurar);
        ruta.setWrapText(true);
        VBox bk = new VBox(8, new Label(tr("Base de datos en uso:")), ruta, new HBox(8, copia, restaurar),
                new Label(tr("Recoméndase facer unha copia periódica nun pendrive ou unidade de rede.")));
        bk.setPadding(new Insets(12));
        TitledPane pBk = new TitledPane(tr("Copias de seguridade"), bk);
        pBk.setCollapsible(false);

        Button expCat = Ui.boton(tr("Exportar catálogo…"), Iconas.EXPORTAR, CatalogoIOUi::exportar);
        Button impCat = Ui.boton(tr("Importar catálogo…"), Iconas.IMPORTAR, () -> CatalogoIOUi.importar(() -> { }));
        Label axudaIO = new Label(tr("Formatos: CSV (Excel/LibreOffice, unha fila por exemplar) e MARCXML (MARC21, para intercambiar con outros programas de biblioteca como Koha)."));
        axudaIO.setWrapText(true);
        axudaIO.getStyleClass().add("axuda");
        VBox ex = new VBox(8, new HBox(8, impCat, expCat), axudaIO);
        ex.setPadding(new Insets(12));
        TitledPane pEx = new TitledPane(tr("Importación e exportación do catálogo"), ex);
        pEx.setCollapsible(false);

        VBox todo = new VBox(12, pConf, pBk, pEx);
        todo.setPadding(new Insets(12));
        todo.setMaxWidth(720);
        setCenter(new javafx.scene.control.ScrollPane(todo));
    }

    @Override
    public void refrescar() {
        Ui.safe(() -> {
            nome.setText(config.nomeBiblioteca());
            dias.getValueFactory().setValue(config.diasEmprestimo());
            max.getValueFactory().setValue(config.maxEmprestimos());
            renov.getValueFactory().setValue(config.maxRenovacions());
            escolar.setSelected(config.moduloEscolar());
            ruta.setText(String.valueOf(Database.getPath()));
        });
    }

    private void gardar() {
        dias.commitValue();
        max.commitValue();
        renov.commitValue();
        config.set(ConfigDao.NOME_BIBLIOTECA, nome.getText().trim());
        config.set(ConfigDao.DIAS_EMPRESTIMO, String.valueOf(dias.getValue()));
        config.set(ConfigDao.MAX_EMPRESTIMOS, String.valueOf(max.getValue()));
        config.set(ConfigDao.MAX_RENOVACIONS, String.valueOf(renov.getValue()));
        config.setModuloEscolar(escolar.isSelected());
        alCambiarDatos.run();
        Ui.info(tr("Configuración gardada."));
    }

    private void copia() {
        FileChooser fc = new FileChooser();
        fc.setTitle(tr("Gardar copia de seguridade"));
        fc.setInitialFileName("biblioteca_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm"))
                + ".db");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(tr("Base de datos SQLite"), "*.db"));
        File f = fc.showSaveDialog(Ui.owner());
        if (f != null) {
            Database.backup(f.toPath());
            Ui.info(tr("Copia gardada en:\n{0}", f.getAbsolutePath()));
        }
    }

    private void restaurar() {
        if (!Ui.confirmar(tr("Restaurar unha copia substituirá TODOS os datos actuais.\n(Gardarase unha copia dos datos actuais xunto á base de datos.)\n\nContinuar?"))) {
            return;
        }
        FileChooser fc = new FileChooser();
        fc.setTitle(tr("Restaurar copia de seguridade"));
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(tr("Base de datos SQLite"), "*.db"));
        File f = fc.showOpenDialog(Ui.owner());
        if (f != null) {
            Database.restore(f.toPath());
            alCambiarDatos.run();
            refrescar();
            Ui.info(tr("Copia restaurada correctamente."));
        }
    }

}
