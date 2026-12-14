package app.ritmo.aplicacaoritmo.infra.security;

public final class EmailMask {

    private EmailMask() {
    }

    public static String mask(String email) {
        if (email == null || email.isBlank()) {
            return "-";
        }

        String normalizado = email.trim().toLowerCase();
        int separador = normalizado.indexOf('@');
        if (separador <= 0 || separador == normalizado.length() - 1) {
            return "***";
        }

        String local = normalizado.substring(0, separador);
        String dominio = normalizado.substring(separador + 1);
        String localMascarado = local.length() <= 2
                ? local.charAt(0) + "*"
                : local.substring(0, 2) + "***";

        String[] partesDominio = dominio.split("\\.", 2);
        String dominioRaiz = partesDominio.length > 0 ? partesDominio[0] : dominio;
        String sufixo = partesDominio.length > 1 ? "." + partesDominio[1] : "";

        String dominioMascarado = dominioRaiz.length() <= 2
                ? "**"
                : dominioRaiz.substring(0, 2) + "***";

        return localMascarado + "@" + dominioMascarado + sufixo;
    }
}

