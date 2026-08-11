package com.omerfarukteam.footballteamservice.exception;

import com.omerfarukteam.footballteamservice.logging.LogFields;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(ResourceNotFoundException ex) {
        return clientError(HttpStatus.NOT_FOUND, "Kaynak bulunamadı", ex.getMessage(), ex);
    }

    @ExceptionHandler(SquadRuleViolationException.class)
    public ProblemDetail handleRuleViolation(SquadRuleViolationException ex) {
        return clientError(HttpStatus.CONFLICT, "Kadro kuralı ihlali", ex.getMessage(), ex);
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ProblemDetail handleBusinessRule(BusinessRuleException ex) {
        return clientError(HttpStatus.CONFLICT, "İş kuralı ihlali", ex.getMessage(), ex);
    }

    @ExceptionHandler(InactiveEntityException.class)
    public ProblemDetail handleInactiveEntity(InactiveEntityException ex) {
        return clientError(HttpStatus.CONFLICT, "Pasif kayıt kuralı ihlali", ex.getMessage(), ex);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrity(DataIntegrityViolationException ex) {
        return clientError(HttpStatus.CONFLICT, "Veri bütünlüğü ihlali",
                "Kayıt veritabanı kısıtını ihlal ediyor (benzersizlik veya ilişki kuralı).", ex);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        ProblemDetail pd = clientError(HttpStatus.BAD_REQUEST, "Doğrulama hatası",
                "Geçersiz istek gövdesi", ex);
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(fe -> errors.put(fe.getField(), fe.getDefaultMessage()));
        pd.setProperty("errors", errors);
        return pd;
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "Beklenmeyen bir hata oluştu.");
        pd.setTitle("Sunucu hatası");

        LogFields.with(Map.of(
                LogFields.COMPONENT, LogFields.HTTP,
                LogFields.ERROR_TYPE, ex.getClass().getSimpleName(),
                LogFields.ERROR_KIND, LogFields.SERVER,
                LogFields.HTTP_STATUS, String.valueOf(HttpStatus.INTERNAL_SERVER_ERROR.value())
        ), () -> log.error("İşlenmemiş hata: {}", ex.getMessage(), ex));

        return pd;
    }

    private ProblemDetail clientError(HttpStatus status, String title, String detail, Exception ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setTitle(title);

        LogFields.with(Map.of(
                LogFields.COMPONENT, LogFields.HTTP,
                LogFields.ERROR_TYPE, ex.getClass().getSimpleName(),
                LogFields.ERROR_KIND, LogFields.CLIENT,
                LogFields.HTTP_STATUS, String.valueOf(status.value())
        ), () -> log.warn("{} -> {}", title, detail));

        return pd;
    }
}
