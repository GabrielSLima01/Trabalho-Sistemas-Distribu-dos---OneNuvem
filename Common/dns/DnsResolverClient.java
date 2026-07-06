package Common.dns;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

public class DnsResolverClient {
    private final String host;
    private final int port;

    public DnsResolverClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public ResolvedNode lookup(String name) {
        try (Socket socket = new Socket(host, port);
             PrintWriter writer = new PrintWriter(socket.getOutputStream(), true);
             BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()))) {
            writer.println("LOOKUP " + name);
            String response = reader.readLine();
            if (response == null || !response.startsWith("FOUND ")) {
                throw new IllegalStateException("DNS nao encontrou o no " + name);
            }

            String[] parts = response.split("\\s+");
            if (parts.length != 3) {
                throw new IllegalStateException("Resposta DNS invalida para o no " + name + ": " + response);
            }

            return new ResolvedNode(parts[1], Integer.parseInt(parts[2]));
        } catch (Exception exception) {
            throw new IllegalStateException("Falha ao consultar DNS para o no " + name, exception);
        }
    }

    public record ResolvedNode(String host, int port) {
    }
}
