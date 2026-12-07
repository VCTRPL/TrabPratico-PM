package br.pucminas.hospital.exception;

import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Converte as exceções da API em respostas HTTP no formato {@link ErroResponse}, sempre com o campo
 * {@code mensagem}:
 * <ul>
 *   <li>400: corpo inválido, campo obrigatório ausente, parâmetro ausente ou com valor inválido,
 *       {@link IllegalArgumentException};</li>
 *   <li>404: {@link RecursoNaoEncontradoException};</li>
 *   <li>409: {@link ConflitoException} e subclasses, como {@link AtendimentoIndisponivelException}
 *       (horário ocupado) e {@link QuartoSemVagasException} (quarto lotado), e conflitos de concorrência;</li>
 *   <li>422: {@link RegraNegocioException} e subclasses, como {@link ProfissionalIncompativelException};</li>
 *   <li>500: qualquer outro erro, sem expor detalhes internos.</li>
 * </ul>
 * Novas exceções de domínio só precisam herdar de uma dessas classes para ganhar a resposta certa.
 */
@RestControllerAdvice
public class TratadorGlobalDeErros extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(TratadorGlobalDeErros.class);

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ResponseEntity<ErroResponse> tratarNaoEncontrado(RecursoNaoEncontradoException ex) {
        return resposta(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(ConflitoException.class)
    public ResponseEntity<ErroResponse> tratarConflito(ConflitoException ex) {
        return resposta(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(RegraNegocioException.class)
    public ResponseEntity<ErroResponse> tratarRegraNegocio(RegraNegocioException ex) {
        return resposta(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErroResponse> tratarArgumentoInvalido(IllegalArgumentException ex) {
        return resposta(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErroResponse> tratarIntegridade(DataIntegrityViolationException ex) {
        return resposta(HttpStatus.CONFLICT, "Operação viola a integridade dos dados: o registro está duplicado ou em uso.");
    }

    /** Duas operações alteraram o mesmo registro ao mesmo tempo (ex.: duas internações na última vaga do quarto). */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ErroResponse> tratarConcorrencia(OptimisticLockingFailureException ex) {
        return resposta(HttpStatus.CONFLICT,
                "O registro foi alterado por outra operação ao mesmo tempo. Atualize a página e tente novamente.");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErroResponse> tratarInesperado(Exception ex) {
        LOG.error("Erro inesperado", ex);
        return resposta(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno no servidor.");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> campos = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(erro -> campos.putIfAbsent(erro.getField(), erro.getDefaultMessage()));
        return ResponseEntity.status(status).body(ErroResponse.de(status.value(), "Dados inválidos.", campos));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return ResponseEntity.status(status)
                .body(ErroResponse.de(status.value(), "Corpo da requisição inválido ou com valores não reconhecidos."));
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(
            MissingServletRequestParameterException ex, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {
        return ResponseEntity.status(status)
                .body(ErroResponse.de(status.value(), "O parâmetro '" + ex.getParameterName() + "' é obrigatório."));
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String nome = ex instanceof MethodArgumentTypeMismatchException mismatch ? mismatch.getName() : ex.getPropertyName();
        return ResponseEntity.status(status)
                .body(ErroResponse.de(status.value(), "Valor inválido para o parâmetro '" + nome + "'."));
    }

    /** Mantém no mesmo formato os demais erros do Spring MVC, como rota inexistente e método não permitido. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String mensagem = body instanceof ProblemDetail detalhe ? detalhe.getDetail() : ex.getMessage();
        return ResponseEntity.status(status).headers(headers).body(ErroResponse.de(status.value(), mensagem));
    }

    private ResponseEntity<ErroResponse> resposta(HttpStatus status, String mensagem) {
        return ResponseEntity.status(status).body(ErroResponse.de(status.value(), mensagem));
    }
}
