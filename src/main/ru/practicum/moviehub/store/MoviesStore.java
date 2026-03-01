package ru.practicum.moviehub.store;

import ru.practicum.moviehub.model.Movie;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class MoviesStore {
    private final Map<Long, Movie> movies = new ConcurrentHashMap<>();

    public Movie add(Movie movie) {
        movie.generateId();
        movies.put(movie.getId(), movie);
        return movie;
    }

    public Optional<Movie> get(Long id) {
        return Optional.ofNullable(movies.get(id));
    }

    public List<Movie> getAll() {
        return new ArrayList<>(movies.values());
    }

    public List<Movie> getAllByYear(int year) {
        return movies.values().stream()
                .filter(movie -> movie.getYear() == year)
                .collect(Collectors.toList());
    }

    public boolean remove(Long id) {
        return movies.remove(id) != null;
    }

    public boolean exists(Long id) {
        return movies.containsKey(id);
    }

    public void clear() {
        movies.clear();
    }
}