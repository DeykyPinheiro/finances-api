package com.finances.api.exceptionhandler;

import com.finances.domain.exception.EntityNotFoundException;
import java.util.List;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@ControllerAdvice
@Slf4j
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

  @Override
  protected ResponseEntity<Object> handleExceptionInternal(
      Exception ex,
      Object body,
      HttpHeaders headers,
      HttpStatusCode statusCode,
      WebRequest request) {
    if (body == null) {
      body = Problem.builder().title(statusCode.toString()).status(statusCode.value()).build();
    } else if (body instanceof String) {
      body = Problem.builder().title(ex.getMessage()).status(statusCode.value()).build();
    }
    return super.handleExceptionInternal(ex, body, headers, statusCode, request);
  }

  @ExceptionHandler(EntityNotFoundException.class)
  public ResponseEntity<?> handleEntidadeEmUsoException(
      EntityNotFoundException ex, WebRequest request) {

    HttpStatus httpStatus = HttpStatus.NOT_FOUND;
    String details = ex.getMessage();
    Problem problem =
        createProblemBuilder(httpStatus, ProblemType.RESOURCE_NOT_FOUND, details).build();

    return handleExceptionInternal(ex, problem, new HttpHeaders(), httpStatus, request);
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

  @SuppressWarnings("PMD.LooseCoupling")
  private ResponseEntity<Object> handleValidationInternal(
      Exception ex,
      BindingResult bindingResult,
      HttpHeaders headers,
      HttpStatus status,
      WebRequest request) {

    ProblemType problemType = ProblemType.INVALID_DATA;
    String detail =
        "Um ou mais campos estão inválidos. Faça o preenchimento correto e tente novamente.";

    List<Problem.Object> problemObjects =
        bindingResult.getAllErrors().stream()
            .map(
                objectError -> {
                  MessageSource messageSource = getMessageSource();
                  String message =
                      messageSource == null
                          ? objectError.getDefaultMessage()
                          : messageSource.getMessage(objectError, LocaleContextHolder.getLocale());

                  String name = objectError.getObjectName();

                  if (objectError instanceof FieldError) {
                    name = ((FieldError) objectError).getField();
                  }

                  return Problem.Object.builder().name(name).userMessage(message).build();
                })
            .collect(Collectors.toList());

    Problem problem =
        createProblemBuilder(HttpStatus.valueOf(status.value()), problemType, detail)
            .objects(problemObjects)
            .build();

    return handleExceptionInternal(ex, problem, headers, status, request);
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
