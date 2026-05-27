package santannaf.monitor.mockapis;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public final class DividendsReconciliationMock implements HttpHandler {

    public static final String PATH = "/mock/dividends/reconciliation";
    public static final String METHOD = "GET";
    private static final String BODY = "{\"healthy\":true}";

    public static void register(HttpServer server) {
        server.createContext(PATH, new DividendsReconciliationMock());
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            if (!METHOD.equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            byte[] payload = BODY.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, payload.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(payload);
            }
        } finally {
            exchange.close();
        }
    }
}
