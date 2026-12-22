package com.example.jdkproject.controller;

import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.domain.Response;
import com.example.jdkproject.exception.ErrorStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@Slf4j
@RestControllerAdvice
public class ControllerAdvice {
    @ExceptionHandler(RuntimeException.class)
    public Object runtimeException(Exception e) {
        return e.getMessage();
    }

    @ExceptionHandler(CommonErrorException.class)
    public ResponseEntity<Response> handleCommonErrorException(CommonErrorException ex) {
        Response response = new Response(ex.getErrorStatus());
        return new ResponseEntity<>(response, ex.getErrorStatus().getStatus());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Response<Void>> handleInvalidInput() {
        return ResponseEntity.badRequest().body(new Response<>(ErrorStatus.WRONG_REQUEST));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Response> handleDefaultHandlerException(Exception e) {
        Response response = new Response(ErrorStatus.PARAMETER_NOT_FOUND);
        return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<Response> handleMissingRequestHeaderException(Exception e) {
        Response response = new Response(ErrorStatus.PARAMETER_NOT_FOUND);
        return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Response> handleException(Exception e) {
        Response response = new Response(ErrorStatus.SERVER_ERROR);
        return new ResponseEntity<>(response, HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
