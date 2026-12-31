package gal.biblioteca.ui;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.dao.FondoDao;
import gal.biblioteca.dao.LectorDao;
import gal.biblioteca.model.Exemplar;
import gal.biblioteca.model.Lector;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/** Diálogos de selección con busca para lectores e exemplares. */
public final class Selector {

    private Selector() {
    }

    public static Optional<Lector> lector(LectorDao dao) {
        TableView<Lector> t = new TableView<>();
        t.getColumns().add(Ui.col(tr("Nº"), Lector::numero, 70));
        t.getColumns().add(Ui.col(tr("Apelidos e nome"), Lector::nomeCompleto, 260));
        if (new gal.biblioteca.dao.ConfigDao().moduloEscolar()) {
            t.getColumns().add(Ui.col(tr("Curso"), Lector::cursoGrupo, 100));
        }
        t.getColumns().add(Ui.colNum(tr("Empr."), Lector::emprestimosActivos, 60));
        return amosar(tr("Seleccionar lector"), tr("Buscar por nome, apelidos ou número"), t,
                filtro -> dao.listar(filtro, false));
    }

    public static Optional<Exemplar> exemplarDisponible(FondoDao dao) {
        TableView<Exemplar> t = new TableView<>();
        t.getColumns().add(Ui.col(tr("Rexistro"), Exemplar::rexistro, 80));
        t.getColumns().add(Ui.col(tr("Título"), Exemplar::titulo, 300));
        t.getColumns().add(Ui.col(tr("Autor"), Exemplar::autor, 160));
        t.getColumns().add(Ui.col(tr("Signatura"), Exemplar::signatura, 110));
        return amosar(tr("Seleccionar exemplar dispoñible"), tr("Buscar por título, autor ou rexistro"), t,
                dao::exemplaresDisponibles);
    }

    private static <T> Optional<T> amosar(String titulo, String prompt, TableView<T> t,
                                          Function<String, List<T>> busca) {
        Dialog<T> d = new Dialog<>();
        d.setTitle(titulo);
        d.initOwner(Ui.owner());
        d.setResizable(true);
        TextField filtro = new TextField();
        filtro.setPromptText(prompt);
        Runnable cargar = () -> Ui.safe(() -> t.setItems(FXCollections.observableArrayList(busca.apply(filtro.getText()))));
        filtro.textProperty().addListener((o, a, n) -> cargar.run());
        t.setPrefSize(640, 400);
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        VBox box = new VBox(8, filtro, t);
        d.getDialogPane().setContent(box);
        ButtonType ok = new ButtonType(tr("Seleccionar"), ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(ok, Ui.cancelar());
        d.getDialogPane().lookupButton(ok).disableProperty().bind(t.getSelectionModel().selectedItemProperty().isNull());
        Ui.onActivate(t, item -> {
            d.setResult(item);
            d.close();
        });
        filtro.setOnAction(e -> {
            if (!t.getItems().isEmpty()) {
                t.getSelectionModel().selectFirst();
                t.requestFocus();
            }
        });
        d.setResultConverter(bt -> bt == ok ? t.getSelectionModel().getSelectedItem() : null);
        cargar.run();
        Platform.runLater(filtro::requestFocus);
        return d.showAndWait();
    }
}
