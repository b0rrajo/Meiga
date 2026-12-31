package gal.biblioteca.ui;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.auth.Contrasinal;
import gal.biblioteca.dao.ConfigDao;
import gal.biblioteca.dao.UsuarioDao;
import gal.biblioteca.i18n.I18n;
import gal.biblioteca.i18n.Idioma;
import gal.biblioteca.db.DataException;
import gal.biblioteca.model.Usuario;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.io.InputStream;
import java.util.function.Consumer;

/**
 * Pantalla de inicio de sesión. Se a base de datos aínda non ten usuarios,
 * mostra en troques a configuración inicial para crear o primeiro administrador.
 */
public class LoginView extends BorderPane {

    private static final int MAX_INTENTOS = 5;
    private static final int SEGUNDOS_BLOQUEO = 30;

    private final UsuarioDao usuarios = new UsuarioDao();
    private final ConfigDao config = new ConfigDao();
    private final Consumer<Usuario> alEntrar;
    private final Label erro = new Label();
    private int intentosFallidos = 0;

    private final Consumer<Idioma> alCambiarIdioma;

    public LoginView(Consumer<Usuario> alEntrar, Consumer<Idioma> alCambiarIdioma) {
        this.alEntrar = alEntrar;
        this.alCambiarIdioma = alCambiarIdioma;
        getStyleClass().add("login");
        setLeft(panelMarca());
        StackPane centro = new StackPane(usuarios.haiUsuarios() ? formularioLogin() : formularioInicial());
        centro.setPadding(new Insets(40));
        setCenter(centro);
        erro.getStyleClass().add("login-erro");
        erro.setWrapText(true);
    }

    private VBox panelMarca() {
        ImageView logo = new ImageView();
        try (InputStream in = getClass().getResourceAsStream("/logo.png")) {
            if (in != null) {
                logo.setImage(new Image(in));
            }
        } catch (java.io.IOException ignored) {
            // sen logo
        }
        logo.setFitWidth(180);
        logo.setPreserveRatio(true);
        logo.setSmooth(true);
        Label nome = new Label(gal.biblioteca.App.NOME);
        nome.getStyleClass().add("marca-nome");
        Label lema = new Label(config.lema());
        lema.getStyleClass().add("marca-lema");
        Label biblioteca = new Label(config.nomeBiblioteca());
        biblioteca.getStyleClass().add("marca-biblioteca");
        biblioteca.setWrapText(true);
        // Selector de idioma (tamén antes de iniciar sesión)
        javafx.scene.control.ComboBox<Idioma> idioma = new javafx.scene.control.ComboBox<>();
        idioma.getItems().addAll(Idioma.values());
        idioma.setValue(I18n.actual());
        idioma.setOnAction(e -> alCambiarIdioma.accept(idioma.getValue()));
        HBox selIdioma = new HBox(6, Iconas.IDIOMA.nodo(16), idioma);
        selIdioma.setAlignment(Pos.CENTER);
        selIdioma.getStyleClass().add("login-idioma");
        javafx.scene.layout.Region recheo = new javafx.scene.layout.Region();
        VBox.setVgrow(recheo, javafx.scene.layout.Priority.ALWAYS);
        VBox v = new VBox(14, logo, nome, lema, new Separator(), biblioteca, recheo, selIdioma);
        v.setAlignment(Pos.CENTER);
        v.setPadding(new Insets(40));
        v.setPrefWidth(380);
        v.getStyleClass().add("login-marca");
        return v;
    }

    // ------------------------------------------------------------------ login

    private VBox formularioLogin() {
        Label titulo = new Label(tr("Iniciar sesión"));
        titulo.getStyleClass().add("login-titulo");
        TextField usuario = new TextField();
        usuario.setPromptText(tr("Usuario"));
        PasswordField contrasinal = new PasswordField();
        contrasinal.setPromptText(tr("Contrasinal"));
        Button entrar = new Button(tr("Entrar"), Iconas.ENTRAR.nodo());
        entrar.getStyleClass().add("primario");
        entrar.setDefaultButton(true);
        entrar.setMaxWidth(Double.MAX_VALUE);
        entrar.disableProperty().bind(usuario.textProperty().isEmpty().or(contrasinal.textProperty().isEmpty()));

        Runnable intentar = () -> {
            char[] c = contrasinal.getText().toCharArray();
            try {
                var u = usuarios.autenticar(usuario.getText(), c);
                if (u.isPresent()) {
                    intentosFallidos = 0;
                    alEntrar.accept(u.get());
                } else {
                    intentosFallidos++;
                    contrasinal.clear();
                    if (intentosFallidos >= MAX_INTENTOS) {
                        bloquear(entrar, usuario, contrasinal);
                    } else {
                        erro.setText(tr("Usuario ou contrasinal incorrectos."));
                    }
                    contrasinal.requestFocus();
                }
            } finally {
                Contrasinal.limpar(c);
            }
        };
        entrar.setOnAction(e -> Ui.safe(intentar));

        Hyperlink publica = new Hyperlink(tr("Consulta pública do catálogo (sen contrasinal)"));
        publica.setGraphic(Iconas.CONSULTA.nodo(14));
        publica.setOnAction(e -> alEntrar.accept(Usuario.CONSULTA_PUBLICA));

        VBox v = new VBox(12, titulo, new Label(tr("Usuario")), usuario, new Label(tr("Contrasinal")), contrasinal,
                entrar, erro, new Separator(), publica);
        v.setMaxWidth(340);
        v.setAlignment(Pos.CENTER_LEFT);
        v.getStyleClass().add("login-caixa");
        Platform.runLater(usuario::requestFocus);
        return v;
    }

    private void bloquear(Button entrar, TextField usuario, PasswordField contrasinal) {
        entrar.disableProperty().unbind();
        entrar.setDisable(true);
        usuario.setDisable(true);
        contrasinal.setDisable(true);
        int[] restante = {SEGUNDOS_BLOQUEO};
        erro.setText(tr("Demasiados intentos fallidos. Agarde {0} s.", restante[0]));
        Timeline t = new Timeline(new KeyFrame(Duration.seconds(1), ev -> {
            restante[0]--;
            erro.setText(tr("Demasiados intentos fallidos. Agarde {0} s.", restante[0]));
        }));
        t.setCycleCount(SEGUNDOS_BLOQUEO);
        t.setOnFinished(ev -> {
            intentosFallidos = 0;
            usuario.setDisable(false);
            contrasinal.setDisable(false);
            entrar.disableProperty().bind(usuario.textProperty().isEmpty()
                    .or(contrasinal.textProperty().isEmpty()));
            erro.setText("");
            contrasinal.requestFocus();
        });
        t.play();
    }

    // ------------------------------------------------- configuración inicial

    private VBox formularioInicial() {
        Label titulo = new Label(tr("Benvida/o a {0}", gal.biblioteca.App.NOME));
        titulo.getStyleClass().add("login-titulo");
        Label texto = new Label(tr("Antes de comezar, cree a conta de administración. Con ela poderá crear despois as contas do resto do persoal."));
        texto.setWrapText(true);

        TextField biblioteca = new TextField();
        biblioteca.setPromptText(tr("p. ex. Biblioteca do IES Rosalía de Castro"));
        javafx.scene.control.ToggleGroup tipoGrupo = new javafx.scene.control.ToggleGroup();
        javafx.scene.control.RadioButton escolar =
                new javafx.scene.control.RadioButton(tr("Escolar (dentro dun centro educativo)"));
        javafx.scene.control.RadioButton xeral =
                new javafx.scene.control.RadioButton(tr("Pública ou doutro tipo"));
        escolar.setToggleGroup(tipoGrupo);
        xeral.setToggleGroup(tipoGrupo);
        escolar.setSelected(true);
        Label axudaTipo = new Label(tr("O módulo escolar engade curso e grupo aos lectores, os tipos «Alumnado / Profesorado», o cambio de curso e a listaxe por curso. Pódese cambiar despois en Utilidades."));
        axudaTipo.setWrapText(true);
        axudaTipo.getStyleClass().add("axuda");
        escolar.selectedProperty().addListener((o, a, n) -> biblioteca.setPromptText(n
                ? tr("p. ex. Biblioteca do IES Rosalía de Castro") : tr("p. ex. Biblioteca Municipal de Lalín")));
        TextField nome = new TextField();
        nome.setPromptText(tr("p. ex. Marta Varela"));
        TextField usuario = new TextField("admin");
        PasswordField c1 = new PasswordField();
        PasswordField c2 = new PasswordField();
        c1.setPromptText(tr("Mínimo {0} caracteres, con letras e números", Contrasinal.LONXITUDE_MINIMA));

        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(8);
        g.addRow(0, new Label(tr("Tipo de biblioteca")), new VBox(4, escolar, xeral));
        g.add(axudaTipo, 1, 1);
        g.addRow(2, new Label(tr("Nome da biblioteca")), biblioteca);
        g.addRow(3, new Label(tr("O seu nome")), nome);
        g.addRow(4, new Label(tr("Usuario")), usuario);
        g.addRow(5, new Label(tr("Contrasinal")), c1);
        g.addRow(6, new Label(tr("Repita o contrasinal")), c2);
        GridPane.setHgrow(biblioteca, Priority.ALWAYS);

        Button crear = new Button(tr("Crear e entrar"), Iconas.ENTRAR.nodo());
        crear.getStyleClass().add("primario");
        crear.setDefaultButton(true);
        crear.disableProperty().bind(nome.textProperty().isEmpty().or(usuario.textProperty().isEmpty())
                .or(c1.textProperty().isEmpty()));
        crear.setOnAction(e -> {
            if (!c1.getText().equals(c2.getText())) {
                erro.setText(tr("Os contrasinais non coinciden."));
                return;
            }
            char[] c = c1.getText().toCharArray();
            try {
                config.setModuloEscolar(escolar.isSelected());
                if (!biblioteca.getText().isBlank()) {
                    config.set(ConfigDao.NOME_BIBLIOTECA, biblioteca.getText().trim());
                }
                long id = usuarios.crear(usuario.getText(), nome.getText(), Usuario.Rol.ADMIN, c, false);
                alEntrar.accept(usuarios.porId(id).orElseThrow());
            } catch (DataException ex) {
                erro.setText(ex.getMessage());
            } finally {
                Contrasinal.limpar(c);
            }
        });

        HBox botons = new HBox(crear);
        VBox v = new VBox(14, titulo, texto, g, botons, erro);
        v.setMaxWidth(520);
        v.getStyleClass().add("login-caixa");
        Platform.runLater(nome::requestFocus);
        return v;
    }
}
