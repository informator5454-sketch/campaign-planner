package ru.campaign;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import static java.nio.charset.StandardCharsets.UTF_8;

public final class Application {
    private static final String JSON = "application/json; charset=utf-8";

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        String host = System.getenv().getOrDefault("BIND_HOST", "127.0.0.1");
        String page;
        try (var stream = Application.class.getResourceAsStream("/index.html")) {
            page = new String(Objects.requireNonNull(stream).readAllBytes(), UTF_8);
        }
        var server = HttpServer.create(new InetSocketAddress(host, port), 0);
        server.createContext("/", request -> handle(request, page));
        server.start();
        System.out.println("PORT=" + server.getAddress().getPort());
    }

    private static void handle(HttpExchange request, String page) throws IOException {
        try (request) {
            if (!"GET".equals(request.getRequestMethod())) {
                request.getResponseHeaders().set("Allow", "GET");
                reply(request, 405, JSON, "{\"error\":\"GET required\"}");
                return;
            }
            switch (request.getRequestURI().getPath()) {
                case "/" -> reply(request, 200, "text/html; charset=utf-8", page);
                case "/health" -> reply(request, 200, JSON, "{\"status\":\"ok\"}");
                case "/api/forecast" -> {
                    try {
                        var params = parse(request.getRequestURI().getRawQuery());
                        Forecast result = Forecast.calculate(params.get("budget"),
                                params.get("cpc"), params.get("conversion"));
                        reply(request, 200, JSON, result.json());
                    } catch (IllegalArgumentException ex) {
                        reply(request, 400, JSON, "{\"error\":\"Invalid forecast parameters\"}");
                    }
                }
                default -> reply(request, 404, JSON, "{\"error\":\"Not found\"}");
            }
        }
    }

    private static Map<String, String> parse(String query) {
        if (query == null || query.length() > 256) {
            throw new IllegalArgumentException();
        }
        Map<String, String> values = new HashMap<>();
        for (String part : query.split("&", -1)) {
            String[] pair = part.split("=", 2);
            if (pair.length != 2 || values.putIfAbsent(pair[0], URLDecoder.decode(pair[1], UTF_8)) != null) {
                throw new IllegalArgumentException();
            }
        }
        if (!values.keySet().equals(Set.of("budget", "cpc", "conversion"))) {
            throw new IllegalArgumentException();
        }
        return values;
    }

    private static void reply(HttpExchange request, int code, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(UTF_8);
        request.getResponseHeaders().set("Content-Type", type);
        request.getResponseHeaders().set("Cache-Control", "no-store");
        request.sendResponseHeaders(code, bytes.length);
        request.getResponseBody().write(bytes);
    }
}
