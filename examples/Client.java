import java.net.URI;
import java.net.http.*;

public class Client {
    public static void main(String[] args) throws Exception {
        var client = HttpClient.newHttpClient();
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:8080/cache/java"));
        String key = System.getenv("API_KEY");
        if (key != null && !key.isEmpty()) request.header("X-API-Key", key);
        var write = request.header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString("""
                        {"value":{"name":"Arthur"},"ttlSeconds":300}
                        """)).build();
        if (client.send(write, HttpResponse.BodyHandlers.discarding()).statusCode() != 204) {
            throw new IllegalStateException("Write failed");
        }
        var read = client.send(request.GET().build(), HttpResponse.BodyHandlers.ofString());
        if (read.statusCode() != 200) throw new IllegalStateException("Read failed");
        System.out.println(read.body());
    }
}
