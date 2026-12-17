package app.ritmo.aplicacaoritmo.infra.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EmailMaskTest {
    @Test
    void ocultaNomeEProvedor() {
        assertEquals("p***@***.com", EmailMask.mask(" Pessoa@provedor.com "));
        assertEquals("a***@***.br", EmailMask.mask("a@provedor.com.br"));
        assertEquals("a***@***", EmailMask.mask("a@localhost"));
        assertEquals("😀***@***.com", EmailMask.mask("😀@provedor.com"));
    }

    @Test
    void trataEmailsAusentesOuInvalidos() {
        assertEquals("-", EmailMask.mask(null));
        assertEquals("-", EmailMask.mask(" "));
        assertEquals("***", EmailMask.mask("@dominio.com"));
        assertEquals("***", EmailMask.mask("pessoa@"));
        assertEquals("***", EmailMask.mask("pessoa@dominio@outro.com"));
    }
}
