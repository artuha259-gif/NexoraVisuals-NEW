package dev.nexora.gui;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.nexora.config.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Util;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Serves the HTML Click GUI to this computer only. The random token stops other web pages from using it. */
public final class GuiServer {
    private final String token = UUID.randomUUID().toString().replace("-", "");
    private HttpServer server;

    public void open() {
        try {
            if (server == null) start();
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/" + token + "/";
            // If the browser does not start, the address can be pasted by hand.
            MinecraftClient.getInstance().keyboard.setClipboard(url);
            Util.getOperatingSystem().open(URI.create(url));
        } catch (IOException e) {
            System.err.println("[NEXORA] cannot open GUI: " + e);
        }
    }

    private void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        server.createContext("/" + token + "/", this::handle);
        server.start();
    }

    private void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath().substring(token.length() + 2);
        try (ex) {
            switch (path) {
                case "" -> file(ex, "web/index.html", "text/html; charset=utf-8");
                case "inter.ttf" -> file(ex, "font/inter.ttf", "font/ttf");
                case "inter_semibold.ttf" -> file(ex, "font/inter_semibold.ttf", "font/ttf");
                case "state" -> {
                    if (ex.getRequestMethod().equals("POST")) {
                        try {
                            Config.merge(new String(ex.getRequestBody().readNBytes(65536), StandardCharsets.UTF_8));
                            Config.save();
                        } catch (RuntimeException bad) {
                            ex.sendResponseHeaders(400, -1);
                            return;
                        }
                    }
                    send(ex, Config.json().getBytes(StandardCharsets.UTF_8), "application/json");
                }
                default -> ex.sendResponseHeaders(404, -1);
            }
        }
    }

    private void file(HttpExchange ex, String name, String type) throws IOException {
        try (InputStream in = GuiServer.class.getResourceAsStream("/assets/nexora/" + name)) {
            if (in == null) ex.sendResponseHeaders(404, -1);
            else send(ex, in.readAllBytes(), type);
        }
    }

    private void send(HttpExchange ex, byte[] body, String type) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.sendResponseHeaders(200, body.length);
        ex.getResponseBody().write(body);
    }
}
