package app.ritmo.aplicacaoritmo.controllers;

import app.ritmo.aplicacaoritmo.dto.RedefinirSenhaDTO;
import app.ritmo.aplicacaoritmo.exceptions.NegocioException;
import app.ritmo.aplicacaoritmo.exceptions.EnvioEmailException;
import app.ritmo.aplicacaoritmo.services.VerificacaoContaService;
import app.ritmo.aplicacaoritmo.services.CadastroService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequiredArgsConstructor
@Slf4j
public class VerificacaoContaController {
    private final VerificacaoContaService verificacaoService;
    private final CadastroService cadastroService;

    @GetMapping("/confirmar-email")
    public String exibirConfirmacao(@RequestParam String token, Model model) {
        model.addAttribute("token", token);
        return "confirmar-email";
    }

    @PostMapping("/confirmar-email")
    public String confirmarEmail(@RequestParam String token, Model model) {
        try {
            verificacaoService.confirmarEmail(token);
            model.addAttribute("confirmado", true);
        } catch (NegocioException ex) {
            model.addAttribute("erro", ex.getMessage());
        }
        return "confirmar-email";
    }

    @GetMapping("/reenviar-confirmacao")
    public String formularioReenvio() {
        return "reenviar-confirmacao";
    }

    @PostMapping("/reenviar-confirmacao")
    public String reenviarConfirmacao(@RequestParam(required = false) String email, Model model) {
        try {
            cadastroService.reenviarConfirmacaoEmail(email);
        } catch (EnvioEmailException ex) {
            log.warn("Não foi possível solicitar o reenvio da confirmação de e-mail.");
        }
        model.addAttribute("solicitacaoRecebida", true);
        return "reenviar-confirmacao";
    }

    @GetMapping("/recuperar-senha")
    public String formularioRecuperacao() {
        return "recuperar-senha";
    }

    @PostMapping("/recuperar-senha")
    public String solicitarRecuperacao(@RequestParam(required = false) String email, Model model) {
        try {
            verificacaoService.solicitarRecuperacao(email);
        } catch (EnvioEmailException ex) {
            log.warn("Não foi possível enviar o e-mail de recuperação de senha.");
        }
        model.addAttribute("solicitacaoRecebida", true);
        return "recuperar-senha";
    }

    @GetMapping("/redefinir-senha")
    public String formularioRedefinicao(
            @RequestParam String token,
            Model model
    ) {
        model.addAttribute("redefinirSenhaDTO", new RedefinirSenhaDTO(token, "", ""));
        return "redefinir-senha";
    }

    @PostMapping("/redefinir-senha")
    public String redefinirSenha(
            @Valid @ModelAttribute("redefinirSenhaDTO") RedefinirSenhaDTO dto,
            BindingResult result,
            Model model
    ) {
        if (result.hasErrors()) {
            return "redefinir-senha";
        }
        try {
            verificacaoService.redefinirSenha(dto);
            model.addAttribute("redefinida", true);
            return "redefinir-senha";
        } catch (NegocioException ex) {
            model.addAttribute("erro", ex.getMessage());
            return "redefinir-senha";
        }
    }
}
