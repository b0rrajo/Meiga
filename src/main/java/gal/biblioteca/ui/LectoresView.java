package gal.biblioteca.ui;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.dao.ConfigDao;
import gal.biblioteca.dao.EmprestimoDao;
import gal.biblioteca.dao.LectorDao;
import gal.biblioteca.model.Emprestimo;
import gal.biblioteca.model.Lector;
import gal.biblioteca.ui.impresion.Carnes;
import gal.biblioteca.ui.impresion.Impresion;
import gal.biblioteca.ui.impresion.Paxinas;
import gal.biblioteca.util.Csv;
import gal.biblioteca.util.Texto;
import javafx.collections.FXCollections;
import javafx.geometry.Orientation;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.util.List;

public class LectoresView extends BorderPane implements Refrescable {

    private final LectorDao dao = new LectorDao();
    private final ConfigDao config = new ConfigDao();
    private final javafx.scene.control.TableColumn<Lector, String> colCurso = Ui.col(tr("Curso"), Lector::curso, 90);
    private final javafx.scene.control.TableColumn<Lector, String> colGrupo = Ui.col(tr("Grupo"), Lector::grupo, 60);
    private Button promocion;
    private boolean escolar = true;
    private final EmprestimoDao emprestimos = new EmprestimoDao();
    private final TableView<Lector> lectores = new TableView<>();
    private final TableView<Emprestimo> historial = new TableView<>();
    private final TextField filtro;
    private final CheckBox verBaixas = new CheckBox(tr("Ver baixas"));
    private final Label contador = new Label();
    private final Label tituloHistorial = Ui.titulo(tr("Historial de empréstimos"));

    public LectoresView() {
        filtro = Ui.campoBusca(tr("Buscar por nome, apelidos, número ou curso"), this::refrescar);
        verBaixas.setOnAction(e -> refrescar());

        lectores.getColumns().add(Ui.col(tr("Nº"), Lector::numero, 70));
        lectores.getColumns().add(Ui.col(tr("Apelidos"), Lector::apelidos, 200));
        lectores.getColumns().add(Ui.col(tr("Nome"), Lector::nome, 140));
        lectores.getColumns().add(Ui.col(tr("Tipo"), (Lector l) -> tr(l.tipo()), 110));
        lectores.getColumns().add(colCurso);
        lectores.getColumns().add(colGrupo);
        lectores.getColumns().add(Ui.col(tr("Correo"), Lector::email, 180));
        lectores.getColumns().add(Ui.colNum(tr("Empr. activos"), Lector::emprestimosActivos, 100));
        lectores.getColumns().add(Ui.col(tr("Baixa"), (Lector l) -> l.baixa() ? tr("Si") : "", 50));
        lectores.setPlaceholder(new Label(tr("Non hai lectores. Prema «Novo lector» ou importe un CSV.")));
        Ui.onActivate(lectores, l -> editar());
        lectores.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> cargarHistorial());

        historial.getColumns().add(Ui.col(tr("Rexistro"), Emprestimo::rexistro, 90));
        historial.getColumns().add(Ui.col(tr("Título"), Emprestimo::titulo, 320));
        historial.getColumns().add(Ui.colData(tr("Prestado"), Emprestimo::dataEmprestimo, 100));
        historial.getColumns().add(Ui.colData(tr("Data prevista"), Emprestimo::dataPrevista, 100));
        historial.getColumns().add(Ui.colData(tr("Devolto"), Emprestimo::dataDevolucion, 100));
        historial.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(Emprestimo m, boolean empty) {
                super.updateItem(m, empty);
                getStyleClass().removeAll("fila-vencida", "fila-prestado");
                if (!empty && m != null) {
                    if (m.vencido()) {
                        getStyleClass().add("fila-vencida");
                    } else if (m.aberto()) {
                        getStyleClass().add("fila-prestado");
                    }
                }
            }
        });

        Button novo = Ui.boton(tr("Novo lector"), Iconas.ENGADIR, this::novo);
        novo.getStyleClass().add("primario");
        Button editar = Ui.boton(tr("Editar"), Iconas.EDITAR, this::editar);
        Button eliminar = Ui.boton(tr("Eliminar"), Iconas.ELIMINAR, this::eliminar);
        Button importar = Ui.boton(tr("Importar CSV…"), Iconas.IMPORTAR, this::importar);
        promocion = Ui.boton(tr("Cambiar curso…"), Iconas.LECTORES, this::cambiarCurso);
        editar.disableProperty().bind(lectores.getSelectionModel().selectedItemProperty().isNull());
        eliminar.disableProperty().bind(lectores.getSelectionModel().selectedItemProperty().isNull());

        Button carnes = Ui.boton(tr("Carnés…"), Iconas.CARNE, () -> Carnes.imprimirCarnes(seleccionadosOuTodos()));
        carnes.setTooltip(new javafx.scene.control.Tooltip(
                tr("Carnés dos lectores seleccionados (ou de todos os da lista se non hai ningún seleccionado)")));
        var imprimir = Ui.menu(tr("Imprimir"), Iconas.IMPRIMIR,
                Ui.item(tr("Carnés dos lectores seleccionados…"),
                        () -> Carnes.imprimirCarnes(List.copyOf(lectores.getSelectionModel().getSelectedItems()))),
                Ui.item(tr("Carnés de todos os lectores da lista…"),
                        () -> Carnes.imprimirCarnes(List.copyOf(lectores.getItems()))),
                new javafx.scene.control.SeparatorMenuItem(),
                Ui.item(tr("Listaxe de lectores…"), this::imprimirListaxe),
                Ui.item(tr("Historial do lector seleccionado…"), this::imprimirHistorial));
        lectores.getSelectionModel().setSelectionMode(javafx.scene.control.SelectionMode.MULTIPLE);

        VBox arriba = new VBox(Ui.barra(filtro, verBaixas, novo, editar, eliminar, importar, promocion, carnes,
                imprimir),
                lectores, Ui.barra(contador));
        VBox.setVgrow(lectores, Priority.ALWAYS);
        VBox abaixo = new VBox(Ui.barra(tituloHistorial), historial);
        VBox.setVgrow(historial, Priority.ALWAYS);
        SplitPane split = new SplitPane(arriba, abaixo);
        split.setOrientation(Orientation.VERTICAL);
        split.setDividerPositions(0.62);
        setCenter(split);
    }

    @Override
    public void refrescar() {
        Ui.safe(() -> {
            escolar = config.moduloEscolar();
            colCurso.setVisible(escolar);
            colGrupo.setVisible(escolar);
            promocion.setVisible(escolar);
            promocion.setManaged(escolar);
            filtro.setPromptText(escolar ? tr("Buscar por nome, apelidos, número ou curso") : tr("Buscar por nome, apelidos ou número"));
            Lector sel = lectores.getSelectionModel().getSelectedItem();
            List<Lector> lista = dao.listar(filtro.getText(), verBaixas.isSelected());
            lectores.setItems(FXCollections.observableArrayList(lista));
            contador.setText(tr("{0} lectores", lista.size()));
            if (sel != null) {
                lista.stream().filter(l -> l.id() == sel.id()).findFirst()
                        .ifPresent(l -> lectores.getSelectionModel().select(l));
            }
            cargarHistorial();
        });
    }

    // -------------------------------------------------------------- impresión

    private List<Lector> seleccionadosOuTodos() {
        List<Lector> sel = List.copyOf(lectores.getSelectionModel().getSelectedItems());
        return sel.isEmpty() ? List.copyOf(lectores.getItems()) : sel;
    }

    private void imprimirListaxe() {
        List<String> cab = new java.util.ArrayList<>(List.of(tr("Nº"), tr("Apelidos e nome"), tr("Tipo")));
        if (escolar) {
            cab.add(tr("Curso"));
        }
        cab.add(tr("Correo"));
        cab.add(tr("Empr. activos"));
        List<List<String>> filas = new java.util.ArrayList<>();
        for (Lector l : lectores.getItems()) {
            List<String> f = new java.util.ArrayList<>(List.of(l.numero(), l.nomeCompleto(),
                    l.tipo() == null ? "" : tr(l.tipo())));
            if (escolar) {
                f.add(l.cursoGrupo());
            }
            f.add(l.email() == null ? "" : l.email());
            f.add(String.valueOf(l.emprestimosActivos()));
            filas.add(f);
        }
        String sub = filtro.getText().isBlank() ? "" : tr("Filtro: «{0}»", filtro.getText());
        Impresion.vistaPrevia(tr("Lectores"), Paxinas.taboa(tr("Lectores"), sub, cab, filas));
    }

    private void imprimirHistorial() {
        Lector l = lectores.getSelectionModel().getSelectedItem();
        if (l == null) {
            Ui.aviso(tr("Seleccione un lector."));
            return;
        }
        List<List<String>> filas = emprestimos.historialDoLector(l.id()).stream().map(m -> List.of(
                m.rexistro(), m.titulo(), Ui.data(m.dataEmprestimo()), Ui.data(m.dataPrevista()),
                m.aberto() ? tr("Pendente") : Ui.data(m.dataDevolucion()))).toList();
        String t = tr("Historial de empréstimos");
        Impresion.vistaPrevia(t, Paxinas.taboa(t, tr("Nº {0}", l.numero()) + " · " + l.nomeCompleto(),
                List.of(tr("Rexistro"), tr("Título"), tr("Prestado"), tr("Data prevista"), tr("Devolto")), filas));
    }

    private void cargarHistorial() {
        Lector l = lectores.getSelectionModel().getSelectedItem();
        if (l == null) {
            historial.getItems().clear();
            tituloHistorial.setText(tr("Historial de empréstimos"));
            return;
        }
        tituloHistorial.setText(tr("Historial de empréstimos de {0}", l.nomeCompleto()));
        Ui.safe(() -> historial.setItems(FXCollections.observableArrayList(emprestimos.historialDoLector(l.id()))));
    }

    private void novo() {
        new LectorDialog(null, dao.seguinteNumero(), dao.cursos(), escolar).showAndWait().ifPresent(l -> {
            dao.gardar(l);
            refrescar();
        });
    }

    private void editar() {
        Lector l = lectores.getSelectionModel().getSelectedItem();
        if (l == null) {
            return;
        }
        new LectorDialog(l, null, dao.cursos(), escolar).showAndWait().ifPresent(n -> {
            dao.gardar(n);
            refrescar();
        });
    }

    private void eliminar() {
        Lector l = lectores.getSelectionModel().getSelectedItem();
        if (l != null && Ui.confirmar(tr("Eliminar o lector {0}?\n\nSe ten historial de empréstimos non se poderá eliminar; nese caso márqueo como baixa.", l.nomeCompleto()))) {
            dao.eliminar(l);
            refrescar();
        }
    }

    /** Promoción de curso a final de ano: p. ex. «1º ESO» → «2º ESO». */
    private void cambiarCurso() {
        TextInputDialog de = new TextInputDialog();
        de.initOwner(Ui.owner());
        de.setTitle(tr("Cambiar curso"));
        de.setHeaderText(tr("Cambia o curso de todos os lectores dun curso a outro.\nCursos existentes: {0}", String.join(", ", dao.cursos())));
        de.setContentText(tr("Curso actual:"));
        de.showAndWait().filter(s -> !s.isBlank()).ifPresent(orixe -> {
            TextInputDialog a = new TextInputDialog();
            a.initOwner(Ui.owner());
            a.setTitle(tr("Cambiar curso"));
            a.setHeaderText(tr("Novo curso para os lectores de «{0}»", orixe));
            a.setContentText(tr("Novo curso:"));
            a.showAndWait().ifPresent(destino -> {
                int n = dao.cambiarCurso(orixe.trim(), destino.trim());
                Ui.info(tr("{0} lectores actualizados.", n));
                refrescar();
            });
        });
    }

    /**
     * Importa lectores dun CSV con cabeceira. Recoñece as columnas:
     * numero, nome, apelidos, curso, grupo, tipo, email, telefono.
     */
    private void importar() {
        FileChooser fc = new FileChooser();
        fc.setTitle(tr("Importar lectores desde CSV"));
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV", "*.csv", "*.txt"));
        File f = fc.showOpenDialog(Ui.owner());
        if (f == null) {
            return;
        }
        List<List<String>> filas;
        try {
            filas = Csv.ler(f.toPath());
        } catch (IOException e) {
            Ui.aviso(tr("Non se puido ler o ficheiro: {0}", e.getMessage()));
            return;
        }
        if (filas.size() < 2) {
            Ui.aviso(tr("O ficheiro está baleiro ou só ten cabeceira."));
            return;
        }
        List<String> cab = filas.get(0).stream().map(Texto::normalizar).toList();
        int iNum = indice(cab, "numero", "nº", "n", "num", "numero lector", "Nº de lector", "Nº");
        int iNome = indice(cab, "nome", "nombre", "Nome");
        int iApe = indice(cab, "apelidos", "apellidos", "Apelidos");
        int iCurso = indice(cab, "curso", "Curso");
        int iGrupo = indice(cab, "grupo", "Grupo");
        int iTipo = indice(cab, "tipo", "Tipo");
        int iMail = indice(cab, "email", "correo", "correo electronico", "Correo electrónico");
        int iTel = indice(cab, "telefono", "Teléfono");
        if (iNome < 0) {
            Ui.aviso(tr("O CSV debe ter polo menos unha columna «nome». Columnas atopadas: {0}", filas.get(0)));
            return;
        }
        int ok = 0;
        int erros = 0;
        StringBuilder detalle = new StringBuilder();
        for (int i = 1; i < filas.size(); i++) {
            List<String> r = filas.get(i);
            try {
                String numero = iNum >= 0 ? val(r, iNum) : "";
                if (numero.isBlank()) {
                    numero = dao.seguinteNumero();
                }
                String tipo = iTipo >= 0 && !val(r, iTipo).isBlank()
                        ? gal.biblioteca.i18n.I18n.canonico(val(r, iTipo), todosTipos())
                        : Lector.tipos(escolar)[0];
                dao.gardar(new Lector(0, numero, val(r, iNome), val(r, iApe), tipo, val(r, iCurso), val(r, iGrupo),
                        val(r, iMail), val(r, iTel), null, false, null, 0));
                ok++;
            } catch (RuntimeException ex) {
                erros++;
                if (erros <= 10) {
                    detalle.append('\n').append(tr("Liña {0}: {1}", i + 1, ex.getMessage()));
                }
            }
        }
        refrescar();
        Ui.info(tr("{0} lectores importados.{1}", ok, (erros > 0 ? tr("\n{0} filas con erros:{1}", erros, detalle) : "")));
    }

    /** Columna cuxo nome coincide cun dos indicados ou coa súa tradución a calquera idioma. */
    private static int indice(List<String> cab, String... nomes) {
        for (String n : nomes) {
            int i = cab.indexOf(n);
            if (i >= 0) {
                return i;
            }
        }
        for (String n : nomes) {
            java.util.Set<String> v = gal.biblioteca.i18n.I18n.variantes(n);
            for (int i = 0; i < cab.size(); i++) {
                if (v.contains(cab.get(i))) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static String[] todosTipos() {
        java.util.Set<String> s = new java.util.LinkedHashSet<>(List.of(Lector.TIPOS_ESCOLAR));
        s.addAll(List.of(Lector.TIPOS_XERAL));
        return s.toArray(String[]::new);
    }

    private static String val(List<String> r, int i) {
        return i >= 0 && i < r.size() && r.get(i) != null ? r.get(i).trim() : "";
    }
}
