package e2e;

import Server.protocol.Packet;
import Server.protocol.PacketReader;
import Server.protocol.PacketWriter;
import Server.serverbase.ClientHandler;
import Server.storage.FileStorageService;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class StorageNodeE2EFixture implements AutoCloseable {

    private final Path storagePath;
    private final ServerSocket serverSocket;
    private final ExecutorService acceptExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService clientExecutor = Executors.newCachedThreadPool();
    private final FileStorageService storageService;

    StorageNodeE2EFixture() throws IOException {
        storagePath = Files.createTempDirectory("one-nuvem-e2e-");
        serverSocket = new ServerSocket(0);
        storageService = new FileStorageService(storagePath.toString());
    }

    Path storagePath() {
        return storagePath;
    }

    void start() {
        acceptExecutor.submit(() -> {
            while (!serverSocket.isClosed()) {
                try {
                    clientExecutor.submit(new ClientHandler(serverSocket.accept(), storageService));
                } catch (IOException exception) {
                    if (!serverSocket.isClosed()) {
                        throw new IllegalStateException(exception);
                    }
                }
            }
        });
    }

    Packet request(String type, Map<String, String> headers, byte[] payload) throws IOException {
        try (Socket socket = new Socket("127.0.0.1", serverSocket.getLocalPort())) {
            socket.setSoTimeout(2_000);
            DataOutputStream output = new DataOutputStream(socket.getOutputStream());
            DataInputStream input = new DataInputStream(socket.getInputStream());

            PacketWriter.writePacket(output, type, headers, payload);
            return PacketReader.readPacket(input);
        }
    }

    @Override
    public void close() throws IOException {
        serverSocket.close();
        acceptExecutor.shutdownNow();
        clientExecutor.shutdownNow();
        deleteStoragePath();
    }

    private void deleteStoragePath() throws IOException {
        if (!Files.exists(storagePath)) {
            return;
        }
        try (var paths = Files.walk(storagePath)) {
            paths.sorted(Comparator.reverseOrder())
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException exception) {
                            throw new IllegalStateException(exception);
                        }
                    });
        }
    }
}
