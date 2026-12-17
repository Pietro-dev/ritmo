package app.ritmo.aplicacaoritmo.exceptions;

public class EnvioEmailException extends RuntimeException {
    public EnvioEmailException() {
        super("Não foi possível enviar o e-mail. Tente novamente mais tarde.");
    }
}
