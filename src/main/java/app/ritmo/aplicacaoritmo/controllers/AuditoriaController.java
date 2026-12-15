package app.ritmo.aplicacaoritmo.controllers;

import app.ritmo.aplicacaoritmo.domain.AcaoAuditoria;
import app.ritmo.aplicacaoritmo.infra.security.SecurityUtils;
import app.ritmo.aplicacaoritmo.infra.security.RevelacaoEmailRateLimiter;
import app.ritmo.aplicacaoritmo.services.AuditoriaService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.util.Map;

@Controller
@RequestMapping("/admin/auditorias")
@RequiredArgsConstructor
public class AuditoriaController {

    private final AuditoriaService auditoriaService;
    private final SecurityUtils securityUtils;
    private final RevelacaoEmailRateLimiter revelacaoEmailRateLimiter;

    @GetMapping
    public String listar(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(defaultValue = "0") int page,
            Model model
    ) {
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            model.addAttribute("auditorias", org.springframework.data.domain.Page.empty());
            model.addAttribute("erroFiltro", "A data inicial não pode ser posterior à data final.");
        } else {
            model.addAttribute(
                    "auditorias",
                    auditoriaService.pesquisar(email, inicio, fim, PageRequest.of(Math.max(page, 0), 25))
            );
        }

        model.addAttribute("email", email);
        model.addAttribute("inicio", inicio);
        model.addAttribute("fim", fim);
        model.addAttribute("paginaAtiva", "auditorias");

        String filtros = "email=" + (email == null || email.isBlank() ? "todos" : "informado")
                + ", inicio=" + (inicio == null ? "-" : inicio)
                + ", fim=" + (fim == null ? "-" : fim)
                + ", pagina=" + page;
        auditoriaService.registrarComDetalhes(
                securityUtils.getUsuarioLogado().getEmail(),
                AcaoAuditoria.CONSULTAR_AUDITORIAS,
                "Administrador consultou os registros de auditoria.",
                filtros,
                null,
                null,
                null
        );

        return "admin/auditorias";
    }

    @PostMapping("/{auditoriaId}/revelar-email")
    @ResponseBody
    public ResponseEntity<Map<String, String>> revelarEmail(@PathVariable Long auditoriaId) {
        var administrador = securityUtils.getUsuarioLogado();
        revelacaoEmailRateLimiter.verificar(administrador.getId());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(Map.of("email", auditoriaService.revelarEmail(
                        auditoriaId, administrador.getEmail())));
    }
}
