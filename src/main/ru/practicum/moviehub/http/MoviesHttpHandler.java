package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.sun.net.httpserver.HttpExchange;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MoviesHttpHandler extends BaseHttpHandler {
    private final MoviesStore store;
    private final Gson gson;
    private static final int MIN_YEAR = 1888;
    private static final int MAX_YEAR = Year.now().getValue() + 1;

    public MoviesHttpHandler(MoviesStore store) {
        this.store = store;
        this.gson = new GsonBuilder().create();
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        String query = exchange.getRequestURI().getQuery();

        try {
            switch (method) {
                case "GET":
                    handleGet(exchange, path, query);
                    break;
                case "POST":
                    handlePost(exchange);
                    break;
                case "DELETE":
                    handleDelete(exchange, path);
                    break;
                default:
                    sendMethodNotAllowed(exchange);
            }
        } catch (NumberFormatException e) {
            sendBadRequest(exchange, "Некорректный ID");
        } catch (Exception e) {
            sendInternalError(exchange);
        }
    }

    private void handleGet(HttpExchange exchange, String path, String query) throws IOException {
        if (path.equals("/movies") || path.equals("/movies/")) {
            if (query != null && query.startsWith("year=")) {
                handleGetMoviesByYear(exchange, query);
            } else {
                handleGetAllMovies(exchange);
            }
        } else if (path.startsWith("/movies/")) {
            handleGetMovieById(exchange, path);
        } else {
            sendNotFound(exchange, "Эндпоинт не найден");
        }
    }

    private void handleGetAllMovies(HttpExchange exchange) throws IOException {
        List<Movie> movies = store.getAll();
        String response = gson.toJson(movies);
        sendResponse(exchange, response, 200);
    }

    private void handleGetMoviesByYear(HttpExchange exchange, String query) throws IOException {
        String yearParam = query.substring(5); // "year=".length()
        try {
            int year = Integer.parseInt(yearParam);
            List<Movie> movies = store.getAllByYear(year);
            String response = gson.toJson(movies);
            sendResponse(exchange, response, 200);
        } catch (NumberFormatException e) {
            sendBadRequest(exchange, "Некорректный параметр запроса — 'year'");
        }
    }

    private void handleGetMovieById(HttpExchange exchange, String path) throws IOException {
        String idStr = path.substring("/movies/".length());
        if (idStr.isEmpty()) {
            sendNotFound(exchange, "Фильм не найден");
            return;
        }

        try {
            long id = Long.parseLong(idStr);
            Optional<Movie> movie = store.get(id);
            if (movie.isPresent()) {
                String response = gson.toJson(movie.get());
                sendResponse(exchange, response, 200);
            } else {
                sendNotFound(exchange, "Фильм не найден");
            }
        } catch (NumberFormatException e) {
            sendBadRequest(exchange, "Некорректный ID");
        }
    }

    private void handlePost(HttpExchange exchange) throws IOException {
        // Проверка Content-Type
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.startsWith("application/json")) {
            sendUnsupportedMediaType(exchange);
            return;
        }

        try (InputStreamReader reader = new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8)) {
            Movie movie = gson.fromJson(reader, Movie.class);

            // Валидация
            List<String> validationErrors = validateMovie(movie);
            if (!validationErrors.isEmpty()) {
                ErrorResponse errorResponse = new ErrorResponse("Ошибка валидации", validationErrors);
                String response = gson.toJson(errorResponse);
                sendResponse(exchange, response, 422);
                return;
            }

            Movie createdMovie = store.add(movie);
            String response = gson.toJson(createdMovie);
            sendResponse(exchange, response, 201);

        } catch (JsonSyntaxException e) {
            sendBadRequest(exchange, "Некорректный JSON");
        }
    }

    private void handleDelete(HttpExchange exchange, String path) throws IOException {
        if (!path.startsWith("/movies/")) {
            sendNotFound(exchange, "Фильм не найден");
            return;
        }

        String idStr = path.substring("/movies/".length());
        if (idStr.isEmpty()) {
            sendNotFound(exchange, "Фильм не найден");
            return;
        }

        try {
            long id = Long.parseLong(idStr);
            if (store.remove(id)) {
                sendNoContentResponse(exchange);
            } else {
                sendNotFound(exchange, "Фильм не найден");
            }
        } catch (NumberFormatException e) {
            sendBadRequest(exchange, "Некорректный ID");
        }
    }

    private List<String> validateMovie(Movie movie) {
        List<String> errors = new ArrayList<>();

        if (movie == null) {
            errors.add("Тело запроса не может быть пустым");
            return errors;
        }

        // Проверка title
        if (movie.getTitle() == null || movie.getTitle().trim().isEmpty()) {
            errors.add("название не должно быть пустым");
        } else if (movie.getTitle().length() > 100) {
            errors.add("название должно быть не длиннее 100 символов");
        }

        // Проверка year
        if (movie.getYear() == null) {
            errors.add("год должен быть указан");
        } else if (movie.getYear() < MIN_YEAR || movie.getYear() > MAX_YEAR) {
            errors.add(String.format("год должен быть между %d и %d", MIN_YEAR, MAX_YEAR));
        }

        return errors;
    }
}