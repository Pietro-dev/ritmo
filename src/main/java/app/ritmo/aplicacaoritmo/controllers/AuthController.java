package app.ritmo.aplicacaoritmo.controllers;

import app.ritmo.aplicacaoritmo.dto.TriagemEtariaDTO;
import app.ritmo.aplicacaoritmo.dto.UsuarioInputDTO;
import app.ritmo.aplicacaoritmo.exceptions.NegocioException;
import app.ritmo.aplicacaoritmo.exceptions.EnvioEmailException;
import app.ritmo.aplicacaoritmo.services.CadastroService;
import app.ritmo.aplicacaoritmo.services.CadastroParentalTokenService;
import app.ritmo.aplicacaoritmo.services.FraseMotivacionalService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

import java.time.LocalDate;
import java.time.Period;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;

@Controller
@RequiredArgsConstructor
public class AuthController {
    public static final String MENOR_IDENTIFICADO = "MENOR_IDENTIFICADO";
    private static final String CADASTRO_INICIADO = "CADASTRO_INICIADO";
    private static final String COOKIE_TRIAGEM = "cadastro_menor";

    private final CadastroService cadastroService;
    private final FraseMotivacionalService fraseMotivacionalService;
    private final Clock clock;

    @GetMapping("/login")
    public String login(Model model, HttpServletRequest request) {
        model.addAttribute("frase", fraseMotivacionalService.buscarFraseETraduzir().orElse(null));
        Object motivo = request.getSession(false) == null
                ? null
                : request.getSession(false).getAttribute("motivoInativacao");
        if (motivo != null) {
            model.addAttribute("motivoInativacao", motivo);
            request.getSession(false).removeAttribute("motivoInativacao");
        }
        Object inativadoAte = request.getSession(false) == null
                ? null
                : request.getSession(false).getAttribute("inativadoAte");
        if (inativadoAte != null) {
            model.addAttribute("inativadoAte", inativadoAte);
            request.getSession(false).removeAttribute("inativadoAte");
        }
        return "login";
    }

    @GetMapping("/cadastro")
    public String exibirTriagem(Model model, HttpServletRequest request, HttpServletResponse response) {
        EstadoMenor estado = estadoMenor(request, response);
        if (estado == EstadoMenor.CONCLUIDO) {
            return "redirect:/login?verificacaoEnviada";
        }
        if (estado != EstadoMenor.NENHUM) {
            return "redirect:/cadastro/dados";
        }
        model.addAttribute("triagemEtariaDTO", new TriagemEtariaDTO(null));
        return "cadastro";
    }

    @PostMapping("/cadastro/triagem")
    public String processarTriagem(
            @Valid @ModelAttribute("triagemEtariaDTO") TriagemEtariaDTO dto,
            BindingResult result,
            HttpServletRequest request,
            HttpServletResponse response,
            Model model
    ) {
        HttpSession session = request.getSession(true);
        EstadoMenor estado = estadoMenor(request, response);
        if (estado == EstadoMenor.CONCLUIDO) {
            return "redirect:/login?verificacaoEnviada";
        }
        if (estado != EstadoMenor.NENHUM) {
            return "redirect:/cadastro/dados";
        }
        if (!result.hasErrors() && dto.dataNascimento().isAfter(LocalDate.now())) {
            result.rejectValue("dataNascimento", "dataNascimento.futura", "Informe uma data válida.");
        }
        if (result.hasErrors()) {
            return "cadastro";
        }

        boolean menor = Period.between(dto.dataNascimento(), LocalDate.now()).getYears() < 12;
        if (menor) {
            session.setAttribute(MENOR_IDENTIFICADO, true);
            escreverCookie(response, request, "1", CadastroParentalTokenService.VALIDADE);
        } else {
            session.removeAttribute(MENOR_IDENTIFICADO);
        }
        session.setAttribute(CADASTRO_INICIADO, true);
        return "redirect:/cadastro/dados";
    }

    @GetMapping("/cadastro/dados")
    public String exibirDadosCadastro(Model model, HttpServletRequest request, HttpServletResponse response) {

        EstadoMenor estado = estadoMenor(request, response);
        if (estado == EstadoMenor.CONCLUIDO) {
            return "redirect:/login?verificacaoEnviada";
        }
        if (estado == EstadoMenor.PENDENTE) {
            return "cadastro-aguardando";
        }
        HttpSession session = request.getSession(false);
        if (session == null || !Boolean.TRUE.equals(session.getAttribute(CADASTRO_INICIADO))) {
            return "redirect:/cadastro";
        }

        model.addAttribute("usuarioInputDTO", new UsuarioInputDTO("", "", "", "", false));
        model.addAttribute("menorIdentificado", Boolean.TRUE.equals(session.getAttribute(MENOR_IDENTIFICADO)));
        return "cadastro-dados";
    }

    @PostMapping("/cadastro/dados")
    public String cadastrar(
            @Valid @ModelAttribute("usuarioInputDTO") UsuarioInputDTO dto,
            BindingResult result,
            HttpServletRequest request,
            HttpServletResponse response,
            Model model
    ) {
        EstadoMenor estado = estadoMenor(request, response);
        if (estado == EstadoMenor.CONCLUIDO) {
            return "redirect:/login?verificacaoEnviada";
        }
        if (estado == EstadoMenor.PENDENTE) {
            return "redirect:/cadastro/dados";
        }
        HttpSession session = request.getSession(false);
        if (session == null || !Boolean.TRUE.equals(session.getAttribute(CADASTRO_INICIADO))) {
            return "redirect:/cadastro";
        }
        boolean menor = Boolean.TRUE.equals(session.getAttribute(MENOR_IDENTIFICADO));
        if (menor && (dto.emailResponsavel() == null || dto.emailResponsavel().isBlank())) {
            result.rejectValue("emailResponsavel", "emailResponsavel.obrigatorio",
                    "Informe o e-mail do responsável legal.");
        }
        if (!menor && !dto.aceitouTermo()) {
            result.rejectValue("aceitouTermo", "aceitouTermo.obrigatorio",
                    "Você deve aceitar os Termos de Uso e a Política de Privacidade.");
        }
        if (result.hasErrors()) {
            model.addAttribute("menorIdentificado", menor);
            return "cadastro-dados";
        }
        try {
            if (menor) {
                var token = cadastroService.iniciarCadastroParental(dto);
                Duration restante = Duration.between(clock.instant(), token.expiraEm());
                if (restante.isNegative() || restante.isZero()) {
                    limparTriagem(session, request, response);
                    return "redirect:/cadastro";
                }
                escreverCookie(response, request, "p." + token.jti() + "." + token.expiraEm().getEpochSecond(), restante);
                return "redirect:/cadastro/dados";
            }
            cadastroService.iniciarCadastroAdulto(dto);
            limparTriagem(session, request, response);
            return "redirect:/login?verificacaoEnviada";
        } catch (NegocioException | EnvioEmailException ex) {
            result.reject("cadastro.invalido", ex.getMessage());
            model.addAttribute("menorIdentificado", menor);
            return "cadastro-dados";
        }
    }

    private EstadoMenor estadoMenor(HttpServletRequest request, HttpServletResponse response) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (!COOKIE_TRIAGEM.equals(cookie.getName())) {
                    continue;
                }
                String valor = cookie.getValue();
                if ("1".equals(valor)) {
                    marcarMenor(request);
                    return EstadoMenor.TRIAGEM;
                }
                String[] partes = valor.split("\\.");
                if (partes.length == 3 && "p".equals(partes[0])) {
                    UUID jti;
                    long expiracao;
                    try {
                        jti = UUID.fromString(partes[1]);
                        expiracao = Long.parseLong(partes[2]);
                    } catch (IllegalArgumentException ex) {
                        limparTriagem(request.getSession(false), request, response);
                        return EstadoMenor.NENHUM;
                    }
                    if (clock.instant().getEpochSecond() < expiracao) {
                        if (cadastroService.autorizacaoParentalConcluida(jti)) {
                            limparTriagem(request.getSession(false), request, response);
                            return EstadoMenor.CONCLUIDO;
                        }
                        marcarMenor(request);
                        return EstadoMenor.PENDENTE;
                    }
                }
                limparTriagem(request.getSession(false), request, response);
                return EstadoMenor.NENHUM;
            }
        }
        HttpSession session = request.getSession(false);
        if (session != null && Boolean.TRUE.equals(session.getAttribute(MENOR_IDENTIFICADO))) {
            limparTriagem(session, request, response);
        }
        return EstadoMenor.NENHUM;
    }

    private void marcarMenor(HttpServletRequest request) {
        HttpSession session = request.getSession(true);
        session.setAttribute(MENOR_IDENTIFICADO, true);
        session.setAttribute(CADASTRO_INICIADO, true);
    }

    private void limparTriagem(HttpSession session, HttpServletRequest request, HttpServletResponse response) {
        if (session != null) {
            session.removeAttribute(MENOR_IDENTIFICADO);
            session.removeAttribute(CADASTRO_INICIADO);
        }
        escreverCookie(response, request, "", Duration.ZERO);
    }

    private void escreverCookie(HttpServletResponse response, HttpServletRequest request, String valor, Duration duracao) {
        ResponseCookie cookie = ResponseCookie.from(COOKIE_TRIAGEM, valor)
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Lax")
                .path("/")
                .maxAge(duracao)
                .build();
        response.addHeader("Set-Cookie", cookie.toString());
    }

    private enum EstadoMenor {
        NENHUM, TRIAGEM, PENDENTE, CONCLUIDO
    }

    @GetMapping("/termos-de-uso")
    public String termosDeUso() {
        return "termos-de-uso";
    }

    @GetMapping("/politica-de-privacidade")
    public String politicaPrivacidade() {
        return "politica-de-privacidade";
    }
}
