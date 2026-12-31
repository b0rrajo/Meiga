package gal.biblioteca.model;

public record Lector(
        long id,
        String numero,
        String nome,
        String apelidos,
        String tipo,
        String curso,
        String grupo,
        String email,
        String telefono,
        String notas,
        boolean baixa,
        String dataAlta,
        int emprestimosActivos) {

    /** Tipos de lector cando está activado o módulo escolar. */
    public static final String[] TIPOS_ESCOLAR = /*i18n*/ {"Alumnado", "Profesorado", "Persoal non docente", "Familia", "Outro"};
    /** Tipos de lector para bibliotecas que non son de centros educativos. */
    public static final String[] TIPOS_XERAL = /*i18n*/ {"Adulto", "Infantil", "Xuvenil", "Persoal", "Institución", "Outro"};

    public static String[] tipos(boolean escolar) {
        return escolar ? TIPOS_ESCOLAR : TIPOS_XERAL;
    }

    public String nomeCompleto() {
        return apelidos == null || apelidos.isBlank() ? nome : apelidos + ", " + nome;
    }

    public String cursoGrupo() {
        String c = curso == null ? "" : curso;
        String g = grupo == null ? "" : grupo;
        return (c + " " + g).trim();
    }

    @Override
    public String toString() {
        return numero + " – " + nomeCompleto();
    }
}
