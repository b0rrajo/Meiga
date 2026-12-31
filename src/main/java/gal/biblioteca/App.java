package gal.biblioteca;

import gal.biblioteca.auth.Contrasinal;
import gal.biblioteca.auth.Sesion;
import gal.biblioteca.dao.ConfigDao;
import gal.biblioteca.dao.UsuarioDao;
import gal.biblioteca.db.Database;
import gal.biblioteca.i18n.I18n;
import gal.biblioteca.i18n.Idioma;
import gal.biblioteca.model.Usuario;
import gal.biblioteca.ui.CatalogoView;
import gal.biblioteca.ui.ContrasinalDialog;
import gal.biblioteca.ui.EmprestimosView;
import gal.biblioteca.ui.Iconas;
import gal.biblioteca.ui.LectoresView;
import gal.biblioteca.ui.ListaxesView;
import gal.biblioteca.ui.LoginView;
import gal.biblioteca.ui.OpacView;
import gal.biblioteca.ui.Refrescable;
import gal.biblioteca.ui.Ui;
import gal.biblioteca.ui.UsuariosView;
import gal.biblioteca.ui.UtilidadesView;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

import static gal.biblioteca.i18n.I18n.tr;

public class App extends Application {

    public static final String NOME = "MEIGA";
    /** Versión tomada do pom.xml (recurso meiga.properties, filtrado por Maven). */
    public static final String VERSION = lerVersion();

    /** Minutos sen actividade antes de pechar a sesión do persoal. */
    private static final int MINUTOS_INACTIVIDADE = 20;

    private Stage stage;
    private Scene scene;
    private TabPane tabs;
    private final Label estado = new Label();
    private final PauseTransition inactividade = new PauseTransition(Duration.minutes(MINUTOS_INACTIVIDADE));

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        Ui.setOwner(stage);
        escollerIdiomaInicial();
        try {
            Database.init(Database.defaultPath());
        } catch (RuntimeException e) {
            Ui.erro(e);
            Platform.exit();
            return;
        }

        scene = new Scene(new StackPane(), 1200, 780);
        scene.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());
        // Calquera tecla ou movemento do rato reinicia o contador de inactividade
        scene.addEventFilter(KeyEvent.ANY, this::actividade);
        scene.addEventFilter(MouseEvent.MOUSE_PRESSED, this::actividade);
        scene.addEventFilter(MouseEvent.MOUSE_MOVED, this::actividade);
        inactividade.setOnFinished(e -> {
            if (Sesion.actual() != null && !Sesion.actual().anonimo()) {
                pecharSesion();
                Platform.runLater(() -> Ui.info(
                        tr("A sesión pechouse tras {0} minutos sen actividade.", MINUTOS_INACTIVIDADE)));
            }
        });

        stage.setScene(scene);
        stage.setMinWidth(960);
        stage.setMinHeight(620);
        Image icona = icona();
        if (icona != null) {
            stage.getIcons().add(icona);
        }
        amosarLogin();
        stage.show();
    }

    // ------------------------------------------------------------- idioma

    /**
     * Idioma ao arrancar: o gardado polo usuario, o do instalador ou, se non hai ningún
     * (Linux, macOS ou primeiro arranque), pregúntase. O español vén seleccionado por defecto.
     */
    private void escollerIdiomaInicial() {
        var inicial = I18n.idiomaInicial();
        if (inicial.isPresent()) {
            I18n.establecer(inicial.get());
            return;
        }
        I18n.establecer(Idioma.POR_DEFECTO);
        ChoiceDialog<Idioma> d = new ChoiceDialog<>(Idioma.POR_DEFECTO, Idioma.values());
        d.setTitle(NOME);
        d.setHeaderText(tr("Benvida/o a {0}", NOME));
        d.setContentText(tr("Idioma do programa:"));
        Image icona = icona();
        if (icona != null) {
            ImageView iv = new ImageView(icona);
            iv.setFitWidth(48);
            iv.setPreserveRatio(true);
            d.setGraphic(iv);
        }
        d.getDialogPane().getButtonTypes().setAll(new ButtonType(tr("Aceptar"), ButtonBar.ButtonData.OK_DONE));
        Idioma escollido = d.showAndWait().orElse(Idioma.POR_DEFECTO);
        I18n.establecer(escollido);
        I18n.gardar(escollido);
    }

    /** Cambia o idioma e reconstrúe a pantalla actual (mantendo a sesión e o separador). */
    private void cambiarIdioma(Idioma idioma) {
        if (idioma == I18n.actual()) {
            return;
        }
        I18n.establecer(idioma);
        I18n.gardar(idioma);
        Platform.runLater(() -> {
            Usuario u = Sesion.actual();
            if (u == null) {
                amosarLogin();
                return;
            }
            int tab = tabs == null ? 0 : tabs.getSelectionModel().getSelectedIndex();
            scene.setRoot(construirPrincipal(u));
            tabs.getSelectionModel().select(Math.max(0, tab));
            actualizarTitulo();
        });
    }

    private Menu menuIdioma() {
        Menu m = new Menu(tr("Idioma"), Iconas.IDIOMA.nodo());
        ToggleGroup g = new ToggleGroup();
        for (Idioma i : Idioma.values()) {
            RadioMenuItem r = new RadioMenuItem(i.nome);
            r.setToggleGroup(g);
            r.setSelected(i == I18n.actual());
            r.setOnAction(e -> cambiarIdioma(i));
            m.getItems().add(r);
        }
        return m;
    }

    // ------------------------------------------------------------- sesión

    private void actividade(Event e) {
        if (Sesion.actual() != null && !Sesion.actual().anonimo()) {
            inactividade.playFromStart();
        }
    }

    /**
     * Cambiar de pantalla altera os atallos de teclado da escena. Se se fai
     * dentro dun evento de teclado (Intro no botón por defecto, Ctrl+L...)
     * JavaFX lanza ConcurrentModificationException, porque está a percorrer
     * eses mesmos atallos. Por iso os cambios de pantalla adíanse con runLater.
     */
    private void pecharSesion() {
        Platform.runLater(this::amosarLogin);
    }

    private void entrar(Usuario u) {
        Platform.runLater(() -> Ui.safe(() -> entrarAgora(u)));
    }

    private void amosarLogin() {
        Sesion.pechar();
        inactividade.stop();
        scene.getAccelerators().clear();
        tabs = null;
        scene.setRoot(new LoginView(this::entrar, this::cambiarIdioma));
        stage.setTitle(tr("{0} — Iniciar sesión", NOME));
    }

    private void entrarAgora(Usuario u) {
        Sesion.iniciar(u);
        if (u.cambiarContrasinal() && !cambiarContrasinalObrigatorio(u)) {
            amosarLogin();
            return;
        }
        scene.setRoot(construirPrincipal(u));
        actualizarTitulo();
        if (!u.anonimo()) {
            inactividade.playFromStart();
        }
        refrescar(tabs.getSelectionModel().getSelectedItem());
    }

    private boolean cambiarContrasinalObrigatorio(Usuario u) {
        var r = new ContrasinalDialog(tr("Cambiar contrasinal"),
                tr("Ola, {0}. Debe escoller un contrasinal novo antes de continuar.", u.nome()), true)
                .showAndWait();
        if (r.isEmpty()) {
            return false;
        }
        try {
            new UsuarioDao().cambiarContrasinal(u.id(), r.get()[0], r.get()[1]);
            return true;
        } catch (RuntimeException e) {
            Ui.aviso(e.getMessage());
            return cambiarContrasinalObrigatorio(u);
        } finally {
            Contrasinal.limpar(r.get()[0]);
            Contrasinal.limpar(r.get()[1]);
        }
    }

    private void cambiarContrasinal() {
        Usuario u = Sesion.actual();
        if (u == null || u.anonimo()) {
            return;
        }
        new ContrasinalDialog(tr("Cambiar contrasinal"), u.nome(), true).showAndWait().ifPresent(r -> {
            try {
                new UsuarioDao().cambiarContrasinal(u.id(), r[0], r[1]);
                Ui.info(tr("Contrasinal cambiado."));
            } finally {
                Contrasinal.limpar(r[0]);
                Contrasinal.limpar(r[1]);
            }
        });
    }

    // ------------------------------------------------------ xanela principal

    private BorderPane construirPrincipal(Usuario u) {
        tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        scene.getAccelerators().clear();
        Usuario.Rol rol = u.rol();
        if (rol.xestiona()) {
            engadirTab(tr("Empréstimos"), Iconas.EMPRESTIMOS, new EmprestimosView(), KeyCode.F2);
            engadirTab(tr("Catálogo"), Iconas.CATALOGO, new CatalogoView(), KeyCode.F3);
            engadirTab(tr("Lectores"), Iconas.LECTORES, new LectoresView(), KeyCode.F4);
        }
        engadirTab(tr("Consulta"), Iconas.CONSULTA, new OpacView(), KeyCode.F5);
        if (rol.xestiona()) {
            engadirTab(tr("Listaxes"), Iconas.LISTAXES, new ListaxesView(), KeyCode.F6);
        }
        if (rol.administra()) {
            engadirTab(tr("Utilidades"), Iconas.UTILIDADES, new UtilidadesView(this::actualizarTitulo), KeyCode.F7);
            engadirTab(tr("Usuarios"), Iconas.USUARIOS, new UsuariosView(), KeyCode.F8);
        }
        tabs.getSelectionModel().selectedItemProperty().addListener((o, a, t) -> refrescar(t));

        BorderPane root = new BorderPane();
        root.setTop(menu(u));
        root.setCenter(tabs);
        HBox barraEstado = new HBox(estado);
        barraEstado.getStyleClass().add("barra-estado");
        root.setBottom(barraEstado);
        return root;
    }

    private void engadirTab(String titulo, Iconas icona, Node vista, KeyCode atallo) {
        Tab t = new Tab(titulo + "  (" + atallo.getName() + ")", vista);
        t.setGraphic(icona.nodo(18));
        tabs.getTabs().add(t);
        scene.getAccelerators().put(new KeyCodeCombination(atallo), () -> tabs.getSelectionModel().select(t));
    }

    private void refrescar(Tab t) {
        if (t != null && t.getContent() instanceof Refrescable r) {
            r.refrescar();
        }
    }

    private void actualizarTitulo() {
        Usuario u = Sesion.actual();
        stage.setTitle(NOME + " — " + new ConfigDao().nomeBiblioteca());
        String sesion = u == null ? "" : tr("Sesión: {0} ({1})", u.nomeVisible(), u.rol().etiqueta()) + "   ·   ";
        estado.setText(sesion + tr("Base de datos: {0}", Database.getPath()));
        if (tabs != null) {
            refrescar(tabs.getSelectionModel().getSelectedItem());
        }
    }

    private MenuBar menu(Usuario u) {
        Menu arquivo = new Menu(tr("Arquivo"));
        MenuItem sair = new MenuItem(tr("Saír"));
        sair.setAccelerator(new KeyCodeCombination(KeyCode.Q, KeyCombination.SHORTCUT_DOWN));
        sair.setOnAction(e -> Platform.exit());
        arquivo.getItems().add(sair);

        Menu sesion = new Menu(tr("Sesión"));
        MenuItem info = new MenuItem(u.nomeVisible() + " · " + u.rol().etiqueta());
        info.setDisable(true);
        sesion.getItems().add(info);
        if (!u.anonimo()) {
            MenuItem cambiar = new MenuItem(tr("Cambiar contrasinal…"), Iconas.CHAVE.nodo());
            cambiar.setOnAction(e -> Ui.safe(this::cambiarContrasinal));
            sesion.getItems().add(cambiar);
        }
        MenuItem pechar = new MenuItem(tr("Pechar sesión"), Iconas.SAIR.nodo());
        pechar.setAccelerator(new KeyCodeCombination(KeyCode.L, KeyCombination.SHORTCUT_DOWN));
        pechar.setOnAction(e -> pecharSesion());
        sesion.getItems().addAll(new SeparatorMenuItem(), pechar);

        Menu axuda = new Menu(tr("Axuda"));
        MenuItem atallos = new MenuItem(tr("Atallos de teclado"));
        atallos.setOnAction(e -> Ui.info(String.join("\n",
                "F2   " + tr("Empréstimos e devolucións"),
                "F3   " + tr("Catálogo"),
                "F4   " + tr("Lectores"),
                "F5   " + tr("Consulta"),
                "F6   " + tr("Listaxes"),
                "F7   " + tr("Utilidades (administración)"),
                "F8   " + tr("Usuarios (administración)"),
                "Ctrl+L   " + tr("Pechar sesión"),
                "",
                tr("Nos campos de lector e rexistro pódese premer Intro (compatible con lectores de código de barras)."),
                tr("Dobre clic nunha fila para editala."),
                "",
                tr("A sesión do persoal péchase soa tras {0} minutos sen actividade.", MINUTOS_INACTIVIDADE))));
        MenuItem acerca = new MenuItem(tr("Acerca de {0}", NOME));
        acerca.setOnAction(e -> acercaDe());
        axuda.getItems().addAll(atallos, acerca);
        return new MenuBar(arquivo, sesion, menuIdioma(), axuda);
    }

    private void acercaDe() {
        Alert a = new Alert(Alert.AlertType.INFORMATION, "", Ui.aceptar());
        a.initOwner(stage);
        a.setTitle(tr("Acerca de"));
        a.setHeaderText(NOME + " " + VERSION + "\n" + new ConfigDao().lema());
        Image icona = icona();
        if (icona != null) {
            ImageView iv = new ImageView(icona);
            iv.setFitWidth(64);
            iv.setPreserveRatio(true);
            a.setGraphic(iv);
        }
        a.setContentText(tr("MEIGA é un proxecto de informatización e creación de redes de bibliotecas.")
                + "\n\n" + tr("Coa tecnoloxía de: {0}", "JavaFX " + System.getProperty("javafx.runtime.version", "?")
                + " · Java " + System.getProperty("java.version") + " · SQLite")
                + "\n\n" + tr("Idioma: {0}", I18n.actual().nome)
                + "\n\n" + tr("Directorio da base de datos:") + "\n" + Database.getPath());
        a.showAndWait();
    }

    private Image icona() {
        try (InputStream in = getClass().getResourceAsStream("/icon.png")) {
            return in == null ? null : new Image(in);
        } catch (IOException e) {
            return null;
        }
    }

    private static String lerVersion() {
        try (InputStream in = App.class.getResourceAsStream("/meiga.properties")) {
            if (in != null) {
                Properties p = new Properties();
                p.load(in);
                String v = p.getProperty("version", "");
                if (!v.isBlank() && !v.startsWith("${")) {
                    return v;
                }
            }
        } catch (IOException ignored) {
            // sen ficheiro de versión
        }
        return "dev";
    }

    public static void main(String[] args) {
        launch(args);
    }
}
