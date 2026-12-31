package gal.biblioteca.db;

/** Erro de acceso a datos ou de regra de negocio, con mensaxe para o usuario. */
public class DataException extends RuntimeException {
    public DataException(String message) {
        super(message);
    }

    public DataException(String message, Throwable cause) {
        super(message, cause);
    }
}
