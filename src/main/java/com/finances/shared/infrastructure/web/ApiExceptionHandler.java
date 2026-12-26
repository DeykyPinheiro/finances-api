package com.finances.shared.infrastructure.web;

import com.finances.shared.api.exception.BusinessException;
import com.finances.shared.api.exception.EntityNotFoundException;
import java.util.List;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@ControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

  @Override
  protected ResponseEntity<Object> handleExceptionInternal(
      Exception ex,
      Object body,
      HttpHeaders headers,
      HttpStatusCode statusCode,
      WebRequest request) {
    Object responseBody = body;
    if (responseBody == null) {
      responseBody =
          Problem.builder().title(statusCode.toString()).status(statusCode.value()).build();
    } else if (responseBody instanceof String) {
      responseBody = Problem.builder().title(ex.getMessage()).status(statusCode.value()).build();
    }
    return super.handleExceptionInternal(ex, responseBody, headers, statusCode, request);
  }

  @ExceptionHandler(EntityNotFoundException.class)
  public ResponseEntity<Object> handleEntityNotFoundException(
      EntityNotFoundException ex, WebRequest request) {
    HttpStatus status = HttpStatus.NOT_FOUND;
    Problem problem =
        createProblemBuilder(status, ProblemType.RESOURCE_NOT_FOUND, ex.getMessage()).build();
    return handleExceptionInternal(ex, problem, new HttpHeaders(), status, request);
  }

  @ExceptionHandler(BusinessException.class)
  public ResponseEntity<Object> handleBusinessException(BusinessException ex, WebRequest request) {
    HttpStatus status = HttpStatus.BAD_REQUEST;
    Problem problem =
        createProblemBuilder(status, ProblemType.INVALID_DATA, ex.getMessage()).build();
    return handleExceptionInternal(ex, problem, new HttpHeaders(), status, request);
  }

  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    return handleValidationInternal(
        ex, ex.getBindingResult(), headers, HttpStatus.valueOf(status.value()), request);
  }

  // HttpHeaders faz parte da assinatura herdada de ResponseEntityExceptionHandler (Spring).
  @SuppressWarnings("PMD.LooseCoupling")
  private ResponseEntity<Object> handleValidationInternal(
      Exception ex,
      BindingResult bindingResult,
      HttpHeaders headers,
      HttpStatus status,
      WebRequest request) {
    String detail =
        "Um ou mais campos estão inválidos. Faça o preenchimento correto e tente novamente.";
    List<Problem.FieldIssue> issues =
        bindingResult.getAllErrors().stream().map(this::toFieldIssue).toList();
    Problem problem =
        createProblemBuilder(status, ProblemType.INVALID_DATA, detail).objects(issues).build();
    return handleExceptionInternal(ex, problem, headers, status, request);
  }

  private Problem.FieldIssue toFieldIssue(ObjectError error) {
    MessageSource messageSource = getMessageSource();
    String message =
        messageSource == null
            ? error.getDefaultMessage()
            : messageSource.getMessage(error, LocaleContextHolder.getLocale());
    String name =
        error instanceof FieldError fieldError ? fieldError.getField() : error.getObjectName();
    return Problem.FieldIssue.builder().name(name).userMessage(message).build();
  }

  private Problem.ProblemBuilder createProblemBuilder(
      HttpStatus status, ProblemType problemType, String details) {
    return Problem.builder()
        .status(status.value())
        .type(problemType.getUri())
        .title(problemType.getTitle())
        .detail(details);
  }
}
