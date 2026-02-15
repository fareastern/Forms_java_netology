package netology;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.apache.http.NameValuePair;
import org.apache.http.client.utils.URLEncodedUtils;

/*
    Реализация HTTP 1.1 поверх ServerSocket.
    Архитектура:
    - один главный поток принимает соединения;
    - пул из 64 потоков обрабатывает клиентов.
 */
public class Server {

    private static final List<String> VALID_PATHS = List.of(
            "/index.html",
            "/spring.svg",
            "/spring.png",
            "/resources.html",
            "/styles.css",
            "/app.js",
            "/links.html",
            "/forms.html",
            "/classic.html",
            "/events.html",
            "/events.js"
    );

    private static final Path PUBLIC_DIR = Path.of(".", "public");

    private final int port;

    /*
        Пул потоков:
        - создаем ThreadPoolExecutor;
        - максимум 64 параллельных потока;
        - задачи складываются в очередь.
     */
    private final ExecutorService threadPool;

    public Server(int port) {
        this.port = port;
        this.threadPool = Executors.newFixedThreadPool(64);
    }

    /*
        Запуск сервера:
        - создаем ServerSocket;
        - в бесконечном цикле принимаем подключения;
        - передаем каждое соединение в пул потоков.
     */
    public void start() {
        try (ServerSocket serverSocket = new ServerSocket(port)) {

            while (true) {
                Socket clientSocket = serverSocket.accept();

                // submit() помещает задачу в очередь пула
                threadPool.submit(() -> handleConnection(clientSocket));
            }

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /*
        Обработка одного HTTP-соединения:
        - чтение request line;
        - парсинг URI;
        - извлечение Query параметров;
        - маршрутизация.
     */
    private void handleConnection(Socket socket) {
        try (
                socket;
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(socket.getInputStream())
                );
                BufferedOutputStream out = new BufferedOutputStream(
                        socket.getOutputStream()
                )
        ) {

            String requestLine = in.readLine();

            if (requestLine == null || requestLine.isEmpty()) {
                return;
            }

            String[] parts = requestLine.split(" ");

            if (parts.length != 3) {
                errorResponse(out, 400, "Bad Request");
                return;
            }

            String method = parts[0];
            String uriString = parts[1];

            URI uri = URI.create(uriString);

            String path = uri.getPath();

            /*
                ПАРСИНГ QUERY STRING:
                - принимает URI;
                - принимает Charset;
                - возвращает List<NameValuePair>.
             */
            List<NameValuePair> params = URLEncodedUtils.parse(uri, StandardCharsets.UTF_8);

            // Инкапсуляция логики запроса - создаем объект request
            Request request = new Request(method, path, params);

            if (!"GET".equals(method)) {
                errorResponse(out, 405, "Method Not Allowed");
                return;
            }

            // Проверяем path (без query)
            if (!VALID_PATHS.contains(path)) {
                errorResponse(out, 404, "Not Found");
                return;
            }

            Path filePath = PUBLIC_DIR.resolve(path.substring(1));

            String mimeType = Files.probeContentType(filePath);

            if ("/classic.html".equals(path)) {
                handleClassicHtml(filePath, mimeType, out, request);
                return;
            }

            handleStaticFile(filePath, mimeType, out);

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void handleClassicHtml(Path filePath, String mimeType,
                                   BufferedOutputStream out,
                                   Request request) throws IOException {

        String template = Files.readString(filePath);

        String name = request.getQueryParam("name");

        String contentString = template
                .replace("{time}", LocalDateTime.now().toString())
                .replace("{name}", name != null ? name : "Guest");

        byte[] content = contentString.getBytes();

        out.write((
                "HTTP/1.1 200 OK\r\n" +
                        "Content-Type: " + mimeType + "\r\n" +
                        "Content-Length: " + content.length + "\r\n" +
                        "Connection: close\r\n" +
                        "\r\n"
        ).getBytes());

        out.write(content);
        out.flush();
    }

    private void handleStaticFile(Path filePath,
                                  String mimeType,
                                  BufferedOutputStream out) throws IOException {

        long length = Files.size(filePath);

        out.write((
                "HTTP/1.1 200 OK\r\n" +
                        "Content-Type: " + mimeType + "\r\n" +
                        "Content-Length: " + length + "\r\n" +
                        "Connection: close\r\n" +
                        "\r\n"
        ).getBytes());

        Files.copy(filePath, out);
        out.flush();
    }

    private void errorResponse(BufferedOutputStream out,
                               int statusCode,
                               String statusText) throws IOException {

        out.write((
                "HTTP/1.1 " + statusCode + " " + statusText + "\r\n" +
                        "Content-Length: 0\r\n" +
                        "Connection: close\r\n" +
                        "\r\n"
        ).getBytes());

        out.flush();
    }
}
