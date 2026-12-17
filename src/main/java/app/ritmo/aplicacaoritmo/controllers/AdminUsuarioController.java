package app.ritmo.aplicacaoritmo.controllers;

import app.ritmo.aplicacaoritmo.domain.AcaoAuditoria;
import app.ritmo.aplicacaoritmo.domain.StatusCadastro;
import app.ritmo.aplicacaoritmo.dto.InativacaoCadastroInputDTO;
import app.ritmo.aplicacaoritmo.exceptions.NegocioException;
import app.ritmo.aplicacaoritmo.infra.security.SecurityUtils;
import app.ritmo.aplicacaoritmo.infra.security.RevelacaoEmailRateLimiter;
import app.ritmo.aplicacaoritmo.services.AuditoriaService;
import app.ritmo.aplicacaoritmo.services.UsuarioAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;

import java.time.LocalDateTime;

@Controller
@RequiredArgsConstructor
@RequestMapping("/admin/usuarios")
public class AdminUsuarioController {
    private final UsuarioAdminService usuarioAdminService;
    private final AuditoriaService auditoriaService;
    private final SecurityUtils securityUtils;
    private final RevelacaoEmailRateLimiter revelacaoEmailRateLimiter;

    @GetMapping
    public String listar(@RequestParam(required = false) StatusCadastro status, Model model) {
        model.addAttribute("paginaAtiva", "usuarios");
        model.addAttribute("usuarios", usuarioAdminService.listar(status));
        model.addAttribute("statusSelecionado", status);
        model.addAttribute("inativacaoInput", new InativacaoCadastroInputDTO("", null));
        String filtros = "status=" + (status == null ? "todos" : status.name());
        auditoriaService.registrarComDetalhes(
                securityUtils.getUsuarioLogado().getEmail(),
                AcaoAuditoria.VISUALIZAR_USUARIOS,
                "Consultou a listagem de usuários.",
                filtros,
                null,
                null,
                null
        );
        return "admin/usuarios";
    }

    @PostMapping("/{usuarioId}/revelar-email")
    @ResponseBody
    public ResponseEntity<Map<String, String>> revelarEmail(@PathVariable Long usuarioId) {
        revelacaoEmailRateLimiter.verificar(securityUtils.getUsuarioLogado().getId());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(Map.of("email", usuarioAdminService.revelarEmail(usuarioId)));
    }

    @PostMapping("/{usuarioId}/inativar")
    public String inativar(
            @PathVariable Long usuarioId,
            @Valid @ModelAttribute("inativacaoInput") InativacaoCadastroInputDTO dto,
            BindingResult result,
            Model model
    ) {
        if (result.hasErrors()) {
            model.addAttribute("erroUsuario", result.getAllErrors().get(0).getDefaultMessage());
            model.addAttribute("paginaAtiva", "usuarios");
            model.addAttribute("usuarios", usuarioAdminService.listar(null));
            model.addAttribute("usuarioSelecionadoId", usuarioId);
            model.addAttribute("statusSelecionado", null);
            return "admin/usuarios";
        }
        try {
            usuarioAdminService.inativar(usuarioId, dto);
            return "redirect:/admin/usuarios?atualizado";
        } catch (NegocioException ex) {
            model.addAttribute("erroUsuario", ex.getMessage());
            model.addAttribute("paginaAtiva", "usuarios");
            model.addAttribute("usuarios", usuarioAdminService.listar(null));
            model.addAttribute("statusSelecionado", null);
            return "admin/usuarios";
        }
    }

    @PostMapping("/{usuarioId}/reativar")
    public String reativar(@PathVariable Long usuarioId, Model model) {
        try {
            usuarioAdminService.reativar(usuarioId);
            return "redirect:/admin/usuarios?atualizado";
        } catch (NegocioException ex) {
            model.addAttribute("erroUsuario", ex.getMessage());
            model.addAttribute("paginaAtiva", "usuarios");
            model.addAttribute("usuarios", usuarioAdminService.listar(null));
            model.addAttribute("statusSelecionado", null);
            return "admin/usuarios";
        }
    }

    @PostMapping("/{usuarioId}/promover")
    public String promover(@PathVariable Long usuarioId, Model model) {
        try {
            usuarioAdminService.promover(usuarioId);
            return "redirect:/admin/usuarios?atualizado";
        } catch (NegocioException ex) {
            model.addAttribute("erroUsuario", ex.getMessage());
            model.addAttribute("paginaAtiva", "usuarios");
            model.addAttribute("usuarios", usuarioAdminService.listar(null));
            model.addAttribute("statusSelecionado", null);
            return "admin/usuarios";
        }
    }

    @PostMapping("/{usuarioId}/excluir")
    public String excluir(@PathVariable Long usuarioId, Model model) {
        try {
            usuarioAdminService.excluir(usuarioId);
            return "redirect:/admin/usuarios?excluido";
        } catch (NegocioException ex) {
            model.addAttribute("erroUsuario", ex.getMessage());
            model.addAttribute("paginaAtiva", "usuarios");
            model.addAttribute("usuarios", usuarioAdminService.listar(null));
            model.addAttribute("statusSelecionado", null);
            return "admin/usuarios";
        }
    }
}
