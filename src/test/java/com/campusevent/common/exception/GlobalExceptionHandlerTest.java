package com.campusevent.common.exception;

import com.campusevent.common.result.Result;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void springStandard4xxExceptionShouldPassThroughStatusCode() {
        ResponseEntity<Result<Void>> response =
                handler.handleException(new HttpRequestMethodNotSupportedException("PATCH"));

        assertThat(response.getStatusCode().value()).isEqualTo(405);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo(405);
        assertThat(response.getBody().getMessage()).isEqualTo("请求不合法");
    }

    @Test
    void errorResponseWith5xxShouldNotBeTreatedAsClientError() {
        ResponseEntity<Result<Void>> response =
                handler.handleException(new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThat(response.getStatusCode().value()).isEqualTo(500);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCode()).isEqualTo(500);
        assertThat(response.getBody().getMessage()).isEqualTo("系统异常");
    }
}
