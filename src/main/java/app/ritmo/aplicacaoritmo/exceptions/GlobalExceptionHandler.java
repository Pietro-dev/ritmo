package app.ritmo.aplicacaoritmo.exceptions;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.http.ResponseEntity;
import app.ritmo.aplicacaoritmo.infra.security.RevelacaoEmailRateLimiter;

@ControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(RevelacaoEmailRateLimiter.LimiteAtingidoException.class)
    public ResponseEntity<Void> handleLimiteRevelacao() {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", "60")
                .build();
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ModelAndView handleAccessDeniedException(AccessDeniedException ex) {
        log.warn("Acesso negado: {}", ex.getMessage());

        ModelAndView mv = new ModelAndView("erro");
        mv.setStatus(HttpStatus.FORBIDDEN);
        mv.addObject("message", ex.getMessage());
        return mv;
    }

    /*
    * Essa classe vigia todos os controllers.
    * Sempre que um controller, ou um use case disparar uma NegocioException,
    * este componente irá capturar o erro gerando um log de aviso e renderizando a erro.html
    */

    // captura erros de validação e regras do ritmo
    @ExceptionHandler(NegocioException.class)
    public ModelAndView handleNegocioException(NegocioException ex){
        log.warn("Alerta de negócio: {}", ex.getMessage());

        ModelAndView mv = new ModelAndView("erro");
        mv.addObject("message", ex.getMessage());
        return mv;
    }

    // captura qualquer outro erro inesperado
    @ExceptionHandler(Exception.class)
    public ModelAndView handleGenericException(Exception ex){
        log.error("Erro crítico inesperado", ex);

        ModelAndView mv = new ModelAndView("erro");
        mv.addObject("message", "Ocorreu um erro interno inesperado");
        return mv;
    }
}
