package gal.biblioteca.ui;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.dao.FondoDao;
import gal.biblioteca.model.Exemplar;
import gal.biblioteca.ui.impresion.Fichas;
import gal.biblioteca.ui.impresion.Impresion;
import gal.biblioteca.ui.impresion.Paxinas;
import gal.biblioteca.model.Fondo;
import javafx.collections.FXCollections;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

/** Consulta do catálogo (OPAC): busca por campo e tipo de busca, con ficha detallada. */
public class OpacView extends BorderPane implements Refrescable {

    private final FondoDao dao = new FondoDao();
    private final ComboBox<FondoDao.Campo> campo = new ComboBox<>();
    private final ComboBox<FondoDao.Modo> modo = new ComboBox<>();
    private final TextField texto = new TextField();
    private final TableView<Fondo> resultados = new TableView<>();
    private final TextArea ficha = new TextArea();
    private final Label contador = new Label();

    public OpacView() {
        campo.getItems().addAll(FondoDao.Campo.values());
        campo.setValue(FondoDao.Campo.CALQUERA);
        modo.getItems().addAll(FondoDao.Modo.values());
        modo.setValue(FondoDao.Modo.PALABRAS);
        texto.setPromptText(tr("Termos de busca"));
        texto.setOnAction(e -> buscar());
        HBox.setHgrow(texto, Priority.ALWAYS);
        Button buscar = Ui.boton(tr("Buscar"), Iconas.CONSULTA, this::buscar);
        buscar.getStyleClass().add("primario");
        Button limpar = Ui.boton(tr("Limpar"), Iconas.ELIMINAR, () -> {
            texto.clear();
            resultados.getItems().clear();
            ficha.clear();
            contador.setText("");
        });

        resultados.getColumns().add(Ui.col(tr("Título"), Fondo::titulo, 300));
        resultados.getColumns().add(Ui.col(tr("Autor"), Fondo::autor, 180));
        resultados.getColumns().add(Ui.col(tr("Ano"), Fondo::ano, 60));
        resultados.getColumns().add(Ui.col(tr("Materias"), Fondo::materia, 180));
        resultados.getColumns().add(Ui.col(tr("Dispoñibles"), (Fondo f) -> tr("{0} de {1}", f.numDisponibles(), f.numExemplares()), 90));
        resultados.setPlaceholder(new Label(tr("Introduza un termo e prema Buscar.")));
        resultados.getSelectionModel().selectedItemProperty().addListener((o, a, f) -> amosarFicha(f));

        ficha.setEditable(false);
        ficha.setWrapText(true);
        ficha.getStyleClass().add("ficha");

        VBox esquerda = new VBox(resultados, Ui.barra(contador));
        VBox.setVgrow(resultados, Priority.ALWAYS);
        SplitPane split = new SplitPane(esquerda, ficha);
        split.setDividerPositions(0.62);

        var imprimir = Ui.menu(tr("Imprimir"), Iconas.IMPRIMIR,
                Ui.item(tr("Ficha da obra seleccionada…"), () -> imprimirFichas(
                        resultados.getSelectionModel().getSelectedItems().stream().toList())),
                Ui.item(tr("Fichas de todos os resultados…"), () -> imprimirFichas(resultados.getItems())),
                Ui.item(tr("Listaxe de resultados…"), this::imprimirListaxe));
        resultados.getSelectionModel().setSelectionMode(javafx.scene.control.SelectionMode.MULTIPLE);
        setTop(Ui.barra(new Label(tr("Buscar en")), campo, modo, texto, buscar, limpar, imprimir));
        setCenter(split);
    }

    @Override
    public void refrescar() {
        texto.requestFocus();
    }

    private void buscar() {
        Ui.safe(() -> {
            List<Fondo> l = dao.buscar(campo.getValue(), modo.getValue(), texto.getText());
            resultados.setItems(FXCollections.observableArrayList(l));
            contador.setText(tr("{0} resultados", l.size()));
            if (!l.isEmpty()) {
                resultados.getSelectionModel().selectFirst();
            } else {
                ficha.clear();
            }
        });
    }

    private void amosarFicha(Fondo f) {
        if (f == null) {
            ficha.clear();
            return;
        }
        ficha.setText(Fichas.texto(Fichas.fondo(f, dao.exemplares(f.id()))));
    }

    // -------------------------------------------------------------- impresión

    private void imprimirFichas(List<Fondo> lista) {
        if (lista.isEmpty()) {
            Ui.aviso(tr("Non hai resultados para imprimir."));
            return;
        }
        Impresion.vistaPrevia(tr("Fichas do catálogo"), Paxinas.fichas(tr("Fichas do catálogo"), Fichas.fondos(lista)));
    }

    private void imprimirListaxe() {
        List<Fondo> l = resultados.getItems();
        List<List<String>> filas = l.stream().map(f -> java.util.Arrays.asList(f.titulo(), f.autor(),
                f.ano() == null ? "" : f.ano().toString(), f.materia(),
                tr("{0} de {1}", f.numDisponibles(), f.numExemplares()))).toList();
        Impresion.vistaPrevia(tr("Resultados da busca"), Paxinas.taboa(tr("Resultados da busca"),
                tr("Busca: «{0}» en {1}", texto.getText(), campo.getValue()),
                List.of(tr("Título"), tr("Autor"), tr("Ano"), tr("Materias"), tr("Dispoñibles")), filas));
    }
}
