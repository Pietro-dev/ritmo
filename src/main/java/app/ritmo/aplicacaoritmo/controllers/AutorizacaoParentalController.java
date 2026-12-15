package app.ritmo.aplicacaoritmo.controllers;

import app.ritmo.aplicacaoritmo.dto.AceiteParentalDTO;
import app.ritmo.aplicacaoritmo.exceptions.NegocioException;
import app.ritmo.aplicacaoritmo.exceptions.EnvioEmailException;
import app.ritmo.aplicacaoritmo.services.CadastroParentalTokenService;
import app.ritmo.aplicacaoritmo.services.CadastroService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequiredArgsConstructor
public class AutorizacaoParentalController {
    private final CadastroService cadastroService;

    @GetMapping("/autorizar-cadastro")
    public String exibir(
            @RequestParam String token,
            Model model
    ) {
        try {
            var dados = cadastroService.validarTokenParental(token);
            model.addAttribute("nomeCrianca", dados.nome());
            model.addAttribute("aceiteParentalDTO", new AceiteParentalDTO(token, false));
            return "autorizar-cadastro";
        } catch (IllegalArgumentException | NegocioException ex) {
            model.addAttribute("erroAutorizacao", ex.getMessage());
            return "autorizar-cadastro";
        }
    }

    @PostMapping("/autorizar-cadastro")
    public String autorizar(
            @Valid @ModelAttribute("aceiteParentalDTO") AceiteParentalDTO dto,
            BindingResult result,
            HttpServletRequest request,
            Model model
    ) {
        if (dto.token() == null || dto.token().isBlank()) {
            model.addAttribute("erroAutorizacao", "O link de autorização está inválido.");
            return "autorizar-cadastro";
        }
        CadastroParentalTokenService.DadosCadastro dados;
        try {
            dados = cadastroService.validarTokenParental(dto.token());
        } catch (IllegalArgumentException | NegocioException ex) {
            model.addAttribute("erroAutorizacao", ex.getMessage());
            return "autorizar-cadastro";
        }
        model.addAttribute("nomeCrianca", dados.nome());
        if (result.hasErrors()) {
            return "autorizar-cadastro";
        }
        try {
            cadastroService.concluirAutorizacaoParental(dados, request);
            model.addAttribute("autorizado", true);
            return "autorizar-cadastro";
        } catch (NegocioException | EnvioEmailException ex) {
            model.addAttribute("erroAutorizacao", ex.getMessage());
            return "autorizar-cadastro";
        }
    }
}
