package ru.practicum.moviehub.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

public abstract class BaseHttpHandler implements HttpHandler {
    protected static final Charset DEFAULT_CHARSET = StandardCharsets.UTF_8;
    protected static final String CONTENT_TYPE_JSON = "application/json;charset=UTF-8";

    protected void sendResponse(HttpExchange exchange, String response, int statusCode) throws IOException {
        byte[] responseBytes = response.getBytes(DEFAULT_CHARSET);
        exchange.getResponseHeaders().set("Content-Type", CONTENT_TYPE_JSON);
        exchange.sendResponseHeaders(statusCode, responseBytes.length);
        exchange.getResponseBody().write(responseBytes);
        exchange.close();
    }

    protected void sendNoContentResponse(HttpExchange exchange) throws IOException {
        exchange.sendResponseHeaders(204, -1);
        exchange.close();
    }

    protected void sendNotFound(HttpExchange exchange, String message) throws IOException {
        sendResponse(exchange, String.format("{\"error\":\"%s\"}", message), 404);
    }

    protected void sendBadRequest(HttpExchange exchange, String message) throws IOException {
        sendResponse(exchange, String.format("{\"error\":\"%s\"}", message), 400);
    }

    protected void sendUnsupportedMediaType(HttpExchange exchange) throws IOException {
        sendResponse(exchange, "{\"error\":\"Неподдерживаемый Media Type\"}", 415);
    }

    protected void sendMethodNotAllowed(HttpExchange exchange) throws IOException {
        sendResponse(exchange, "{\"error\":\"Метод не поддерживается\"}", 405);
    }

    protected void sendInternalError(HttpExchange exchange) throws IOException {
        sendResponse(exchange, "{\"error\":\"Внутренняя ошибка сервера\"}", 500);
    }
}