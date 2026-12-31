package gal.biblioteca.ui;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.dao.ConfigDao;
import gal.biblioteca.dao.EmprestimoDao;
import gal.biblioteca.dao.FondoDao;
import gal.biblioteca.dao.LectorDao;
import gal.biblioteca.db.DataException;
import gal.biblioteca.model.Emprestimo;
import gal.biblioteca.model.Exemplar;
import gal.biblioteca.model.Lector;
import gal.biblioteca.ui.impresion.Impresion;
import gal.biblioteca.ui.impresion.Paxinas;

import java.util.ArrayList;
import java.util.List;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.Optional;

/**
 * Mostrador de empréstimos e devolucións. Os campos de lector e rexistro
 * aceptan Intro, polo que funcionan cun lector de códigos de barras.
 */
public class EmprestimosView extends BorderPane implements Refrescable {

    private final FondoDao fondos = new FondoDao();
    private final LectorDao lectores = new LectorDao();
    private final ConfigDao config = new ConfigDao();
    private final EmprestimoDao dao = new EmprestimoDao(config, fondos, lectores);

    private final TextField numLector = new TextField();
    private final Label infoLector = new Label("—");
    private final TextField rexPrestar = new TextField();
    private final Label infoExemplar = new Label("—");
    private final TextField rexDevolver = new TextField();
    private final Label resultado = new Label();

    private final TableView<Emprestimo> activos = new TableView<>();
    private final TextField filtro;
    private final CheckBox soVencidos = new CheckBox(tr("Só fóra de prazo"));
    private final Label contador = new Label();
    private final javafx.scene.control.TableColumn<Emprestimo, String> colCurso =
            Ui.col(tr("Curso"), Emprestimo::lectorCurso, 90);

    public EmprestimosView() {
        // ---- Empréstimo
        numLector.setPromptText(tr("Nº de lector"));
        numLector.setPrefColumnCount(10);
        rexPrestar.setPromptText(tr("Nº de rexistro"));
        rexPrestar.setPrefColumnCount(10);
        numLector.setOnAction(e -> {
            actualizarInfoLector();
            rexPrestar.requestFocus();
        });
        numLector.focusedProperty().addListener((o, a, foco) -> {
            if (!foco) {
                actualizarInfoLector();
            }
        });
        rexPrestar.setOnAction(e -> Ui.safe(this::prestar));
        rexPrestar.textProperty().addListener((o, a, n) -> actualizarInfoExemplar());

        Button buscaLector = Ui.boton(tr("Buscar…"), Iconas.CONSULTA, () -> Selector.lector(lectores).ifPresent(l -> {
            numLector.setText(l.numero());
            actualizarInfoLector();
            rexPrestar.requestFocus();
        }));
        Button buscaExemplar = Ui.boton(tr("Buscar…"), Iconas.CONSULTA, () -> Selector.exemplarDisponible(fondos).ifPresent(ex -> {
            rexPrestar.setText(ex.rexistro());
            rexPrestar.requestFocus();
        }));
        Button prestar = Ui.boton(tr("Prestar"), Iconas.EMPRESTIMOS, this::prestar);
        prestar.getStyleClass().add("primario");

        GridPane gp = new GridPane();
        gp.setHgap(8);
        gp.setVgap(8);
        gp.setPadding(new Insets(8));
        gp.addRow(0, new Label(tr("Lector:")), numLector, buscaLector, infoLector);
        gp.addRow(1, new Label(tr("Exemplar:")), rexPrestar, buscaExemplar, infoExemplar);
        gp.add(prestar, 1, 2);
        infoLector.setWrapText(true);
        infoExemplar.setWrapText(true);
        TitledPane pEmp = new TitledPane(tr("Empréstimo"), gp);
        pEmp.setCollapsible(false);

        // ---- Devolución
        rexDevolver.setPromptText(tr("Nº de rexistro"));
        rexDevolver.setPrefColumnCount(10);
        rexDevolver.setOnAction(e -> Ui.safe(this::devolver));
        Button devolver = Ui.boton(tr("Devolver"), Iconas.ENTRAR, this::devolver);
        devolver.getStyleClass().add("primario");
        HBox hDev = new HBox(8, new Label(tr("Exemplar:")), rexDevolver, devolver);
        hDev.setPadding(new Insets(8));
        hDev.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        TitledPane pDev = new TitledPane(tr("Devolución"), hDev);
        pDev.setCollapsible(false);

        HBox paneis = new HBox(12, pEmp, pDev);
        HBox.setHgrow(pEmp, Priority.ALWAYS);
        paneis.setPadding(new Insets(8));
        resultado.getStyleClass().add("resultado");
        resultado.setPadding(new Insets(0, 12, 0, 12));

        // ---- Empréstimos en curso
        filtro = Ui.campoBusca(tr("Filtrar por lector, curso, título ou rexistro"), this::refrescar);
        soVencidos.setOnAction(e -> refrescar());
        activos.getColumns().add(Ui.col(tr("Nº lector"), Emprestimo::lectorNumero, 80));
        activos.getColumns().add(Ui.col(tr("Lector"), Emprestimo::lectorNome, 220));
        activos.getColumns().add(colCurso);
        activos.getColumns().add(Ui.col(tr("Rexistro"), Emprestimo::rexistro, 80));
        activos.getColumns().add(Ui.col(tr("Título"), Emprestimo::titulo, 300));
        activos.getColumns().add(Ui.colData(tr("Prestado"), Emprestimo::dataEmprestimo, 95));
        activos.getColumns().add(Ui.colData(tr("Devolver antes de"), Emprestimo::dataPrevista, 120));
        activos.getColumns().add(Ui.colNum(tr("Atraso (días)"), Emprestimo::diasAtraso, 95));
        activos.getColumns().add(Ui.colNum(tr("Renov."), Emprestimo::renovacions, 60));
        activos.setPlaceholder(new Label(tr("Non hai empréstimos en curso.")));
        activos.setRowFactory(tv -> {
            TableRow<Emprestimo> row = new TableRow<>() {
                @Override
                protected void updateItem(Emprestimo m, boolean empty) {
                    super.updateItem(m, empty);
                    getStyleClass().remove("fila-vencida");
                    if (!empty && m != null && m.vencido()) {
                        getStyleClass().add("fila-vencida");
                    }
                }
            };
            row.setOnMouseClicked(ev -> {
                if (ev.getClickCount() == 2 && !row.isEmpty()) {
                    rexDevolver.setText(row.getItem().rexistro());
                    rexDevolver.requestFocus();
                }
            });
            return row;
        });

        Button renovar = Ui.boton(tr("Renovar"), Iconas.RENOVAR, this::renovarSeleccionado);
        Button devSel = Ui.boton(tr("Devolver seleccionado"), Iconas.ENTRAR, this::devolverSeleccionado);
        renovar.disableProperty().bind(activos.getSelectionModel().selectedItemProperty().isNull());
        devSel.disableProperty().bind(activos.getSelectionModel().selectedItemProperty().isNull());

        VBox top = new VBox(paneis, resultado);
        var imprimir = Ui.menu(tr("Imprimir"), Iconas.IMPRIMIR,
                Ui.item(tr("Listaxe de empréstimos…"), this::imprimirListaxe),
                Ui.item(tr("Avisos de atraso (un por lector)…"), this::imprimirAvisos));
        VBox centro = new VBox(Ui.barra(Ui.titulo(tr("Empréstimos en curso")), filtro, soVencidos, renovar, devSel,
                imprimir),
                activos, Ui.barra(contador));
        VBox.setVgrow(activos, Priority.ALWAYS);
        setTop(top);
        setCenter(centro);
    }

    @Override
    public void refrescar() {
        Ui.safe(() -> {
            boolean escolar = config.moduloEscolar();
            colCurso.setVisible(escolar);
            filtro.setPromptText(escolar ? tr("Filtrar por lector, curso, título ou rexistro") : tr("Filtrar por lector, título ou rexistro"));
            var lista = dao.activos(filtro.getText(), soVencidos.isSelected());
            activos.setItems(FXCollections.observableArrayList(lista));
            long venc = lista.stream().filter(Emprestimo::vencido).count();
            contador.setText(tr("{0} empréstimos{1}", lista.size(), (venc > 0 ? tr(" · {0} fóra de prazo", venc) : "")));
        });
        Platform.runLater(numLector::requestFocus);
    }

    private void actualizarInfoLector() {
        Optional<Lector> l = lectores.porNumero(numLector.getText());
        if (numLector.getText().isBlank()) {
            infoLector.setText("—");
        } else if (l.isEmpty()) {
            infoLector.setText(tr("Lector non atopado"));
        } else {
            Lector x = l.get();
            long venc = dao.activosDoLector(x.id()).stream().filter(Emprestimo::vencido).count();
            String cg = config.moduloEscolar() && !x.cursoGrupo().isEmpty() ? " (" + x.cursoGrupo() + ")" : "";
            infoLector.setText(tr("{0}{1} · {2}/{3} empréstimos{4}{5}", x.nomeCompleto(), cg, x.emprestimosActivos(), config.maxEmprestimos(), (venc > 0 ? tr(" · ⚠ {0} fóra de prazo", venc) : ""), (x.baixa() ? tr(" · DE BAIXA") : "")));
        }
    }

    private void actualizarInfoExemplar() {
        Optional<Exemplar> e = fondos.exemplarPorRexistro(rexPrestar.getText());
        if (rexPrestar.getText().isBlank()) {
            infoExemplar.setText("—");
        } else {
            infoExemplar.setText(e.map(x -> x.titulo() + " · " + x.estado()).orElse(tr("Exemplar non atopado")));
        }
    }

    private void prestar() {
        if (numLector.getText().isBlank() || rexPrestar.getText().isBlank()) {
            Ui.aviso(tr("Indique o número de lector e o rexistro do exemplar."));
            return;
        }
        Emprestimo m;
        try {
            m = dao.prestar(numLector.getText(), rexPrestar.getText(), false);
        } catch (EmprestimoDao.LimiteException ex) {
            if (!Ui.confirmar(tr("{0}\n\nQuere prestar igualmente?", ex.getMessage()))) {
                return;
            }
            m = dao.prestar(numLector.getText(), rexPrestar.getText(), true);
        }
        resultado.setText(tr("✔ Prestado «{0}» a {1}. Devolver antes do {2}.", m.titulo(), m.lectorNome(), Ui.data(m.dataPrevista())));
        rexPrestar.clear();
        actualizarInfoLector();
        refrescar();
        Platform.runLater(rexPrestar::requestFocus);
    }

    private void devolver() {
        if (rexDevolver.getText().isBlank()) {
            return;
        }
        Emprestimo m = dao.devolver(rexDevolver.getText());
        String atraso = m.dataDevolucion().isAfter(m.dataPrevista())
                ? tr(" (con {0} días de atraso)",
                java.time.temporal.ChronoUnit.DAYS.between(m.dataPrevista(), m.dataDevolucion())) : "";
        resultado.setText(tr("✔ Devolto «{0}» por {1}{2}.", m.titulo(), m.lectorNome(), atraso));
        rexDevolver.clear();
        refrescar();
        Platform.runLater(rexDevolver::requestFocus);
    }

    // -------------------------------------------------------------- impresión

    private void imprimirListaxe() {
        boolean escolar = config.moduloEscolar();
        List<String> cab = new ArrayList<>(List.of(tr("Nº lector"), tr("Lector")));
        if (escolar) {
            cab.add(tr("Curso"));
        }
        cab.addAll(List.of(tr("Rexistro"), tr("Título"), tr("Prestado"), tr("Devolver antes de"),
                tr("Atraso (días)")));
        List<List<String>> filas = new ArrayList<>();
        for (Emprestimo m : activos.getItems()) {
            List<String> f = new ArrayList<>(List.of(m.lectorNumero(), m.lectorNome()));
            if (escolar) {
                f.add(m.lectorCurso() == null ? "" : m.lectorCurso());
            }
            f.addAll(List.of(m.rexistro(), m.titulo(), Ui.data(m.dataEmprestimo()), Ui.data(m.dataPrevista()),
                    m.diasAtraso() > 0 ? String.valueOf(m.diasAtraso()) : ""));
            filas.add(f);
        }
        String t = soVencidos.isSelected() ? tr("Empréstimos fóra de prazo") : tr("Empréstimos en curso");
        Impresion.vistaPrevia(t, Paxinas.taboa(t, "", cab, filas), javafx.print.PageOrientation.LANDSCAPE);
    }

    /** Unha ficha por lector cos seus empréstimos fóra de prazo, para entregar como aviso. */
    private void imprimirAvisos() {
        java.util.Map<String, List<Emprestimo>> porLector = new java.util.LinkedHashMap<>();
        for (Emprestimo m : dao.activos("", true)) {
            porLector.computeIfAbsent(m.lectorNumero(), k -> new ArrayList<>()).add(m);
        }
        if (porLector.isEmpty()) {
            Ui.info(tr("Non hai empréstimos fóra de prazo."));
            return;
        }
        boolean escolar = config.moduloEscolar();
        List<Paxinas.Bloque> bloques = new ArrayList<>();
        for (List<Emprestimo> l : porLector.values()) {
            Emprestimo p = l.get(0);
            String sub = tr("Nº {0}", p.lectorNumero())
                    + (escolar && p.lectorCurso() != null && !p.lectorCurso().isBlank() ? " · " + p.lectorCurso() : "");
            List<String> linhas = new ArrayList<>();
            linhas.add(tr("Ten os seguintes exemplares fóra de prazo. Por favor, devólvaos canto antes."));
            for (Emprestimo m : l) {
                linhas.add("  " + m.rexistro() + "  " + m.titulo() + "  — "
                        + tr("debía devolverse o {0} ({1} días de atraso)", Ui.data(m.dataPrevista()), m.diasAtraso()));
            }
            bloques.add(new Paxinas.Bloque(p.lectorNome(), sub, List.of(), linhas));
        }
        Impresion.vistaPrevia(tr("Avisos de atraso"), Paxinas.fichas(tr("Avisos de atraso"), bloques));
    }

    private void renovarSeleccionado() {
        Emprestimo m = activos.getSelectionModel().getSelectedItem();
        if (m == null) {
            return;
        }
        Emprestimo r = dao.renovar(m.id());
        resultado.setText(tr("✔ Renovado «{0}» ata o {1}.", r.titulo(), Ui.data(r.dataPrevista())));
        refrescar();
    }

    private void devolverSeleccionado() {
        Emprestimo m = activos.getSelectionModel().getSelectedItem();
        if (m == null) {
            return;
        }
        rexDevolver.setText(m.rexistro());
        try {
            devolver();
        } catch (DataException e) {
            Ui.aviso(e.getMessage());
        }
    }
}
