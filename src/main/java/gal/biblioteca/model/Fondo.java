package gal.biblioteca.model;

/** Rexistro bibliográfico (obra). Os exemplares físicos van en {@link Exemplar}. */
public record Fondo(
        long id,
        String titulo,
        String autor,
        String editorial,
        String lugar,
        Integer ano,
        String isbn,
        String cdu,
        String materia,
        String idioma,
        String tipo,
        String notas,
        String dataAlta,
        int numExemplares,
        int numDisponibles) {

    public static final String[] TIPOS = /*i18n*/ {
            "Libro", "Revista", "Audiovisual", "Material sonoro", "Recurso electrónico", "Mapa", "Outro"};

    public Fondo withId(long newId) {
        return new Fondo(newId, titulo, autor, editorial, lugar, ano, isbn, cdu, materia, idioma, tipo,
                notas, dataAlta, numExemplares, numDisponibles);
    }

    @Override
    public String toString() {
        return autor == null || autor.isBlank() ? titulo : titulo + " / " + autor;
    }
}
