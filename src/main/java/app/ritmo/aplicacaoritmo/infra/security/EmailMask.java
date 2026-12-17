package app.ritmo.aplicacaoritmo.infra.security;

import java.util.Locale;

public final class EmailMask {

    private EmailMask() {
    }

    public static String mask(String email) {
        if (email == null || email.isBlank()) {
            return "-";
        }

        String normalizado = email.trim().toLowerCase(Locale.ROOT);
        int separador = normalizado.indexOf('@');
        if (separador <= 0 || separador == normalizado.length() - 1
                || normalizado.indexOf('@', separador + 1) != -1) {
            return "***";
        }

        String dominio = normalizado.substring(separador + 1);
        int ultimoPonto = dominio.lastIndexOf('.');
        String sufixo = ultimoPonto > 0 && ultimoPonto < dominio.length() - 1
                ? dominio.substring(ultimoPonto) : "";
        return normalizado.substring(0, normalizado.offsetByCodePoints(0, 1)) + "***@***" + sufixo;
    }
}
