package gal.biblioteca.ui;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.model.Lector;
import javafx.application.Platform;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

import java.util.List;

public class LectorDialog extends Dialog<Lector> {

    /**
     * @param escolar se é false non se mostran curso nin grupo (consérvanse os valores que houber)
     */
    public LectorDialog(Lector l, String numeroSuxerido, List<String> cursos, boolean escolar) {
        boolean novo = l == null;
        setTitle(novo ? tr("Novo lector") : tr("Editar lector"));
        setHeaderText(novo ? tr("Alta de lector") : l.nomeCompleto());
        initOwner(Ui.owner());

        Formulario form = new Formulario();
        TextField numero = form.engadir(tr("Nº de lector *"), new TextField(novo ? numeroSuxerido : l.numero()));
        TextField nome = form.engadir(tr("Nome *"), new TextField(novo ? "" : l.nome()));
        TextField apelidos = form.engadir(tr("Apelidos"), new TextField(novo ? "" : l.apelidos()));
        String[] tipos = Lector.tipos(escolar);
        ComboBox<String> tipo = form.engadir(tr("Tipo"), Ui.comboTraducido(tipos, true));
        if (!novo && l.tipo() != null && !tipo.getItems().contains(l.tipo())) {
            tipo.getItems().add(l.tipo());
        }
        tipo.setValue(novo ? tipos[0] : l.tipo());
        ComboBox<String> curso = new ComboBox<>();
        curso.setEditable(true);
        curso.getItems().addAll(cursos);
        curso.setValue(novo ? "" : l.curso());
        TextField grupo = new TextField(novo ? "" : l.grupo());
        if (escolar) {
            form.engadir(tr("Curso"), curso);
            form.engadir(tr("Grupo"), grupo);
        }
        TextField email = form.engadir(tr("Correo electrónico"), new TextField(novo ? "" : l.email()));
        TextField telefono = form.engadir(tr("Teléfono"), new TextField(novo ? "" : l.telefono()));
        TextArea notas = form.engadir(tr("Notas"), new TextArea(novo ? "" : l.notas()));
        notas.setPrefRowCount(3);
        CheckBox baixa = new CheckBox(tr("Lector de baixa"));
        if (!novo) {
            form.engadir("", baixa);
            baixa.setSelected(l.baixa());
        }

        ButtonType ok = new ButtonType(tr("Gardar"), ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(ok, Ui.cancelar());
        getDialogPane().setContent(form);
        getDialogPane().lookupButton(ok).disableProperty()
                .bind(numero.textProperty().isEmpty().or(nome.textProperty().isEmpty()));
        Platform.runLater(nome::requestFocus);

        setResultConverter(bt -> {
            if (bt != ok) {
                return null;
            }
            String c = curso.getEditor().getText();
            return new Lector(novo ? 0 : l.id(), numero.getText(), nome.getText(), apelidos.getText(),
                    Ui.valor(tipo), c, grupo.getText(), email.getText(), telefono.getText(), notas.getText(),
                    baixa.isSelected(), novo ? null : l.dataAlta(), novo ? 0 : l.emprestimosActivos());
        });
    }
}
