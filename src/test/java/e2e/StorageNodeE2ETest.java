package e2e;

import Common.util.ChecksumUtil;
import Server.protocol.MessageType;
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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StorageNodeE2ETest {

    private Path storagePath;
    private TestStorageNode node;

    @BeforeEach
    void startNode() throws IOException {
        storagePath = Files.createTempDirectory("one-nuvem-e2e-");
        node = new TestStorageNode(storagePath);
        node.start();
    }

    @AfterEach
    void stopNode() throws IOException {
        if (node != null) {
            node.stop();
        }
        if (storagePath != null && Files.exists(storagePath)) {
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

    @Test
    void healthCheckReturnsSuccess() throws IOException {
        Packet response = request(MessageType.HEALTH, Map.of(), new byte[0]);

        assertEquals(MessageType.SUCCESS, response.type());
        assertEquals("healthy", response.headers().get("message"));
    }

    @Test
    void storesReadsAndDeletesChunk() throws IOException {
        String fileId = "file-e2e";
        int chunkIndex = 0;
        byte[] payload = "conteudo do chunk".getBytes(StandardCharsets.UTF_8);

        Packet storeResponse = request(
                MessageType.STORE_CHUNK,
                Map.of(
                        "fileId", fileId,
                        "chunkIndex", String.valueOf(chunkIndex),
                        "checksum", ChecksumUtil.sha256(payload)
                ),
                payload
        );
        assertEquals(MessageType.SUCCESS, storeResponse.type());
        assertEquals("Chunk salvo", storeResponse.headers().get("message"));
        assertTrue(Files.exists(storagePath.resolve(fileId).resolve(chunkIndex + ".chk")));

        Packet readResponse = request(
                MessageType.READ_CHUNK,
                Map.of("fileId", fileId, "chunkIndex", String.valueOf(chunkIndex)),
                new byte[0]
        );
        assertEquals(MessageType.FILE_DATA, readResponse.type());
        assertArrayEquals(payload, readResponse.payload());

        Packet deleteResponse = request(
                MessageType.DELETE_CHUNK,
                Map.of("fileId", fileId, "chunkIndex", String.valueOf(chunkIndex)),
                new byte[0]
        );
        assertEquals(MessageType.SUCCESS, deleteResponse.type());
        assertFalse(Files.exists(storagePath.resolve(fileId).resolve(chunkIndex + ".chk")));
    }

    @Test
    void rejectsChunkWithInvalidChecksum() throws IOException {
        String fileId = "file-invalid-checksum";
        byte[] payload = "payload real".getBytes(StandardCharsets.UTF_8);

        Packet response = request(
                MessageType.STORE_CHUNK,
                Map.of(
                        "fileId", fileId,
                        "chunkIndex", "1",
                        "checksum", "checksum-incorreto"
                ),
                payload
        );

        assertEquals(MessageType.ERROR, response.type());
        assertTrue(response.headers().get("message").startsWith("Checksum invalido"));
        assertFalse(Files.exists(storagePath.resolve(fileId).resolve("1.chk")));
    }

    private Packet request(String type, Map<String, String> headers, byte[] payload) throws IOException {
        try (Socket socket = new Socket("127.0.0.1", node.port())) {
            socket.setSoTimeout(2_000);
            DataOutputStream output = new DataOutputStream(socket.getOutputStream());
            DataInputStream input = new DataInputStream(socket.getInputStream());

            PacketWriter.writePacket(output, type, headers, payload);
            return PacketReader.readPacket(input);
        }
    }

    private static class TestStorageNode {

        private final ServerSocket serverSocket;
        private final ExecutorService acceptExecutor = Executors.newSingleThreadExecutor();
        private final ExecutorService clientExecutor = Executors.newCachedThreadPool();
        private final FileStorageService storageService;

        TestStorageNode(Path storagePath) throws IOException {
            this.serverSocket = new ServerSocket(0);
            this.storageService = new FileStorageService(storagePath.toString());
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

        int port() {
            return serverSocket.getLocalPort();
        }

        void stop() throws IOException {
            serverSocket.close();
            acceptExecutor.shutdownNow();
            clientExecutor.shutdownNow();
        }
    }
}
