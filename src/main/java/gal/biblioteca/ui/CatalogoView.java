package gal.biblioteca.ui;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.dao.FondoDao;
import gal.biblioteca.model.Exemplar;
import gal.biblioteca.model.Fondo;
import gal.biblioteca.ui.impresion.Carnes;
import gal.biblioteca.ui.impresion.Fichas;
import gal.biblioteca.ui.impresion.Impresion;
import gal.biblioteca.ui.impresion.Paxinas;
import javafx.scene.control.SelectionMode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import gal.biblioteca.util.Texto;
import javafx.collections.FXCollections;
import javafx.geometry.Orientation;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

/** Catalogación: rexistros bibliográficos e os seus exemplares. */
public class CatalogoView extends BorderPane implements Refrescable {

    private final FondoDao dao = new FondoDao();
    private final TableView<Fondo> fondos = new TableView<>();
    private final TableView<Exemplar> exemplares = new TableView<>();
    private final TextField filtro;
    private final Label contador = new Label();
    private final Label tituloExemplares = Ui.titulo(tr("Exemplares"));

    public CatalogoView() {
        filtro = Ui.campoBusca(tr("Filtrar o catálogo (título, autor, materia, ISBN, CDU...)"), this::refrescar);

        fondos.getColumns().add(Ui.col(tr("Título"), Fondo::titulo, 320));
        fondos.getColumns().add(Ui.col(tr("Autor"), Fondo::autor, 200));
        fondos.getColumns().add(Ui.col(tr("Editorial"), Fondo::editorial, 140));
        fondos.getColumns().add(Ui.col(tr("Ano"), Fondo::ano, 60));
        fondos.getColumns().add(Ui.col(tr("CDU"), Fondo::cdu, 100));
        fondos.getColumns().add(Ui.col(tr("ISBN"), Fondo::isbn, 130));
        fondos.getColumns().add(Ui.col(tr("Tipo"), (Fondo f) -> tr(f.tipo()), 90));
        fondos.getColumns().add(Ui.colNum(tr("Exempl."), Fondo::numExemplares, 70));
        fondos.getColumns().add(Ui.colNum(tr("Disp."), Fondo::numDisponibles, 60));
        fondos.setPlaceholder(new Label(tr("Non hai rexistros. Prema «Novo rexistro» para catalogar unha obra.")));
        Ui.onActivate(fondos, f -> editarFondo());
        fondos.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> cargarExemplares());

        exemplares.getColumns().add(Ui.col(tr("Rexistro"), Exemplar::rexistro, 100));
        exemplares.getColumns().add(Ui.col(tr("Signatura"), Exemplar::signatura, 180));
        exemplares.getColumns().add(Ui.col(tr("Localización"), Exemplar::localizacion, 180));
        exemplares.getColumns().add(Ui.col(tr("Estado"), Exemplar::estado, 110));
        exemplares.setPlaceholder(new Label(tr("Seleccione un rexistro para ver os seus exemplares.")));
        exemplares.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(Exemplar e, boolean empty) {
                super.updateItem(e, empty);
                getStyleClass().removeAll("fila-baixa", "fila-prestado");
                if (!empty && e != null) {
                    if (e.baixa()) {
                        getStyleClass().add("fila-baixa");
                    } else if (e.prestado()) {
                        getStyleClass().add("fila-prestado");
                    }
                }
            }
        });

        Button novo = Ui.boton(tr("Novo rexistro"), Iconas.ENGADIR, this::novoFondo);
        novo.getStyleClass().add("primario");
        Button editar = Ui.boton(tr("Editar"), Iconas.EDITAR, this::editarFondo);
        Button eliminar = Ui.boton(tr("Eliminar"), Iconas.ELIMINAR, this::eliminarFondo);
        editar.disableProperty().bind(fondos.getSelectionModel().selectedItemProperty().isNull());
        eliminar.disableProperty().bind(fondos.getSelectionModel().selectedItemProperty().isNull());

        Button engEx = Ui.boton(tr("Engadir exemplar"), Iconas.ENGADIR, this::engadirExemplar);
        Button edEx = Ui.boton(tr("Editar exemplar"), Iconas.EDITAR, this::editarExemplar);
        Button baixaEx = Ui.boton(tr("Baixa / Alta"), Iconas.RENOVAR, this::alternarBaixa);
        Button elEx = Ui.boton(tr("Eliminar exemplar"), Iconas.ELIMINAR, this::eliminarExemplar);
        engEx.disableProperty().bind(fondos.getSelectionModel().selectedItemProperty().isNull());
        edEx.disableProperty().bind(exemplares.getSelectionModel().selectedItemProperty().isNull());
        baixaEx.disableProperty().bind(exemplares.getSelectionModel().selectedItemProperty().isNull());
        elEx.disableProperty().bind(exemplares.getSelectionModel().selectedItemProperty().isNull());

        var ficheiros = Ui.menu(tr("Importar / Exportar"), Iconas.EXPORTAR,
                Ui.item(tr("Importar catálogo…"), () -> CatalogoIOUi.importar(this::refrescar)),
                Ui.item(tr("Exportar catálogo…"), CatalogoIOUi::exportar));
        var imprimir = Ui.menu(tr("Imprimir"), Iconas.IMPRIMIR,
                Ui.item(tr("Fichas das obras seleccionadas…"), () -> imprimirFichas(seleccionados())),
                Ui.item(tr("Fichas de todas as obras da lista…"), () -> imprimirFichas(fondos.getItems())),
                Ui.item(tr("Listaxe do catálogo…"), this::imprimirListaxe),
                new javafx.scene.control.SeparatorMenuItem(),
                Ui.item(tr("Etiquetas dos exemplares seleccionados…"), this::etiquetasSeleccionadas),
                Ui.item(tr("Etiquetas dos exemplares das obras seleccionadas…"),
                        () -> Carnes.imprimirEtiquetas(exemplaresDe(seleccionados()))),
                Ui.item(tr("Etiquetas de todos os exemplares da lista…"),
                        () -> Carnes.imprimirEtiquetas(exemplaresDe(fondos.getItems()))));
        fondos.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        exemplares.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        VBox arriba = new VBox(Ui.barra(filtro, novo, editar, eliminar, ficheiros, imprimir), fondos, Ui.barra(contador));
        VBox.setVgrow(fondos, javafx.scene.layout.Priority.ALWAYS);
        VBox abaixo = new VBox(Ui.barra(tituloExemplares, Ui.espazo(), engEx, edEx, baixaEx, elEx), exemplares);
        VBox.setVgrow(exemplares, javafx.scene.layout.Priority.ALWAYS);

        SplitPane split = new SplitPane(arriba, abaixo);
        split.setOrientation(Orientation.VERTICAL);
        split.setDividerPositions(0.65);
        setCenter(split);
    }

    @Override
    public void refrescar() {
        Ui.safe(() -> {
            Fondo sel = fondos.getSelectionModel().getSelectedItem();
            var lista = dao.listar(filtro.getText());
            fondos.setItems(FXCollections.observableArrayList(lista));
            int ex = lista.stream().mapToInt(Fondo::numExemplares).sum();
            contador.setText(tr("{0} rexistros · {1} exemplares", lista.size(), ex));
            if (sel != null) {
                lista.stream().filter(f -> f.id() == sel.id()).findFirst()
                        .ifPresent(f -> fondos.getSelectionModel().select(f));
            }
            cargarExemplares();
        });
    }

    // -------------------------------------------------------------- impresión

    private List<Fondo> seleccionados() {
        return List.copyOf(fondos.getSelectionModel().getSelectedItems());
    }

    private void imprimirFichas(List<Fondo> lista) {
        if (lista.isEmpty()) {
            Ui.aviso(tr("Seleccione polo menos unha obra."));
            return;
        }
        Impresion.vistaPrevia(tr("Fichas do catálogo"),
                Paxinas.fichas(tr("Fichas do catálogo"), Fichas.fondos(lista)));
    }

    private void imprimirListaxe() {
        List<List<String>> filas = fondos.getItems().stream().map(f -> Arrays.asList(f.titulo(), f.autor(),
                f.editorial(), f.ano() == null ? "" : f.ano().toString(), f.cdu(), f.isbn(),
                String.valueOf(f.numExemplares()), String.valueOf(f.numDisponibles()))).toList();
        String sub = filtro.getText().isBlank() ? "" : tr("Filtro: «{0}»", filtro.getText());
        Impresion.vistaPrevia(tr("Catálogo"), Paxinas.taboa(tr("Catálogo"), sub,
                List.of(tr("Título"), tr("Autor"), tr("Editorial"), tr("Ano"), tr("CDU"), tr("ISBN"),
                        tr("Exempl."), tr("Disp.")), filas), javafx.print.PageOrientation.LANDSCAPE);
    }

    private void etiquetasSeleccionadas() {
        List<Exemplar> l = List.copyOf(exemplares.getSelectionModel().getSelectedItems());
        Carnes.imprimirEtiquetas(l.isEmpty() ? exemplares.getItems().stream().filter(e -> !e.baixa()).toList() : l);
    }

    /** Exemplares activos (non de baixa) das obras indicadas. */
    private List<Exemplar> exemplaresDe(List<Fondo> lista) {
        List<Exemplar> out = new ArrayList<>();
        for (Fondo f : lista) {
            dao.exemplares(f.id()).stream().filter(e -> !e.baixa()).forEach(out::add);
        }
        return out;
    }

    private void cargarExemplares() {
        Fondo f = fondos.getSelectionModel().getSelectedItem();
        if (f == null) {
            exemplares.getItems().clear();
            tituloExemplares.setText(tr("Exemplares"));
            return;
        }
        tituloExemplares.setText(tr("Exemplares de «{0}»", f.titulo()));
        Ui.safe(() -> exemplares.setItems(FXCollections.observableArrayList(dao.exemplares(f.id()))));
    }

    private void seleccionar(long fondoId) {
        refrescar();
        fondos.getItems().stream().filter(x -> x.id() == fondoId).findFirst().ifPresent(x -> {
            fondos.getSelectionModel().select(x);
            fondos.scrollTo(x);
        });
    }

    private void novoFondo() {
        new FondoDialog(null).showAndWait().ifPresent(r -> {
            long id = dao.gardar(r.fondo());
            for (int i = 0; i < r.copias(); i++) {
                dao.engadirExemplar(id, dao.seguinteRexistro(), r.signatura(), r.localizacion());
            }
            seleccionar(id);
        });
    }

    private void editarFondo() {
        Fondo f = fondos.getSelectionModel().getSelectedItem();
        if (f == null) {
            return;
        }
        new FondoDialog(f).showAndWait().ifPresent(r -> {
            dao.gardar(r.fondo());
            seleccionar(f.id());
        });
    }

    private void eliminarFondo() {
        Fondo f = fondos.getSelectionModel().getSelectedItem();
        if (f != null && Ui.confirmar(tr("Eliminar «{0}» e os seus {1} exemplares?\n\nSe algún exemplar ten empréstimos rexistrados non se poderá eliminar; nese caso dea os exemplares de baixa.", f.titulo(), f.numExemplares()))) {
            dao.eliminar(f.id());
            refrescar();
        }
    }

    private void engadirExemplar() {
        Fondo f = fondos.getSelectionModel().getSelectedItem();
        if (f == null) {
            return;
        }
        String sig = exemplares.getItems().stream().map(Exemplar::signatura).filter(s -> !Texto.baleiro(s))
                .findFirst().orElse(Texto.signatura(f.cdu(), f.autor(), f.titulo()));
        new ExemplarDialog(null, dao.seguinteRexistro(), sig).showAndWait().ifPresent(v -> {
            dao.engadirExemplar(f.id(), v[0], v[1], v[2]);
            refrescar();
        });
    }

    private void editarExemplar() {
        Exemplar e = exemplares.getSelectionModel().getSelectedItem();
        if (e == null) {
            return;
        }
        new ExemplarDialog(e, null, null).showAndWait().ifPresent(v -> {
            dao.actualizarExemplar(e.id(), v[0], v[1], v[2]);
            refrescar();
        });
    }

    private void alternarBaixa() {
        Exemplar e = exemplares.getSelectionModel().getSelectedItem();
        if (e != null) {
            dao.cambiarBaixa(e, !e.baixa());
            refrescar();
        }
    }

    private void eliminarExemplar() {
        Exemplar e = exemplares.getSelectionModel().getSelectedItem();
        if (e != null && Ui.confirmar(tr("Eliminar o exemplar {0}?", e.rexistro()))) {
            dao.eliminarExemplar(e.id());
            refrescar();
        }
    }
}
