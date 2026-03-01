package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Year;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class MoviesApiTest {
    private static final int PORT = 8080;
    private static final String BASE_URL = "http://localhost:" + PORT;
    private static HttpServer server;
    private static MoviesStore store;
    private static Gson gson;
    private static HttpClient client;

    @BeforeAll
    static void beforeAll() throws IOException {
        store = new MoviesStore();
        gson = new GsonBuilder().create();
        MoviesServer moviesServer = new MoviesServer(store, PORT);
        server = moviesServer.getServer();
        server.start();

        client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @BeforeEach
    void beforeEach() {
        store.clear();
    }

    @AfterAll
    static void afterAll() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    @Order(1)
    void getMovies_whenEmpty_returnsEmptyArray() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies"))
                .GET()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        assertEquals("application/json;charset=UTF-8",
                response.headers().firstValue("Content-Type").orElse(""));
        assertEquals("[]", response.body());
    }

    @Test
    @Order(2)
    void postMovie_whenValid_returnsCreated() throws Exception {
        // Подготовка
        String movieJson = "{\"title\":\"Начало\",\"year\":2010}";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(movieJson))
                .build();

        // Действие
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        // Проверка
        assertEquals(201, response.statusCode());
        assertEquals("application/json;charset=UTF-8",
                response.headers().firstValue("Content-Type").orElse(""));

        Movie createdMovie = gson.fromJson(response.body(), Movie.class);
        assertNotNull(createdMovie.getId());
        assertEquals("Начало", createdMovie.getTitle());
        assertEquals(2010, createdMovie.getYear());
    }

    @Test
    @Order(3)
    void postMovie_whenEmptyTitle_returns422() throws Exception {
        // Подготовка
        String movieJson = "{\"title\":\"\",\"year\":2010}";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(movieJson))
                .build();

        // Действие
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        // Проверка
        assertEquals(422, response.statusCode());

        ErrorResponse error = gson.fromJson(response.body(), ErrorResponse.class);
        assertEquals("Ошибка валидации", error.getError());
        assertTrue(error.getDetails().contains("название не должно быть пустым"));
    }

    @Test
    @Order(4)
    void postMovie_whenTitleTooLong_returns422() throws Exception {
        // Подготовка
        String longTitle = "a".repeat(101);
        String movieJson = String.format("{\"title\":\"%s\",\"year\":2010}", longTitle);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(movieJson))
                .build();

        // Действие
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        // Проверка
        assertEquals(422, response.statusCode());

        ErrorResponse error = gson.fromJson(response.body(), ErrorResponse.class);
        assertEquals("Ошибка валидации", error.getError());
        assertTrue(error.getDetails().contains("название должно быть не длиннее 100 символов"));
    }

    @Test
    @Order(5)
    void postMovie_whenYearTooEarly_returns422() throws Exception {
        // Подготовка
        String movieJson = "{\"title\":\"Старый фильм\",\"year\":1800}";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(movieJson))
                .build();

        // Действие
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        // Проверка
        assertEquals(422, response.statusCode());

        ErrorResponse error = gson.fromJson(response.body(), ErrorResponse.class);
        assertEquals("Ошибка валидации", error.getError());
        assertTrue(error.getDetails().get(0).contains("год должен быть между 1888"));
    }

    @Test
    @Order(6)
    void postMovie_whenYearInFuture_returns422() throws Exception {
        // Подготовка
        int futureYear = Year.now().getValue() + 2;
        String movieJson = String.format("{\"title\":\"Фильм будущего\",\"year\":%d}", futureYear);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(movieJson))
                .build();

        // Действие
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        // Проверка
        assertEquals(422, response.statusCode());

        ErrorResponse error = gson.fromJson(response.body(), ErrorResponse.class);
        assertEquals("Ошибка валидации", error.getError());
        assertTrue(error.getDetails().get(0).contains("год должен быть между"));
    }

    @Test
    @Order(7)
    void postMovie_whenInvalidContentType_returns415() throws Exception {
        // Подготовка
        String movieJson = "{\"title\":\"Начало\",\"year\":2010}";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies"))
                .header("Content-Type", "text/plain")
                .POST(HttpRequest.BodyPublishers.ofString(movieJson))
                .build();

        // Действие
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        // Проверка
        assertEquals(415, response.statusCode());
    }

    @Test
    @Order(8)
    void postMovie_whenInvalidJson_returns400() throws Exception {
        // Подготовка - некорректный JSON (пропущена кавычка)
        String invalidJson = "{\"title\":\"Начало,\"year\":2010}";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(invalidJson))
                .build();

        // Действие
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        // Проверка
        assertEquals(400, response.statusCode());
    }

    @Test
    @Order(9)
    void getMovies_whenNotEmpty_returnsMovies() throws Exception {
        // Подготовка - сначала добавим фильм
        String movieJson = "{\"title\":\"Начало\",\"year\":2010}";

        HttpRequest postRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(movieJson))
                .build();

        HttpResponse<String> postResponse = client.send(postRequest, HttpResponse.BodyHandlers.ofString());
        Movie createdMovie = gson.fromJson(postResponse.body(), Movie.class);

        // Действие - получаем все фильмы
        HttpRequest getRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies"))
                .GET()
                .build();

        HttpResponse<String> getResponse = client.send(getRequest, HttpResponse.BodyHandlers.ofString());

        // Проверка
        assertEquals(200, getResponse.statusCode());

        List<Movie> movies = gson.fromJson(getResponse.body(), new ListOfMoviesTypeToken().getType());
        assertEquals(1, movies.size());
        assertEquals(createdMovie.getId(), movies.getFirst().getId());
        assertEquals("Начало", movies.getFirst().getTitle());
        assertEquals(2010, movies.getFirst().getYear());
    }

    @Test
    @Order(10)
    void getMovieById_whenExists_returnsMovie() throws Exception {
        // Подготовка - сначала добавим фильм
        String movieJson = "{\"title\":\"Интерстеллар\",\"year\":2014}";

        HttpRequest postRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(movieJson))
                .build();

        HttpResponse<String> postResponse = client.send(postRequest, HttpResponse.BodyHandlers.ofString());
        Movie createdMovie = gson.fromJson(postResponse.body(), Movie.class);

        // Действие - получаем фильм по ID
        HttpRequest getRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies/" + createdMovie.getId()))
                .GET()
                .build();

        HttpResponse<String> getResponse = client.send(getRequest, HttpResponse.BodyHandlers.ofString());

        // Проверка
        assertEquals(200, getResponse.statusCode());

        Movie movie = gson.fromJson(getResponse.body(), Movie.class);
        assertEquals(createdMovie.getId(), movie.getId());
        assertEquals("Интерстеллар", movie.getTitle());
        assertEquals(2014, movie.getYear());
    }

    @Test
    @Order(11)
    void getMovieById_whenNotExists_returns404() throws Exception {
        // Действие
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies/999999"))
                .GET()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        // Проверка
        assertEquals(404, response.statusCode());
    }

    @Test
    @Order(12)
    void getMovieById_whenIdIsNotNumber_returns400() throws Exception {
        // Действие
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies/abc"))
                .GET()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        // Проверка
        assertEquals(400, response.statusCode());
    }

    @Test
    @Order(13)
    void deleteMovie_whenExists_returns204() throws Exception {
        // Подготовка - сначала добавим фильм
        String movieJson = "{\"title\":\"Удаляемый фильм\",\"year\":2020}";

        HttpRequest postRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(movieJson))
                .build();

        HttpResponse<String> postResponse = client.send(postRequest, HttpResponse.BodyHandlers.ofString());
        Movie createdMovie = gson.fromJson(postResponse.body(), Movie.class);

        // Действие - удаляем фильм
        HttpRequest deleteRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies/" + createdMovie.getId()))
                .DELETE()
                .build();

        HttpResponse<Void> deleteResponse = client.send(deleteRequest, HttpResponse.BodyHandlers.discarding());

        // Проверка
        assertEquals(204, deleteResponse.statusCode());

        // Проверяем, что фильм действительно удален
        HttpRequest getRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies/" + createdMovie.getId()))
                .GET()
                .build();

        HttpResponse<String> getResponse = client.send(getRequest, HttpResponse.BodyHandlers.ofString());
        assertEquals(404, getResponse.statusCode());
    }

    @Test
    @Order(14)
    void deleteMovie_whenNotExists_returns404() throws Exception {
        // Действие
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies/999999"))
                .DELETE()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        // Проверка
        assertEquals(404, response.statusCode());
    }

    @Test
    @Order(15)
    void deleteMovie_whenIdIsNotNumber_returns400() throws Exception {
        // Действие
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies/abc"))
                .DELETE()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        // Проверка
        assertEquals(400, response.statusCode());
    }

    @Test
    @Order(16)
    void getMoviesByYear_whenYearValid_returnsMovies() throws Exception {
        // Подготовка - добавим несколько фильмов разных лет
        String movie1Json = "{\"title\":\"Фильм 2010\",\"year\":2010}";
        String movie2Json = "{\"title\":\"Фильм 2015\",\"year\":2015}";
        String movie3Json = "{\"title\":\"Еще фильм 2010\",\"year\":2010}";

        HttpRequest postRequest1 = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(movie1Json))
                .build();

        HttpRequest postRequest2 = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(movie2Json))
                .build();

        HttpRequest postRequest3 = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(movie3Json))
                .build();

        client.send(postRequest1, HttpResponse.BodyHandlers.ofString());
        client.send(postRequest2, HttpResponse.BodyHandlers.ofString());
        client.send(postRequest3, HttpResponse.BodyHandlers.ofString());

        // Действие - получаем фильмы за 2010 год
        HttpRequest getRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies?year=2010"))
                .GET()
                .build();

        HttpResponse<String> getResponse = client.send(getRequest, HttpResponse.BodyHandlers.ofString());

        // Проверка
        assertEquals(200, getResponse.statusCode());

        List<Movie> movies = gson.fromJson(getResponse.body(), new ListOfMoviesTypeToken().getType());
        assertEquals(2, movies.size());
        assertTrue(movies.stream().allMatch(m -> m.getYear() == 2010));
    }

    @Test
    @Order(17)
    void getMoviesByYear_whenNoMoviesForYear_returnsEmptyArray() throws Exception {
        // Подготовка - добавим фильм другого года
        String movieJson = "{\"title\":\"Фильм 2020\",\"year\":2020}";

        HttpRequest postRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(movieJson))
                .build();

        client.send(postRequest, HttpResponse.BodyHandlers.ofString());

        // Действие - запрашиваем год, за который нет фильмов
        HttpRequest getRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies?year=1999"))
                .GET()
                .build();

        HttpResponse<String> getResponse = client.send(getRequest, HttpResponse.BodyHandlers.ofString());

        // Проверка
        assertEquals(200, getResponse.statusCode());
        assertEquals("[]", getResponse.body());
    }

    @Test
    @Order(18)
    void getMoviesByYear_whenYearInvalid_returns400() throws Exception {
        // Действие
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies?year=abc"))
                .GET()
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        // Проверка
        assertEquals(400, response.statusCode());
    }

    @Test
    @Order(19)
    void whenMethodNotAllowed_returns405() throws Exception {
        // Действие - отправляем PUT запрос (неподдерживаемый метод)
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/movies"))
                .PUT(HttpRequest.BodyPublishers.noBody())
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        // Проверка
        assertEquals(405, response.statusCode());
    }
}