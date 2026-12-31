package gal.biblioteca.ui;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.auth.Contrasinal;
import gal.biblioteca.auth.Sesion;
import gal.biblioteca.dao.UsuarioDao;
import gal.biblioteca.model.Usuario;
import javafx.collections.FXCollections;
import javafx.event.ActionEvent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Xestión das contas do persoal (só administración). */
public class UsuariosView extends BorderPane implements Refrescable {

    private final UsuarioDao dao = new UsuarioDao();
    private final TableView<Usuario> taboa = new TableView<>();

    public UsuariosView() {
        taboa.getColumns().add(Ui.col(tr("Usuario"), Usuario::usuario, 140));
        taboa.getColumns().add(Ui.col(tr("Nome"), Usuario::nome, 220));
        taboa.getColumns().add(Ui.col(tr("Rol"), (Usuario u) -> u.rol().etiqueta(), 130));
        taboa.getColumns().add(Ui.col(tr("Permisos"), (Usuario u) -> u.rol().descricion(), 340));
        taboa.getColumns().add(Ui.col(tr("Activo"), (Usuario u) -> u.activo() ? tr("Si") : tr("Non"), 60));
        taboa.getColumns().add(Ui.col(tr("Último acceso"), Usuario::ultimoAcceso, 150));
        taboa.setRowFactory(tv -> {
            TableRow<Usuario> row = new TableRow<>() {
                @Override
                protected void updateItem(Usuario u, boolean empty) {
                    super.updateItem(u, empty);
                    getStyleClass().remove("fila-baixa");
                    if (!empty && u != null && !u.activo()) {
                        getStyleClass().add("fila-baixa");
                    }
                }
            };
            row.setOnMouseClicked(ev -> {
                if (ev.getClickCount() == 2 && !row.isEmpty()) {
                    Ui.safe(this::editar);
                }
            });
            return row;
        });

        Button novo = Ui.boton(tr("Novo usuario"), Iconas.ENGADIR, this::novo);
        novo.getStyleClass().add("primario");
        Button editar = Ui.boton(tr("Editar"), Iconas.EDITAR, this::editar);
        Button restablecer = Ui.boton(tr("Restablecer contrasinal"), Iconas.CHAVE, this::restablecer);
        Button eliminar = Ui.boton(tr("Eliminar"), Iconas.ELIMINAR, this::eliminar);
        var sen = taboa.getSelectionModel().selectedItemProperty().isNull();
        editar.disableProperty().bind(sen);
        restablecer.disableProperty().bind(sen);
        eliminar.disableProperty().bind(sen);

        Label nota = new Label(tr("As contas de «Consulta» só poden buscar no catálogo. Para un posto de consulta do alumnado tamén se pode usar a «Consulta pública» da pantalla de inicio, que non precisa contrasinal."));
        nota.setWrapText(true);
        nota.getStyleClass().add("axuda");

        VBox v = new VBox(Ui.barra(Ui.titulo(tr("Usuarios do programa")), Ui.espazo(), novo, editar, restablecer,
                eliminar), taboa, Ui.barra(nota));
        VBox.setVgrow(taboa, Priority.ALWAYS);
        setCenter(v);
    }

    @Override
    public void refrescar() {
        Ui.safe(() -> taboa.setItems(FXCollections.observableArrayList(dao.listar())));
    }

    private void novo() {
        Dialog<Boolean> d = new Dialog<>();
        d.setTitle(tr("Novo usuario"));
        d.setHeaderText(tr("Nova conta de persoal"));
        d.initOwner(Ui.owner());
        d.setGraphic(Iconas.USUARIOS.nodo(32));
        Formulario f = new Formulario();
        TextField usuario = f.engadir(tr("Usuario *"), new TextField());
        usuario.setPromptText(tr("p. ex. mvarela"));
        TextField nome = f.engadir(tr("Nome *"), new TextField());
        ComboBox<Usuario.Rol> rol = f.engadir(tr("Rol"), new ComboBox<>());
        rol.getItems().addAll(Usuario.Rol.values());
        rol.setValue(Usuario.Rol.BIBLIOTECA);
        Label desc = f.engadir("", new Label(Usuario.Rol.BIBLIOTECA.descricion()));
        desc.getStyleClass().add("axuda");
        rol.valueProperty().addListener((o, a, n) -> desc.setText(n.descricion()));
        PasswordField c1 = f.engadir(tr("Contrasinal inicial *"), new PasswordField());
        PasswordField c2 = f.engadir(tr("Repita o contrasinal"), new PasswordField());
        CheckBox cambiar = f.engadir("", new CheckBox(tr("Debe cambiar o contrasinal ao entrar")));
        cambiar.setSelected(true);

        ButtonType ok = new ButtonType(tr("Crear"), ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(ok, Ui.cancelar());
        d.getDialogPane().setContent(f);
        d.getDialogPane().lookupButton(ok).disableProperty().bind(usuario.textProperty().isEmpty()
                .or(nome.textProperty().isEmpty()).or(c1.textProperty().isEmpty()));
        d.getDialogPane().lookupButton(ok).addEventFilter(ActionEvent.ACTION, ev -> {
            if (!c1.getText().equals(c2.getText())) {
                Ui.aviso(tr("Os contrasinais non coinciden."));
                ev.consume();
                return;
            }
            char[] c = c1.getText().toCharArray();
            try {
                dao.crear(usuario.getText(), nome.getText(), rol.getValue(), c, cambiar.isSelected());
            } catch (RuntimeException ex) {
                Ui.aviso(ex.getMessage());
                ev.consume();
            } finally {
                Contrasinal.limpar(c);
            }
        });
        d.setResultConverter(bt -> bt == ok);
        d.showAndWait();
        refrescar();
    }

    private void editar() {
        Usuario u = taboa.getSelectionModel().getSelectedItem();
        if (u == null) {
            return;
        }
        Dialog<Usuario> d = new Dialog<>();
        d.setTitle(tr("Editar usuario"));
        d.setHeaderText(u.usuario());
        d.initOwner(Ui.owner());
        Formulario f = new Formulario();
        TextField usuario = f.engadir(tr("Usuario *"), new TextField(u.usuario()));
        TextField nome = f.engadir(tr("Nome *"), new TextField(u.nome()));
        ComboBox<Usuario.Rol> rol = f.engadir(tr("Rol"), new ComboBox<>());
        rol.getItems().addAll(Usuario.Rol.values());
        rol.setValue(u.rol());
        CheckBox activo = f.engadir("", new CheckBox(tr("Conta activa")));
        activo.setSelected(u.activo());
        boolean propio = Sesion.actual() != null && Sesion.actual().id() == u.id();
        if (propio) {
            rol.setDisable(true);
            activo.setDisable(true);
            f.engadir("", new Label(tr("Non pode cambiar o rol nin desactivar a súa propia conta.")));
        }
        ButtonType ok = new ButtonType(tr("Gardar"), ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(ok, Ui.cancelar());
        d.getDialogPane().setContent(f);
        d.setResultConverter(bt -> bt == ok
                ? new Usuario(u.id(), usuario.getText(), nome.getText(), rol.getValue(), activo.isSelected(),
                u.cambiarContrasinal(), u.ultimoAcceso())
                : null);
        d.showAndWait().ifPresent(n -> {
            dao.actualizar(n);
            refrescar();
        });
    }

    private void restablecer() {
        Usuario u = taboa.getSelectionModel().getSelectedItem();
        if (u == null) {
            return;
        }
        new ContrasinalDialog(tr("Restablecer contrasinal"),
                tr("Novo contrasinal para {0}.\nTerá que cambialo a próxima vez que entre.", u.usuario()), false)
                .showAndWait().ifPresent(r -> {
                    try {
                        dao.restablecerContrasinal(u.id(), r[1]);
                    } finally {
                        Contrasinal.limpar(r[1]);
                    }
                    Ui.info(tr("Contrasinal restablecido."));
                    refrescar();
                });
    }

    private void eliminar() {
        Usuario u = taboa.getSelectionModel().getSelectedItem();
        if (u != null && Ui.confirmar(tr("Eliminar a conta «{0}»?\n\nOs empréstimos que rexistrou consérvanse. Se prefire, pode desactivala en «Editar».", u.usuario()))) {
            dao.eliminar(u);
            refrescar();
        }
    }
}
